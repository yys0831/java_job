package com.gk.study.security;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Service;

import java.util.regex.Pattern;

/**
 * 密码加密与校验服务。
 *
 * <p>统一使用 BCrypt 存储口令：BCrypt 自带随机盐、计算成本可调，
 * 比 MD5 等快速摘要算法更适合口令存储。</p>
 */
@Service
public class PasswordService {

    private static final Logger logger = LoggerFactory.getLogger(PasswordService.class);

    /** BCrypt 密文特征：$2a$10$... / $2b$... / $2y$... */
    private static final Pattern BCRYPT_PATTERN = Pattern.compile("^\\$2[aby]?\\$\\d{2}\\$.*$");

    /** BCrypt 的工作因子。10 大约单次 60~100ms，是"用户无感"与"暴力破解足够贵"的平衡点。 */
    private static final int BCRYPT_STRENGTH = 10;

    private final BCryptPasswordEncoder encoder = new BCryptPasswordEncoder(BCRYPT_STRENGTH);

    /** 生成 BCrypt 密文（每次调用结果都不同，因为盐随机） */
    public String encode(String rawPassword) {
        return encoder.encode(rawPassword);
    }

    /**
     * 校验密码，只接受 BCrypt 密文。
     *
     * @param rawPassword    用户提交的明文
     * @param storedPassword 数据库里存的密文
     * @return 匹配返回 true
     */
    public boolean matches(String rawPassword, String storedPassword) {
        if (rawPassword == null || storedPassword == null || storedPassword.isEmpty()) {
            return false;
        }
        if (!isBcrypt(storedPassword)) {
            logger.warn("无法识别的密码密文格式（非 BCrypt），拒绝登录校验");
            return false;
        }
        try {
            return encoder.matches(rawPassword, storedPassword);
        } catch (Exception e) {
            logger.warn("BCrypt 校验异常：{}", e.getMessage());
            return false;
        }
    }

    public boolean isBcrypt(String storedPassword) {
        return storedPassword != null && BCRYPT_PATTERN.matcher(storedPassword).matches();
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
