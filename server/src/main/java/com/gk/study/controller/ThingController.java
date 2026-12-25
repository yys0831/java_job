package com.gk.study.controller;

import com.gk.study.common.APIResponse;
import com.gk.study.common.ResponeCode;
import com.gk.study.entity.Thing;
import com.gk.study.entity.User;
import com.gk.study.entity.Company;
import com.gk.study.permission.Access;
import com.gk.study.permission.AccessLevel;
import com.gk.study.service.ThingService;
import com.gk.study.service.UserService;
import com.gk.study.service.CompanyService;
import com.gk.study.security.AuthContext;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestMethod;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.io.File;
import java.io.IOException;
import java.util.Arrays;
import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/thing")
public class ThingController {

    private final static Logger logger = LoggerFactory.getLogger(ThingController.class);

    /** 允许上传的封面图后缀白名单 */
    private static final List<String> ALLOWED_IMAGE_EXT =
            Arrays.asList(".jpg", ".jpeg", ".png", ".gif", ".bmp", ".webp");

    @Autowired
    ThingService service;

    @Autowired
    UserService userService;

    @Autowired
    CompanyService companyService;

    @Value("${File.uploadPath}")
    private String uploadPath;

    /** 单次列表查询返回的最大条数，防止接口被当成"全表导出"用 */
    @Value("${app.list.max-size:500}")
    private int maxListSize;

    /**
     * 岗位列表 / 搜索
     *
     * @param sort 排序方式：recent 最新、hot 最热、recommend 智能推荐
     * @param userId / token 用于识别推荐对象；登录后由前端带上，未登录则走冷启动
     */
    @RequestMapping(value = "/list", method = RequestMethod.GET)
    public APIResponse list(String keyword, String sort, String c, String tag,
                            String userId, String token){
        List<Thing> list;
        if ("recommend".equals(sort)) {
            // 个性化推荐：CB(基于内容) + Item-CF(协同过滤) + 热度 三路融合
            list = service.getRecommendThingList(resolveUserId(userId, token), keyword, c, tag);
        } else {
            list = service.getThingList(keyword, sort, c, tag);
        }

        // 普通用户只能浏览「上架且审核通过」的岗位；平台管理员后台仍需要看到下架与待审核数据。
        if (!AuthContext.isPlatformAdmin() && list != null) {
            list.removeIf(item -> item == null || !"1".equals(item.getStatus())
                    || !"APPROVED".equals(item.getAuditStatus()));
        }

        // 兜底保护：接口一次性返回全表数据，岗位数据涨到几万条时会把内存和带宽打满。
        // 这里只做上限截断（不改变现有调用方式），真要做分页应改成分页查询。
        if (list != null && list.size() > maxListSize) {
            logger.warn("岗位列表返回 {} 条，超过上限 {}，已截断。建议改为分页查询。",
                    list.size(), maxListSize);
            list = list.subList(0, maxListSize);
        }

        return new APIResponse(ResponeCode.SUCCESS, "查询成功", list);
    }

    /**
     * 解析推荐对象：优先取前端显式传入的 userId，其次用登录 token 反查。
     * 都拿不到时返回 null，由推荐服务走冷启动策略。
     */
    private String resolveUserId(String userId, String token) {
        // 推荐对象必须来自当前登录态，不能通过 query 参数读取别人的偏好模型。
        return AuthContext.isLogin() ? AuthContext.userId() : null;
    }

    @RequestMapping(value = "/detail", method = RequestMethod.GET)
    public APIResponse detail(String id){
        if (StringUtils.isEmpty(id) || !id.trim().matches("\\d+")) {
            return new APIResponse(ResponeCode.FAIL, "岗位标识不合法");
        }
        Thing thing =  service.getThingById(id);
        if (thing == null) {
            // 这条 WARN 是排查"点开职位提示获取详情失败"的第一落点：
            // 前端只会弹一句笼统提示，后端必须说清是"没查到"还是"参数为空"
            logger.warn("岗位详情查询失败：不存在或已下线 id={}", id);
            return new APIResponse(ResponeCode.FAIL, "岗位不存在或已下线");
        }
        boolean owner = AuthContext.userId() != null
                && AuthContext.userId().equals(thing.getUserId());
        boolean publicVisible = "1".equals(thing.getStatus())
                && "APPROVED".equals(thing.getAuditStatus());
        if (!publicVisible && !AuthContext.isPlatformAdmin() && !owner) {
            return new APIResponse(ResponeCode.FAIL, "岗位不存在或已下线");
        }
        // 浏览量 +1。原项目从头到尾没有任何地方累加 pv，
        // 导致"最热排序"和推荐算法里的热度因子用的全是种子数据里的静态值。
        service.increasePv(id);
        logger.debug("岗位详情查询成功 id={} title={}", id, thing.getTitle());
        return new APIResponse(ResponeCode.SUCCESS, "查询成功", thing);
    }

