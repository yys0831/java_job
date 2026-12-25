package com.gk.study.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.StringUtils;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.gk.study.entity.User;
import com.gk.study.mapper.UserMapper;
import com.gk.study.security.JwtTokenProvider;
import com.gk.study.service.UserService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.util.Arrays;
import java.util.List;

@Service
public class UserServiceImpl extends ServiceImpl<UserMapper, User> implements UserService {

    private static final Logger logger = LoggerFactory.getLogger(UserServiceImpl.class);

    /** 不允许出现在用户列表查询结果里的敏感列 */
    private static final List<String> SENSITIVE_COLUMNS = Arrays.asList("password", "token");

    @Autowired
    UserMapper userMapper;

    @Autowired
    JwtTokenProvider jwtTokenProvider;

    /** 单点登录开关：开启后同账号在新设备登录会使旧 token 失效 */
    @Value("${app.auth.single-session:false}")
    private boolean singleSession;

    @Override
    public List<User> getUserList(String keyword, String role) {
        QueryWrapper<User> queryWrapper = new QueryWrapper<>();
        // 后台用户管理按角色分栏展示（求职者 / 企业 HR / 管理员）
        if (StringUtils.isNotBlank(role)) {
            queryWrapper.eq("role", role);
        }
        if (StringUtils.isNotBlank(keyword)) {
            queryWrapper.like("username", keyword);
        }
        // 只取业务需要的列，password / token 不进入内存
        queryWrapper.select(User.class, field -> !SENSITIVE_COLUMNS.contains(field.getColumn()));
        queryWrapper.orderBy(true, false, "create_time");
        return userMapper.selectList(queryWrapper);
    }

    @Override
    public void createUser(User user) {
        userMapper.insert(user);
    }

    @Override
    public void deleteUser(String id) {
        userMapper.deleteById(id);
    }

    @Override
    public void updateUser(User user) {
        userMapper.updateById(user);
    }

    @Override
    public User getUserByToken(String token) {
        QueryWrapper<User> queryWrapper = new QueryWrapper<>();
        queryWrapper.eq("token", token);
        return userMapper.selectOne(queryWrapper);
    }

    @Override
    public User getUserByUserName(String username) {
        QueryWrapper<User> queryWrapper = new QueryWrapper<>();
        queryWrapper.eq("username", username);
        return userMapper.selectOne(queryWrapper);
    }

    @Override
    public User getUserDetail(String userId) {
        QueryWrapper<User> queryWrapper = new QueryWrapper<>();
        queryWrapper.eq("id", userId);
        return userMapper.selectOne(queryWrapper);
    }

    @Override
    public boolean existsUsername(String username) {
        if (StringUtils.isBlank(username)) {
            return false;
        }
        QueryWrapper<User> queryWrapper = new QueryWrapper<>();
        queryWrapper.eq("username", username);
        return userMapper.selectCount(queryWrapper) > 0;
    }

    @Override
    public String issueToken(User user) {
        if (user == null || user.getId() == null) {
            return null;
        }
        String token = jwtTokenProvider.createToken(user.getId(), user.getUsername(), user.getRole());

        // 落库：一是兼容"按 token 查库"的老逻辑，二是可实现单点登录
        User patch = new User();
        patch.setId(user.getId());
        patch.setToken(token);
        try {
            userMapper.updateById(patch);
        } catch (Exception e) {
            // 写库失败不应阻断本次登录：本次会话仍可用该 token
            logger.warn("token 落库失败（不影响本次登录）：{}", e.getMessage());
        }
        user.setToken(token);
        return token;
    }

    @Override
    public User resolveByToken(String token) {
        if (StringUtils.isBlank(token)) {
            return null;
        }
        String t = token.trim();

        if (jwtTokenProvider.looksLikeJwt(t)) {
            JwtTokenProvider.Payload payload = jwtTokenProvider.parse(t);
            if (payload == null) {
                return null;
            }
            // 每次请求都回库确认用户仍然存在，避免"已删号但 token 还能用"
            User user = getUserDetail(payload.userId);
            if (user == null) {
                logger.debug("token 对应的用户已不存在：{}", payload.userId);
                return null;
            }
            if ("1".equals(user.getStatus())) {
                logger.debug("禁用账号仍在使用旧 token，拒绝本次请求：{}", payload.userId);
                return null;
            }
            if (singleSession && !t.equals(user.getToken())) {
                logger.debug("账号 {} 已在其它位置登录，本次 token 失效", payload.username);
                return null;
            }
            return user;
        }

        // 历史不透明 token：只能查库比对
        User user = getUserByToken(t);
        return user != null && "1".equals(user.getStatus()) ? null : user;
    }

    @Override
    public void updatePassword(String userId, String encodedPassword) {
        if (StringUtils.isBlank(userId) || StringUtils.isBlank(encodedPassword)) {
            return;
        }
        // 只带 id 与 password，其余字段为 null，MyBatis-Plus 默认忽略 null，等价于
        // UPDATE b_user SET password=? WHERE id=?
        User patch = new User();
        patch.setId(userId);
        patch.setPassword(encodedPassword);
        userMapper.updateById(patch);
    }
}
