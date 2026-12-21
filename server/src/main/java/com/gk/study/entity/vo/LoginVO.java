package com.gk.study.entity.vo;

import com.gk.study.entity.User;

import java.io.Serializable;

/**
 * 登录接口的响应对象。
 *
 * <p>为什么不直接返回 {@link User} 实体？因为实体里同时装着"用户资料"和
 * "登录凭据（token）"两类东西，直接返回会让"本来只该给本人看的 token"
 * 跟着所有用户查询接口一起流出去。这里把登录场景需要的字段显式列出来，
 * 接口契约就不再受实体增删字段的影响。</p>
 */
public class LoginVO implements Serializable {

    private static final long serialVersionUID = 1L;

    /** 用户 ID，前端存进 localStorage 用于后续请求 */
    private String id;
    private String username;
    private String nickname;
    /** 角色：1 求职者 / 2 企业HR / 3 平台管理员，前端可据此显示不同菜单 */
    private String role;
    private String status;
    private String score;
    private String avatar;
    private String mobile;
    private String email;
    private String description;

    /** 本次登录新签发的 JWT，仅在登录响应里返回一次 */
    private String token;
    /** token 有效期（秒） */
    private long expiresIn;

    public LoginVO() {
    }

    /** 由实体 + 新签发的 token 组装。不会带上 password / 旧 token */
    public static LoginVO of(User user, String token, long ttlMillis) {
        LoginVO vo = new LoginVO();
        if (user != null) {
            vo.id = user.getId();
            vo.username = user.getUsername();
            vo.nickname = user.getNickname();
            vo.role = user.getRole();
            vo.status = user.getStatus();
            vo.score = user.getScore();
            vo.avatar = user.getAvatar();
            vo.mobile = user.getMobile();
            vo.email = user.getEmail();
            vo.description = user.getDescription();
        }
        vo.token = token;
        vo.expiresIn = ttlMillis / 1000L;
        return vo;
    }

    public String getId() {
        return id;
    }

    public String getUsername() {
        return username;
    }

    public String getNickname() {
        return nickname;
    }

    public String getRole() {
        return role;
    }

    public String getStatus() {
        return status;
    }

    public String getScore() {
        return score;
    }

    public String getAvatar() {
        return avatar;
    }

    public String getMobile() {
        return mobile;
    }

    public String getEmail() {
        return email;
    }

    public String getDescription() {
        return description;
    }

    public String getToken() {
        return token;
    }

    public long getExpiresIn() {
        return expiresIn;
    }
}