    @Access(level = AccessLevel.ADMIN)
    @RequestMapping(value = "/create", method = RequestMethod.POST)
    @Transactional
    public APIResponse create(Thing thing) throws IOException {
        if (thing == null) {
            return new APIResponse(ResponeCode.FAIL, "岗位参数不能为空");
        }
        // 角色边界：发布岗位是企业 HR 的职责，平台管理员只做管理与审核，不代企业发布
        if (AuthContext.role() != AuthContext.ROLE_HR) {
            logger.warn("发布岗位被拒：非企业HR账号 role={} userId={}", AuthContext.role(), AuthContext.userId());
            return new APIResponse(ResponeCode.FAIL, "仅企业招聘账号可以发布岗位");
        }
        if (!AuthContext.isPlatformAdmin()) {
            if (StringUtils.isEmpty(thing.getCompanyId()) || !ownsCompany(thing.getCompanyId())) {
                return new APIResponse(ResponeCode.FAIL, "只能在本人所属企业下发布岗位");
            }
            thing.setUserId(AuthContext.userId());
        }
        String imageErr = validateImageFile(thing.getImageFile());
        if (imageErr != null) {
            return new APIResponse(ResponeCode.FAIL, imageErr);
        }
        String url = saveThing(thing);
        if(!StringUtils.isEmpty(url)) {
            thing.cover = url;
        }
        // 新发布的岗位先进入待审核，管理员通过后才在前台展示
        thing.setAuditStatus("PENDING");
        service.createThing(thing);
        return new APIResponse(ResponeCode.SUCCESS, "提交成功，等待管理员审核");
    }

    @Access(level = AccessLevel.ADMIN)
    @RequestMapping(value = "/delete", method = RequestMethod.POST)
    public APIResponse delete(String ids){
        if (StringUtils.isEmpty(ids)) {
            return new APIResponse(ResponeCode.FAIL, "请选择要删除的岗位");
        }
        // 批量删除
        String[] arr = ids.split(",");
        for (String id : arr) {
            String thingId = id == null ? "" : id.trim();
            if (thingId.matches("\\d+")) {
                Thing existing = service.getThingById(thingId);
                if (existing != null && (AuthContext.isPlatformAdmin()
                        || AuthContext.userId().equals(existing.getUserId()))) {
                    service.deleteThing(thingId);
                } else if (existing != null) {
                    logger.warn("越权删除岗位被拒绝 userId={} thingId={}", AuthContext.userId(), thingId);
                }
            }
        }
        return new APIResponse(ResponeCode.SUCCESS, "删除成功");
    }

    @Access(level = AccessLevel.ADMIN)
    @RequestMapping(value = "/update", method = RequestMethod.POST)
    @Transactional
    public APIResponse update(Thing thing) throws IOException {
        if (thing == null || thing.getId() == null) {
            return new APIResponse(ResponeCode.FAIL, "缺少岗位标识");
        }
        Thing existing = service.getThingById(String.valueOf(thing.getId()));
        if (existing == null) {
            return new APIResponse(ResponeCode.FAIL, "岗位不存在");
        }
        if (!AuthContext.isPlatformAdmin()
                && !AuthContext.userId().equals(existing.getUserId())) {
            return new APIResponse(ResponeCode.FAIL, "只能修改本人发布的岗位");
        }
        if (!AuthContext.isPlatformAdmin()) {
            thing.setUserId(AuthContext.userId());
            if (StringUtils.isEmpty(thing.getCompanyId())) {
                thing.setCompanyId(existing.getCompanyId());
            } else if (!ownsCompany(thing.getCompanyId())) {
                return new APIResponse(ResponeCode.FAIL, "只能使用本人所属企业");
            }
        }
        String imageErr = validateImageFile(thing.getImageFile());
        if (imageErr != null) {
            return new APIResponse(ResponeCode.FAIL, imageErr);
        }
        String url = saveThing(thing);
        if(!StringUtils.isEmpty(url)) {
            thing.cover = url;
        }
        if (AuthContext.isPlatformAdmin()) {
            // 管理员编辑不改变审核状态，审核动作统一走 /thing/audit
            thing.setAuditStatus(existing.getAuditStatus());
            service.updateThing(thing);
            return new APIResponse(ResponeCode.SUCCESS, "更新成功");
        }
        // HR 修改岗位后需要重新审核
        thing.setAuditStatus("PENDING");
        service.updateThing(thing);
        return new APIResponse(ResponeCode.SUCCESS, "已提交，等待管理员重新审核");
    }

