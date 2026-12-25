package com.gk.study.service;


import com.gk.study.entity.User;

import java.util.List;

public interface UserService {

    /**
     * 后台用户列表。
     * <p>实现里刻意<b>不查询 password / token 两列</b>，避免密文与登录凭据
     * 在无必要的情况下离开数据库（最小权限原则）。</p>
     */
    List<User> getUserList(String keyword, String role);

    void createUser(User user);
    void deleteUser(String id);

    void updateUser(User user);

    /** 按 token 精确查库。保留给历史不透明 token 兜底使用 */
    User getUserByToken(String token);

    User getUserByUserName(String username);

    User getUserDetail(String userId);

    /**
     * 登录成功后签发 JWT，并写入 {@code b_user.token}。
     *
     * @return 新签发的 token
     */
    String issueToken(User user);

    /**
     * 解析登录态：拿到 token 后判断它代表哪个用户。
     *
     * <p>策略是"JWT 优先，旧 token 兜底"：</p>
     * <ol>
     *   <li>形如 {@code xxx.yyy.zzz} → 按 JWT 校验签名与过期时间，通过后按 sub 查库，
     *       保证账号被删除后 token 立即失效；</li>
     *   <li>否则视为数据库里存的不透明 token（历史数据），直接查库比对；</li>
     *   <li>开启 {@code app.auth.single-session} 时，还会比对库里的 token 是否仍等于本次传入值，
     *       不等说明该账号已在别处重新登录，本次视为失效（可用于"踢下线"）。</li>
     * </ol>
     *
     * @return 有效则返回用户，否则返回 null
     */
    User resolveByToken(String token);

    /** 只更新密码列（写入 BCrypt 密文） */
    void updatePassword(String userId, String encodedPassword);

    /** 用户名是否已被占用（注册/新增用户时查重） */
    boolean existsUsername(String username);
}
