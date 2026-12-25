package com.gk.study.controller;

import com.gk.study.common.APIResponse;
import com.gk.study.common.ResponeCode;
import com.gk.study.entity.User;
import com.gk.study.entity.vo.LoginVO;
import com.gk.study.permission.Access;
import com.gk.study.permission.AccessLevel;
import com.gk.study.security.AuthContext;
import com.gk.study.security.JwtTokenProvider;
import com.gk.study.security.LoginGuard;
import com.gk.study.security.PasswordService;
import com.gk.study.service.CompanyService;
import com.gk.study.service.UserService;
import com.gk.study.utils.IpUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import javax.servlet.http.HttpServletRequest;
import java.io.File;
import java.io.IOException;
import java.util.Arrays;
import java.util.List;
import java.util.UUID;

/**
 * 用户模块：注册、登录、资料维护、后台用户管理。
 *
 * <p><b>本次安全改造要点：</b></p>
 * <ol>
 *   <li><b>密码算法</b>：统一使用 BCrypt 存储与校验，不再使用 MD5。</li>
 *   <li><b>登录态</b>：库里的不透明 token → JWT（带签名与过期时间）。</li>
 *   <li><b>防爆破</b>：按「用户名+IP」限次，连续失败锁定，锁定期间明确提示剩余时间。</li>
 *   <li><b>防账号枚举</b>：用户名不存在与密码错误返回同一句提示。</li>
 *   <li><b>越权防护</b>：改密码 / 改资料只能操作自己（管理级除外）；用户名、密码、角色
 *       这些能提权的字段不允许通过"改资料"接口写入。</li>
 *   <li><b>敏感字段脱敏</b>：password / token 由实体注解统一屏蔽；
 *       手机号、邮箱在非本人查看时打码。</li>
 * </ol>
 */
@RestController
@RequestMapping("/user")
public class UserController {

    private final static Logger logger = LoggerFactory.getLogger(UserController.class);

    /** 角色编码，与 b_user.role 对应 */
    private static final int ROLE_USER = 1;
    private static final int ROLE_HR = 2;
    private static final int ROLE_ADMIN = 3;

    /** 系统内置默认管理员账号，受保护不允许修改角色/状态/删除 */
    private static final String DEFAULT_ADMIN_USERNAME = "admin123";
    private static final String DEFAULT_ADMIN_ID = "1";

    /** 允许上传的头像后缀 */
    private static final List<String> ALLOWED_AVATAR_EXT = Arrays.asList(".jpg", ".jpeg", ".png", ".gif", ".bmp", ".webp");

    @Autowired
    UserService userService;

    @Autowired
    CompanyService companyService;

    @Autowired
    PasswordService passwordService;

    @Autowired
    LoginGuard loginGuard;

    @Autowired
    JwtTokenProvider jwtTokenProvider;

    @Value("${File.uploadPath}")
    private String uploadPath;

    // ================================================================== 查询

    @Access(level = AccessLevel.SUPER)
    @RequestMapping(value = "/list", method = RequestMethod.GET)
    public APIResponse list(String keyword, String role) {
        if (!AuthContext.isPlatformAdmin()) {
            return new APIResponse(ResponeCode.FAIL, "只有平台管理员可以查看用户列表");
        }
        // 默认展示求职者；后台按角色分栏查看求职者 / 企业 HR / 管理员
        String targetRole = StringUtils.isEmpty(role) ? String.valueOf(ROLE_USER) : role.trim();
        if (!String.valueOf(ROLE_USER).equals(targetRole)
                && !String.valueOf(ROLE_HR).equals(targetRole)
                && !String.valueOf(ROLE_ADMIN).equals(targetRole)) {
            return new APIResponse(ResponeCode.FAIL, "角色参数不合法");
        }
        List<User> list = userService.getUserList(keyword, targetRole);
        return new APIResponse(ResponeCode.SUCCESS, "查询成功", list);
    }

    /**
     * 用户资料。
     *
     * <p>未登录也能访问（前台展示需要），但非本人且非管理级时，
     * 手机号与邮箱会被打码，避免被按 id 遍历收集联系方式。</p>
     */
    @RequestMapping(value = "/detail", method = RequestMethod.GET)
    public APIResponse detail(String userId) {
        User user = userService.getUserDetail(userId);
        if (user == null) {
            return new APIResponse(ResponeCode.FAIL, "用户不存在");
        }
        boolean owner = AuthContext.userId() != null && AuthContext.userId().equals(user.getId());
        if (!owner && !AuthContext.isPlatformAdmin()) {
            user.setMobile(maskMobile(user.getMobile()));
            user.setEmail(maskEmail(user.getEmail()));
        }
        return new APIResponse(ResponeCode.SUCCESS, "查询成功", user);
    }

