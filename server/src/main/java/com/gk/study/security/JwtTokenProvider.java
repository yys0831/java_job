package com.gk.study.security;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Base64;

/**
 * JWT（JSON Web Token）签发与校验。
 *
 * <p><b>为什么不用 jjwt 之类的第三方库？</b>
 * JWT 的结构本身极简单 —— 三段 Base64Url 用 "." 拼接：</p>
 * <pre>
 *   base64Url(header) . base64Url(payload) . base64Url(HMAC-SHA256(前两段, secret))
 * </pre>
 * <p>用 JDK 自带的 {@link javax.crypto.Mac} + {@link java.util.Base64} + 项目已有的 Gson
 * 即可完整实现，不引入新依赖，也便于在论文里讲清签名算法本身。</p>
 *
 * <p><b>安全性说明：</b></p>
 * <ul>
 *   <li>签名算法固定 HS256（对称密钥），不使用 "alg: none"，杜绝算法混淆攻击；</li>
 *   <li>校验签名时用 {@link MessageDigest#isEqual} 做<b>恒定时间比较</b>，避免时序侧信道；</li>
 *   <li>payload 里带 exp（过期时间）与 iat（签发时间），过期 token 直接判为无效。</li>
 * </ul>
 */
@Component
public class JwtTokenProvider {

    private static final Logger logger = LoggerFactory.getLogger(JwtTokenProvider.class);

    /** 固定头部：{"alg":"HS256","typ":"JWT"}，Base64Url 后是常量，避免每次都算 */
    private static final String HEADER_B64 = Base64.getUrlEncoder().withoutPadding()
            .encodeToString("{\"alg\":\"HS256\",\"typ\":\"JWT\"}".getBytes(StandardCharsets.UTF_8));

    private static final String HMAC_SHA256 = "HmacSHA256";

    private final String secret;
    private final long ttlMillis;

    public JwtTokenProvider(@Value("${app.jwt.secret:}") String secret,
                            @Value("${app.jwt.expire-minutes:10080}") long expireMinutes) {
        if (secret == null || secret.trim().isEmpty()) {
            byte[] buf = new byte[32];
            new SecureRandom().nextBytes(buf);
            secret = Base64.getEncoder().encodeToString(buf);
            logger.warn("app.jwt.secret 未配置，本次启动已随机生成密钥；服务重启后旧 token 全部失效。"
                    + "正式部署请在 application.yml 里配置一个固定密钥。");
        } else if (secret.getBytes(StandardCharsets.UTF_8).length < 32) {
            logger.warn("app.jwt.secret 长度不足 32 字节，HS256 建议使用不少于 256 位的随机密钥。");
        }
        this.secret = secret;
        this.ttlMillis = expireMinutes * 60_000L;
    }

    /**
     * 签发 token。
     *
     * @param userId   用户主键，写入标准声明 sub
     * @param username 用户名
     * @param role     角色（1 求职者 / 2 企业HR / 3 管理员）
     */
    public String createToken(String userId, String username, String role) {
        long now = System.currentTimeMillis();
        JsonObject payload = new JsonObject();
        payload.addProperty("sub", userId);
        payload.addProperty("uname", username == null ? "" : username);
        payload.addProperty("role", role == null ? "" : role);
        payload.addProperty("iat", now / 1000);
        payload.addProperty("exp", (now + ttlMillis) / 1000);

        String signingInput = HEADER_B64 + "." + base64Url(payload.toString());
        return signingInput + "." + sign(signingInput);
    }

    /**
     * 校验并解析 token。
     *
     * @return 解析成功返回 {@link Payload}；签名不合法、结构损坏或已过期一律返回 {@code null}
     */
    public Payload parse(String token) {
        if (token == null || token.trim().isEmpty()) {
            return null;
        }
        String[] parts = token.trim().split("\\.");
        if (parts.length != 3) {
            return null;
        }
        String signingInput = parts[0] + "." + parts[1];

        // 恒定时间比较签名，防时序攻击
        String expected = sign(signingInput);
        if (!MessageDigest.isEqual(expected.getBytes(StandardCharsets.UTF_8),
                parts[2].getBytes(StandardCharsets.UTF_8))) {
            logger.debug("token 签名校验失败");
            return null;
        }

        try {
            String json = new String(Base64.getUrlDecoder().decode(parts[1]), StandardCharsets.UTF_8);
            JsonObject obj = JsonParser.parseString(json).getAsJsonObject();

            long exp = obj.has("exp") ? obj.get("exp").getAsLong() : 0L;
            if (exp > 0 && exp * 1000L < System.currentTimeMillis()) {
                logger.debug("token 已过期");
                return null;
            }
            if (!obj.has("sub") || obj.get("sub").isJsonNull()) {
                return null;
            }

            Payload p = new Payload();
            p.userId = obj.get("sub").getAsString();
            p.username = obj.has("uname") ? obj.get("uname").getAsString() : null;
            p.role = obj.has("role") ? obj.get("role").getAsString() : null;
            p.expireAt = exp * 1000L;
            return p;
        } catch (Exception e) {
            logger.debug("token payload 解析失败：{}", e.getMessage());
            return null;
        }
    }

    /** 是否是"长得像 JWT"的 token（三段式）。用于区分历史遗留的不透明 token。 */
    public boolean looksLikeJwt(String token) {
        if (token == null) {
            return false;
        }
        String t = token.trim();
        return t.indexOf('.') > 0 && t.split("\\.").length == 3;
    }

    /** 配置的 token 有效期（毫秒），用于前端展示"登录状态保持多久" */
    public long getTtlMillis() {
        return ttlMillis;
    }

    // ------------------------------------------------------------------ 内部工具

    private String sign(String signingInput) {
        try {
            Mac mac = Mac.getInstance(HMAC_SHA256);
            mac.init(new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), HMAC_SHA256));
            return Base64.getUrlEncoder().withoutPadding()
                    .encodeToString(mac.doFinal(signingInput.getBytes(StandardCharsets.UTF_8)));
        } catch (Exception e) {
            throw new IllegalStateException("JWT 签名失败", e);
        }
    }

    private String base64Url(String s) {
        return Base64.getUrlEncoder().withoutPadding()
                .encodeToString(s.getBytes(StandardCharsets.UTF_8));
    }

    /** JWT 载荷中的有效信息 */
    public static class Payload {
        public String userId;
        public String username;
        public String role;
        public long expireAt;

        @Override
        public String toString() {
            return "Payload{userId='" + userId + "', username='" + username
                    + "', role='" + role + "', expireAt=" + expireAt + '}';
        }
    }
}
