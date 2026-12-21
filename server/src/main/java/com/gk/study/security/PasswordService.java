package com.gk.study.security;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.util.DigestUtils;

import java.nio.charset.StandardCharsets;
import java.util.regex.Pattern;

/**
 * 密码加密与校验服务。
 *
 * <p><b>为什么把 MD5 换成 BCrypt？</b></p>
 * <table border="1">
 *   <tr><th>对比项</th><th>MD5(密码+固定盐)</th><th>BCrypt</th></tr>
 *   <tr><td>设计用途</td><td>快速摘要，追求快</td><td>专为口令存储设计，故意慢</td></tr>
 *   <tr><td>加盐</td><td>全库共用一个静态盐</td> <td>每个密码内嵌随机盐</td></tr>
 *   <tr><td>抗彩虹表</td><td>弱（盐泄露即全库可查表）</td><td>强</td></tr>
 *   <tr><td>抗暴力破解</td><td>GPU 每秒可算百亿次</td><td>可通过 cost 因子调慢，单次 ≈ 100ms</td></tr>
 *   <tr><td>彩虹表/碰撞</td><td>MD5 已被证明碰撞可构造</td><td>无已知有效攻击</td></tr>
 * </table>
 *
 * <p><b>兼容策略（平滑迁移）：</b>项目历史数据里存的是 MD5 密文，直接换成 BCrypt
 * 会导致所有老账号登不上。所以这里采用"双算法识别 + 登录时自动升级"：</p>
 * <ol>
 *   <li>{@link #matches} 先看库里存的是不是 BCrypt 密文（以 {@code $2a$/$2b$/$2y$} 开头），是就走 BCrypt 校验；</li>
 *   <li>否则按旧的 {@code MD5(明文 + abcd1234)} 校验，保证老账号仍能登录；</li>
 *   <li>登录成功后发现是旧哈希，由 Controller 调 {@link #encode} 重算并回写数据库，
 *       用户下次登录就是纯 BCrypt 了 —— 全程用户无感知。</li>
 * </ol>
 */
@Service
public class PasswordService {

    private static final Logger logger = LoggerFactory.getLogger(PasswordService.class);

    /** 旧版遗留的固定盐，仅用于校验历史数据，新数据不再使用 */
    private static final String LEGACY_SALT = "abcd1234";

    /** BCrypt 密文特征：$2a$10$... / $2b$... / $2y$... */
    private static final Pattern BCRYPT_PATTERN = Pattern.compile("^\\$2[aby]?\\$\\d{2}\\$.*$");

    /** 旧版 MD5 密文特征：32 位十六进制 */
    private static final Pattern MD5_PATTERN = Pattern.compile("^[0-9a-fA-F]{32}$");

    /** BCrypt 的工作因子。10 大约单次 60~100ms，是"用户无感"与"暴力破解足够贵"的平衡点。 */
    private static final int BCRYPT_STRENGTH = 10;

    private final BCryptPasswordEncoder encoder = new BCryptPasswordEncoder(BCRYPT_STRENGTH);

    /** 生成 BCrypt 密文（每次调用结果都不同，因为盐随机） */
    public String encode(String rawPassword) {
        return encoder.encode(rawPassword);
    }

    /**
     * 校验密码。自动识别 BCrypt 与旧版 MD5 两种密文格式。
     *
     * @param rawPassword    用户提交的明文
     * @param storedPassword 数据库里存的密文
     * @return 匹配返回 true
     */
    public boolean matches(String rawPassword, String storedPassword) {
        if (rawPassword == null || storedPassword == null || storedPassword.isEmpty()) {
            return false;
        }
        if (isBcrypt(storedPassword)) {
            try {
                return encoder.matches(rawPassword, storedPassword);
            } catch (Exception e) {
                logger.warn("BCrypt 校验异常：{}", e.getMessage());
                return false;
            }
        }
        if (isLegacyMd5(storedPassword)) {
            return storedPassword.equalsIgnoreCase(legacyMd5(rawPassword));
        }
        logger.warn("无法识别的密码密文格式，拒绝登录校验");
        return false;
    }

    /** 库里是否存的是旧版 MD5 密文 —— 是则需要升级为 BCrypt */
    public boolean needsUpgrade(String storedPassword) {
        return isLegacyMd5(storedPassword);
    }

    public boolean isBcrypt(String storedPassword) {
        return storedPassword != null && BCRYPT_PATTERN.matcher(storedPassword).matches();
    }

    private boolean isLegacyMd5(String storedPassword) {
        return storedPassword != null && MD5_PATTERN.matcher(storedPassword).matches();
    }

    /**
     * 旧版摘要算法，<b>仅为兼容历史数据保留</b>。
     * 新代码一律使用 {@link #encode(String)}，不要再调用本方法写入数据库。
     */
    public static String legacyMd5(String rawPassword) {
        return DigestUtils.md5DigestAsHex((rawPassword + LEGACY_SALT).getBytes(StandardCharsets.UTF_8));
    }

    /**
     * 口令强度校验。
     *
     * @return null 表示通过；否则返回给用户看的错误提示
     */
    public String validate(String rawPassword) {
        if (rawPassword == null || rawPassword.trim().isEmpty()) {
            return "密码不能为空";
        }
        if (rawPassword.length() < 6) {
            return "密码长度不能少于 6 位";
        }
        // BCrypt 只取前 72 字节参与运算，超长部分无效，索性限制在 32 位以内
        if (rawPassword.length() > 32) {
            return "密码长度不能超过 32 位";
        }
        if (rawPassword.trim().length() != rawPassword.length()) {
            return "密码首尾不能包含空格";
        }
        return null;
    }
}