    // ================================================================== 登录

    /**
     * 后台登录：仅平台管理员(3) 与 企业HR(2) 可用。
     */
    @RequestMapping(value = "/login", method = RequestMethod.POST)
    public APIResponse login(User user, HttpServletRequest request) {
        return doLogin(user, true, request);
    }

    /**
     * 前台登录：求职者(1)、企业HR(2)、管理员(3) 均可。
     *
     * <p>原实现限定 role='1'，导致企业 HR 无法登录前台查看/发布职位，
     * 这与"求职招聘系统"的业务场景不符，故放开。</p>
     */
    @RequestMapping(value = "/userLogin", method = RequestMethod.POST)
    public APIResponse userLogin(User user, HttpServletRequest request) {
        return doLogin(user, false, request);
    }

    /** 退出登录：清空库里的 token，使当前 JWT 立即失效 */
    @Access(level = AccessLevel.LOGIN)
    @RequestMapping(value = "/logout", method = RequestMethod.POST)
    public APIResponse logout() {
        String userId = AuthContext.userId();
        if (userId != null) {
            User patch = new User();
            patch.setId(userId);
            // 用空串覆盖，避免 null 被 MyBatis-Plus 忽略而"看起来没生效"
            patch.setToken("");
            userService.updateUser(patch);
        }
        return new APIResponse(ResponeCode.SUCCESS, "已退出登录");
    }

    /**
     * 登录主流程，后台/前台共用。
     *
     * @param adminScope true 表示这是管理后台入口，只放行 HR 与管理员
     */
    private APIResponse doLogin(User form, boolean adminScope, HttpServletRequest request) {
        String username = form.getUsername() == null ? "" : form.getUsername().trim();
        String rawPassword = form.getPassword() == null ? "" : form.getPassword();
        if (username.isEmpty() || rawPassword.isEmpty()) {
            return new APIResponse(ResponeCode.FAIL, "用户名和密码不能为空");
        }

        String guardKey = loginGuard.key(username, IpUtils.getIpAddr(request));
        long lockedSeconds = loginGuard.lockedSeconds(guardKey);
        if (lockedSeconds > 0) {
            return new APIResponse(ResponeCode.FAIL, loginGuard.lockedMessage(lockedSeconds));
        }

        User dbUser = userService.getUserByUserName(username);

        // 统一话术：不区分"用户不存在"与"密码错误"，避免攻击者枚举有效账号
        final String failMsg = "用户名或密码错误";
        if (dbUser == null || !passwordService.matches(rawPassword, dbUser.getPassword())) {
            int remain = loginGuard.fail(guardKey);
            if (remain == 0) {
                logger.warn("账号 {} 登录失败次数达上限，已锁定", username);
                return new APIResponse(ResponeCode.FAIL, loginGuard.lockedMessage(loginGuard.lockedSeconds(guardKey)));
            }
            return new APIResponse(ResponeCode.FAIL,
                    remain <= 2 ? failMsg + "（还可尝试 " + remain + " 次）" : failMsg);
        }
        if ("1".equals(dbUser.getStatus())) {
            return new APIResponse(ResponeCode.FAIL, "该账号已被禁用，请联系管理员");
        }

        int role = parseInt(dbUser.getRole());
        if (adminScope && role != ROLE_HR && role != ROLE_ADMIN) {
            loginGuard.fail(guardKey);
            return new APIResponse(ResponeCode.FAIL, "该账号无管理后台登录权限");
        }
        if (role != ROLE_USER && role != ROLE_HR && role != ROLE_ADMIN) {
            return new APIResponse(ResponeCode.FAIL, "该账号已被停用，请联系管理员");
        }

        loginGuard.success(guardKey);

        String token = userService.issueToken(dbUser);
        logger.info("用户登录成功：username={}, role={}", dbUser.getUsername(), dbUser.getRole());
        return new APIResponse(ResponeCode.SUCCESS, "登录成功",
                LoginVO.of(dbUser, token, jwtTokenProvider.getTtlMillis()));
    }

