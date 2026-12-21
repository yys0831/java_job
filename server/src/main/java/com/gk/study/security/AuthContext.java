package com.gk.study.security;

import com.gk.study.entity.User;

/**
 * 当前登录用户的线程上下文。
 *
 * <p>身份识别统一由 {@code JwtAuthFilter} 完成，识别结果放进这里；
 * 后续的拦截器、Controller、Service 都从这里取，<b>避免每个环节都去查一次数据库</b>。</p>
 *
 * <p>用 {@link ThreadLocal} 承载：一次 HTTP 请求由同一个线程处理到底，
 * 天然隔离不同请求；请求结束必须在 finally 里 {@link #clear()}，
 * 否则线程池复用线程会造成"下个请求莫名其妙已登录"的越权问题。</p>
 */
public final class AuthContext {

    /** 角色：求职者 */
    public static final int ROLE_USER = 1;
    /** 角色：企业 HR */
    public static final int ROLE_HR = 2;
    /** 角色：平台管理员 */
    public static final int ROLE_ADMIN = 3;

    private static final ThreadLocal<User> HOLDER = new ThreadLocal<>();

    private AuthContext() {
    }

    public static void set(User user) {
        HOLDER.set(user);
    }

    /** 当前登录用户，未登录返回 null */
    public static User get() {
        return HOLDER.get();
    }

    /** 当前登录用户 ID，未登录返回 null */
    public static String userId() {
        User u = HOLDER.get();
        return u == null ? null : u.getId();
    }

    /** 当前登录用户的角色码，未登录返回 -1 */
    public static int role() {
        User u = HOLDER.get();
        return u == null ? -1 : parseInt(u.getRole());
    }

    /** 是否已登录 */
    public static boolean isLogin() {
        return HOLDER.get() != null;
    }

    /**
     * 是否具备"管理级"权限：企业 HR 与平台管理员。
     * 与 {@code AccessLevel.ADMIN} 注解的语义保持一致。
     */
    public static boolean isAdminLevel() {
        int r = role();
        return r == ROLE_HR || r == ROLE_ADMIN;
    }

    /** 是否为平台管理员（全站数据权限） */
    public static boolean isPlatformAdmin() {
        return role() == ROLE_ADMIN;
    }

    public static void clear() {
        HOLDER.remove();
    }

    private static int parseInt(String s) {
        try {
            return Integer.parseInt(s == null ? "" : s.trim());
        } catch (NumberFormatException e) {
            return -1;
        }
    }
}
