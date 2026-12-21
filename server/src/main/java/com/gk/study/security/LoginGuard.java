package com.gk.study.security;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.util.Iterator;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 登录失败次数限制（防暴力破解）。
 *
 * <p>策略：以「用户名 + 客户端 IP」为维度计数，连续失败
 * {@code app.login.max-fail} 次后锁定 {@code app.login.lock-minutes} 分钟。
 * 锁定期间即使密码正确也拒绝登录，并明确告知剩余锁定时间。</p>
 *
 * <p><b>为什么把 IP 也纳入 key？</b>只按用户名计数的话，攻击者可以故意用错误密码
 * 反复尝试某个账号，把真实用户"锁死"（拒绝服务）。加上 IP 后，
 * 锁定的是"这个 IP 对这个账号的尝试"，正常用户从自己 IP 登录不受影响。</p>
 *
 * <p><b>实现取舍：</b>这里用 {@link ConcurrentHashMap} 放在 JVM 内存里，
 * 单机部署够用、零依赖。若将来多实例部署，应换成 Redis 的
 * {@code INCR + EXPIRE}，本类的对外方法签名不需要变。</p>
 */
@Component
public class LoginGuard {

    private static final Logger logger = LoggerFactory.getLogger(LoginGuard.class);

    /** 避免攻击者用海量随机用户名把内存打爆的上限 */
    private static final int MAX_TRACKED = 5000;

    private static final String KEY_SEPARATOR = "@";

    private final int maxFail;
    private final long lockMillis;

    private final Map<String, Attempt> attempts = new ConcurrentHashMap<>();

    public LoginGuard(@Value("${app.login.max-fail:5}") int maxFail,
                      @Value("${app.login.lock-minutes:15}") long lockMinutes) {
        this.maxFail = Math.max(1, maxFail);
        this.lockMillis = Math.max(1, lockMinutes) * 60_000L;
    }

    /** 组装计数维度：用户名 + IP */
    public String key(String username, String ip) {
        String u = username == null ? "-" : username.trim().toLowerCase();
        String i = (ip == null || ip.trim().isEmpty()) ? "-" : ip.trim();
        return u + KEY_SEPARATOR + i;
    }

    /**
     * 查询是否处于锁定期。
     *
     * @return 剩余锁定秒数；0 表示未锁定
     */
    public long lockedSeconds(String key) {
        Attempt a = attempts.get(key);
        if (a == null) {
            return 0L;
        }
        long remain = a.lockUntil - System.currentTimeMillis();
        if (remain <= 0) {
            // 锁定已过期，顺手清理
            if (a.lockUntil > 0) {
                attempts.remove(key, a);
            }
            return 0L;
        }
        return (remain + 999) / 1000;
    }

    /**
     * 记录一次登录失败。
     *
     * @return 剩余可尝试次数；已触发锁定时返回 0
     */
    public int fail(String key) {
        evictIfTooMany();
        Attempt a = attempts.computeIfAbsent(key, k -> new Attempt());
        synchronized (a) {
            a.failCount++;
            if (a.failCount >= maxFail) {
                a.lockUntil = System.currentTimeMillis() + lockMillis;
                a.failCount = 0;
                logger.warn("账号 {} 连续登录失败已达 {} 次，锁定 {} 分钟",
                        key, maxFail, lockMillis / 60_000L);
                return 0;
            }
            return maxFail - a.failCount;
        }
    }

    /** 登录成功，清除失败计数 */
    public void success(String key) {
        attempts.remove(key);
    }

    /** 统一对外话术，避免泄露"用户名是否存在" */
    public String lockedMessage(long seconds) {
        long minutes = Math.max(1, (seconds + 59) / 60);
        return "登录失败次数过多，账号已被临时锁定，请 " + minutes + " 分钟后再试";
    }

    /**
     * 惰性清理：条目数超过上限时，把已经过期且无锁定状态的记录丢掉。
     * 正常业务量下几乎不会触发，属于防内存泄漏的兜底。
     */
    private void evictIfTooMany() {
        if (attempts.size() < MAX_TRACKED) {
            return;
        }
        long now = System.currentTimeMillis();
        Iterator<Map.Entry<String, Attempt>> it = attempts.entrySet().iterator();
        while (it.hasNext() && attempts.size() > MAX_TRACKED * 0.8) {
            Attempt a = it.next().getValue();
            if (a.lockUntil < now) {
                it.remove();
            }
        }
    }

    private static class Attempt {
        int failCount;
        long lockUntil;
    }
}