    // ================================================================== 注册 / 新增

    /** 前台自助注册，固定为求职者角色 */
    @RequestMapping(value = "/userRegister", method = RequestMethod.POST)
    @Transactional
    public APIResponse userRegister(User user) throws IOException {
        if (StringUtils.isEmpty(user.getUsername())
                || StringUtils.isEmpty(user.getPassword())
                || StringUtils.isEmpty(user.getRePassword())) {
            return new APIResponse(ResponeCode.FAIL, "用户名和密码不能为空");
        }
        if (userService.existsUsername(user.getUsername().trim())) {
            return new APIResponse(ResponeCode.FAIL, "用户名已存在");
        }
        if (!user.getPassword().equals(user.getRePassword())) {
            return new APIResponse(ResponeCode.FAIL, "两次输入的密码不一致");
        }
        String invalid = passwordService.validate(user.getPassword());
        if (invalid != null) {
            return new APIResponse(ResponeCode.FAIL, invalid);
        }

        user.setUsername(user.getUsername().trim());
        // BCrypt 自带随机盐，每个账号的密文都不同
        user.setPassword(passwordService.encode(user.getPassword()));
        user.setRePassword(null);

        String avatar = saveAvatar(user);
        if (!StringUtils.isEmpty(avatar)) {
            user.setAvatar(avatar);
        }
        user.setRole(String.valueOf(ROLE_USER));
        user.setStatus("0");
        user.setCreateTime(String.valueOf(System.currentTimeMillis()));

        userService.createUser(user);
        logger.info("新用户注册：{}", user.getUsername());
        return new APIResponse(ResponeCode.SUCCESS, "注册成功，请登录");
    }

    /** 后台新增用户（可创建求职者、企业 HR、平台管理员账号） */
    @Access(level = AccessLevel.SUPER)
    @RequestMapping(value = "/create", method = RequestMethod.POST)
    @Transactional
    public APIResponse create(User user) throws IOException {
        if (!AuthContext.isPlatformAdmin()) {
            return new APIResponse(ResponeCode.FAIL, "只有平台管理员可以管理用户账号");
        }
        if (StringUtils.isEmpty(user.getUsername()) || StringUtils.isEmpty(user.getPassword())) {
            return new APIResponse(ResponeCode.FAIL, "用户名和密码不能为空");
        }
        if (userService.existsUsername(user.getUsername().trim())) {
            return new APIResponse(ResponeCode.FAIL, "用户名已存在");
        }
        String invalid = passwordService.validate(user.getPassword());
        if (invalid != null) {
            return new APIResponse(ResponeCode.FAIL, invalid);
        }

        user.setUsername(user.getUsername().trim());
        user.setPassword(passwordService.encode(user.getPassword()));
        user.setCreateTime(String.valueOf(System.currentTimeMillis()));
        String role = StringUtils.isEmpty(user.getRole()) ? String.valueOf(ROLE_USER) : user.getRole().trim();
        if (!String.valueOf(ROLE_USER).equals(role) && !String.valueOf(ROLE_HR).equals(role)
                && !String.valueOf(ROLE_ADMIN).equals(role)) {
            return new APIResponse(ResponeCode.FAIL, "角色参数不合法");
        }
        user.setRole(role);
        if (StringUtils.isEmpty(user.getStatus())) {
            user.setStatus("0");
        }

        String avatar = saveAvatar(user);
        if (!StringUtils.isEmpty(avatar)) {
            user.setAvatar(avatar);
        }
        userService.createUser(user);
        return new APIResponse(ResponeCode.SUCCESS, "创建成功");
    }

    // ================================================================== 修改 / 删除