    /**
     * 管理员审核岗位：通过（APPROVED）或驳回（REJECTED）。
     */
    @Access(level = AccessLevel.SUPER)
    @RequestMapping(value = "/audit", method = RequestMethod.POST)
    public APIResponse audit(String id, String auditStatus) {
        if (!AuthContext.isPlatformAdmin()) {
            return new APIResponse(ResponeCode.FAIL, "仅平台管理员可以审核岗位");
        }
        if (StringUtils.isEmpty(id) || !id.trim().matches("\\d+")) {
            return new APIResponse(ResponeCode.FAIL, "岗位标识不合法");
        }
        String target = auditStatus == null ? "" : auditStatus.trim().toUpperCase();
        if (!"APPROVED".equals(target) && !"REJECTED".equals(target)) {
            return new APIResponse(ResponeCode.FAIL, "审核结果不合法");
        }
        Thing existing = service.getThingById(id.trim());
        if (existing == null) {
            return new APIResponse(ResponeCode.FAIL, "岗位不存在");
        }
        service.auditThing(id.trim(), target);
        logger.info("岗位审核完成 id={} title={} auditStatus={} by={}",
                id, existing.getTitle(), target, AuthContext.userId());
        return new APIResponse(ResponeCode.SUCCESS, "APPROVED".equals(target) ? "审核通过" : "已驳回");
    }

    /**
     * 保存岗位封面图。
     *
     * <p>比原实现多了后缀白名单校验：原来的
     * {@code oldFileName.substring(oldFileName.lastIndexOf("."))} 在文件名不含 "." 时
     * 会因为 {@code lastIndexOf} 返回 -1 直接抛 StringIndexOutOfBoundsException；
     * 同时也不限制后缀，等于允许把 .jsp / .html 之类的文件传到 web 目录下。</p>
     */
    public String saveThing(Thing thing) throws IOException {
        MultipartFile file = thing.getImageFile();
        if (file == null || file.isEmpty()) {
            return null;
        }
        String oldFileName = file.getOriginalFilename();
        String ext = "";
        if (oldFileName != null && oldFileName.lastIndexOf('.') >= 0) {
            ext = oldFileName.substring(oldFileName.lastIndexOf('.')).toLowerCase();
        }
        if (!ALLOWED_IMAGE_EXT.contains(ext)) {
            logger.warn("拒绝非法的封面文件后缀：{}", oldFileName);
            return null;
        }

        String newFileName = UUID.randomUUID() + ext;
        String filePath = uploadPath + File.separator + "image" + File.separator + newFileName;
        File destFile = new File(filePath);
        if(!destFile.getParentFile().exists()){
            destFile.getParentFile().mkdirs();
        }
        file.transferTo(destFile);
        thing.cover = newFileName;
        return newFileName;
    }

    private String validateImageFile(MultipartFile file) {
        if (file == null || file.isEmpty()) {
            return null;
        }
        String fileName = file.getOriginalFilename();
        if (fileName == null || fileName.lastIndexOf('.') <= 0) {
            return "封面图片必须带有扩展名";
        }
        String ext = fileName.substring(fileName.lastIndexOf('.')).toLowerCase();
        if (!ALLOWED_IMAGE_EXT.contains(ext)) {
            return "封面图片仅支持 jpg / jpeg / png / gif / bmp / webp 格式";
        }
        return null;
    }

    private boolean ownsCompany(String companyId) {
        if (StringUtils.isEmpty(companyId) || StringUtils.isEmpty(AuthContext.userId())) {
            return false;
        }
        for (Company company : companyService.getUserCompanyList(AuthContext.userId())) {
            if (company.getId() != null && String.valueOf(company.getId()).equals(companyId.trim())) {
                return true;
            }
        }
        return false;
    }


    @Access(level = AccessLevel.LOGIN)
    @RequestMapping(value = "/listUserThingApi", method = RequestMethod.GET)
    public APIResponse listUserThingApi(String userId){
        String targetUserId = AuthContext.isPlatformAdmin() && !StringUtils.isEmpty(userId)
                ? userId.trim() : AuthContext.userId();
        if (StringUtils.isEmpty(targetUserId)) {
            return new APIResponse(ResponeCode.FAIL, "缺少用户标识");
        }
        List<Thing> list = service.getUserThing(targetUserId);

        return new APIResponse(ResponeCode.SUCCESS, "查询成功", list);
    }

}