    @Access(level = AccessLevel.SUPER)
    @RequestMapping(value = "/delete", method = RequestMethod.POST)
    public APIResponse delete(String ids) {
        if (!AuthContext.isPlatformAdmin()) {
            return new APIResponse(ResponeCode.FAIL, "只有平台管理员可以删除用户");
        }
        if (StringUtils.isEmpty(ids)) {
            return new APIResponse(ResponeCode.FAIL, "请选择要删除的用户");
        }
        for (String id : ids.split(",")) {
            String target = id.trim();
            if (target.isEmpty()) {
                continue;
            }
            // 不允许删除自己，避免管理员误操作把自己踢出系统
            if (target.equals(AuthContext.userId())) {
                return new APIResponse(ResponeCode.FAIL, "不能删除当前登录的账号");
            }
            User targetUser = userService.getUserDetail(target);
            if (targetUser != null && isDefaultAdmin(targetUser)) {
                return new APIResponse(ResponeCode.FAIL, "默认管理员账号不能删除");
            }
            if (targetUser != null && String.valueOf(ROLE_HR).equals(targetUser.getRole())
                    && companyService.getUserCompanyList(target) != null
                    && !companyService.getUserCompanyList(target).isEmpty()) {
                return new APIResponse(ResponeCode.FAIL, "该 HR 账号已绑定企业，请先解除企业关联");
            }
            userService.deleteUser(target);
        }
        return new APIResponse(ResponeCode.SUCCESS, "删除成功");
    }

    /** 后台修改用户资料。不允许改密码（改密走 updatePwd，需校验原密码） */
    @Access(level = AccessLevel.SUPER)
    @RequestMapping(value = "/update", method = RequestMethod.POST)
    @Transactional
    public APIResponse update(User user) throws IOException {
        if (!AuthContext.isPlatformAdmin()) {
            return new APIResponse(ResponeCode.FAIL, "只有平台管理员可以管理用户账号");
        }
        if (StringUtils.isEmpty(user.getId())) {
            return new APIResponse(ResponeCode.FAIL, "缺少用户标识");
        }
        User dbUser = userService.getUserDetail(user.getId());
        if (dbUser == null) {
            return new APIResponse(ResponeCode.FAIL, "用户不存在");
        }
        // 只有内置默认管理员受保护：不允许修改角色与状态，仅可维护基础资料
        if (isDefaultAdmin(dbUser)) {
            if (!StringUtils.isEmpty(user.getRole()) && !dbUser.getRole().equals(user.getRole())) {
                return new APIResponse(ResponeCode.FAIL, "默认管理员账号不允许修改角色");
            }
            if (!StringUtils.isEmpty(user.getStatus()) && !dbUser.getStatus().equals(user.getStatus())) {
                return new APIResponse(ResponeCode.FAIL, "默认管理员账号不允许修改状态");
            }
            user.setRole(null);
            user.setStatus(null);
        } else if (!StringUtils.isEmpty(user.getRole())) {
            // 其余账号可在求职者 / 企业HR / 平台管理员之间自由调整角色
            String newRole = user.getRole().trim();
            if (!String.valueOf(ROLE_USER).equals(newRole) && !String.valueOf(ROLE_HR).equals(newRole)
                    && !String.valueOf(ROLE_ADMIN).equals(newRole)) {
                return new APIResponse(ResponeCode.FAIL, "角色参数不合法");
            }
            user.setRole(newRole);
        }
        user.setPassword(null);
        String avatar = saveAvatar(user);
        if (!StringUtils.isEmpty(avatar)) {
            user.setAvatar(avatar);
        }
        userService.updateUser(user);
        return new APIResponse(ResponeCode.SUCCESS, "更新成功");
    }

    /**
     * 用户自助修改资料。
     *
     * <p>username / password / role / status / score 一律忽略提交值：
     * 否则普通用户可以把 role 改成 3 直接提权成管理员。</p>
     */
    @Access(level = AccessLevel.LOGIN)
    @RequestMapping(value = "/updateUserInfo", method = RequestMethod.POST)
    @Transactional
    public APIResponse updateUserInfo(User user) throws IOException {
        if (StringUtils.isEmpty(user.getId())) {
            return new APIResponse(ResponeCode.FAIL, "缺少用户标识");
        }
        if (!canOperateOn(user.getId())) {
            return new APIResponse(ResponeCode.FAIL, "只能修改本人的资料");
        }
        User dbUser = userService.getUserDetail(user.getId());
        if (dbUser == null) {
            return new APIResponse(ResponeCode.FAIL, "用户不存在");
        }

        user.setUsername(null);
        user.setPassword(null);
        user.setRole(null);
        user.setStatus(null);
        user.setScore(null);
        user.setToken(null);

        String avatar = saveAvatar(user);
        if (!StringUtils.isEmpty(avatar)) {
            user.setAvatar(avatar);
        }
        userService.updateUser(user);
        return new APIResponse(ResponeCode.SUCCESS, "更新成功");
    }

    /**
     * 修改密码。
     *
     * <p>三个校验缺一不可：①必须是本人或管理级；②原密码正确；③新密码符合强度要求且与原密码不同。</p>
     */
    @Access(level = AccessLevel.LOGIN)
    @RequestMapping(value = "/updatePwd", method = RequestMethod.POST)
    @Transactional
    public APIResponse updatePwd(String userId, String password, String newPassword) {
        if (StringUtils.isEmpty(userId) || StringUtils.isEmpty(password) || StringUtils.isEmpty(newPassword)) {
            return new APIResponse(ResponeCode.FAIL, "参数不完整");
        }
        if (!canOperateOn(userId)) {
            return new APIResponse(ResponeCode.FAIL, "只能修改本人的密码");
        }
        User user = userService.getUserDetail(userId);
        if (user == null) {
            return new APIResponse(ResponeCode.FAIL, "用户不存在");
        }
        if (!passwordService.matches(password, user.getPassword())) {
            return new APIResponse(ResponeCode.FAIL, "原密码错误");
        }
        String invalid = passwordService.validate(newPassword);
        if (invalid != null) {
            return new APIResponse(ResponeCode.FAIL, invalid);
        }
        if (passwordService.matches(newPassword, user.getPassword())) {
            return new APIResponse(ResponeCode.FAIL, "新密码不能与原密码相同");
        }

        userService.updatePassword(userId, passwordService.encode(newPassword));
        logger.info("账号 {} 修改了密码", user.getUsername());
        return new APIResponse(ResponeCode.SUCCESS, "密码修改成功，请重新登录");
    }

    // ================================================================== 内部工具

    /** 是否为系统内置默认管理员账号 */
    private boolean isDefaultAdmin(User user) {
        if (user == null) {
            return false;
        }
        return DEFAULT_ADMIN_ID.equals(user.getId())
                || DEFAULT_ADMIN_USERNAME.equalsIgnoreCase(user.getUsername());
    }

    /** 是否有权操作目标用户的数据：本人，或平台管理员 */
    private boolean canOperateOn(String targetUserId) {
        if (StringUtils.isEmpty(targetUserId)) {
            return false;
        }
        if (AuthContext.isPlatformAdmin()) {
            return true;
        }
        return targetUserId.equals(AuthContext.userId());
    }

    /**
     * 保存头像。
     * <p>比原实现多了两步校验：后缀白名单（防上传 jsp/html 之类的可执行文件）、
     * 没有后缀时不再让 {@code substring} 抛 StringIndexOutOfBoundsException。</p>
     */
    public String saveAvatar(User user) throws IOException {
        MultipartFile file = user.getAvatarFile();
        if (file == null || file.isEmpty()) {
            return null;
        }
        String oldFileName = file.getOriginalFilename();
        String ext = "";
        if (oldFileName != null && oldFileName.lastIndexOf('.') >= 0) {
            ext = oldFileName.substring(oldFileName.lastIndexOf('.')).toLowerCase();
        }
        if (!ALLOWED_AVATAR_EXT.contains(ext)) {
            logger.warn("拒绝非法的头像文件后缀：{}", oldFileName);
            return null;
        }

        String newFileName = UUID.randomUUID() + ext;
        String filePath = uploadPath + File.separator + "avatar" + File.separator + newFileName;
        File destFile = new File(filePath);
        if (!destFile.getParentFile().exists()) {
            destFile.getParentFile().mkdirs();
        }
        file.transferTo(destFile);
        user.setAvatar(newFileName);
        return newFileName;
    }

    /** 手机号打码：13812345678 → 138****5678 */
    private String maskMobile(String mobile) {
        if (mobile == null || mobile.length() < 7) {
            return mobile;
        }
        return mobile.substring(0, 3) + "****" + mobile.substring(mobile.length() - 4);
    }

    /** 邮箱打码：zhangsan@qq.com → z****n@qq.com */
    private String maskEmail(String email) {
        if (email == null || !email.contains("@")) {
            return email;
        }
        int at = email.indexOf('@');
        String name = email.substring(0, at);
        String domain = email.substring(at);
        if (name.length() <= 2) {
            return name.charAt(0) + "*" + domain;
        }
        return name.charAt(0) + "****" + name.charAt(name.length() - 1) + domain;
    }

    private int parseInt(String s) {
        try {
            return Integer.parseInt(s == null ? "" : s.trim());
        } catch (NumberFormatException e) {
            return -1;
        }
    }
}
