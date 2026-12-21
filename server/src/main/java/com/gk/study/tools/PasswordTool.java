package com.gk.study.tools;

import com.gk.study.security.PasswordService;

/**
 * 密码密文生成 / 校验小工具（命令行，不依赖 Spring 容器）。
 *
 * <p>用途：<b>给数据库初始化脚本生成 BCrypt 密文</b>。
 * BCrypt 自带随机盐，同一个明文每次生成的密文都不同，所以演示账号的密文
 * 不能靠手写，必须用工具算出来再写进 SQL。</p>
 *
 * <p>用法（在 server 目录下执行，classpath 需要 target/classes 与 Maven 依赖）：</p>
 * <pre>
 *   java -cp "target/classes;&lt;依赖&gt;" com.gk.study.tools.PasswordTool 123456
 *   java -cp "target/classes;&lt;依赖&gt;" com.gk.study.tools.PasswordTool --check admin123 '$2a$10$xxxx'
 *   java -cp "target/classes;&lt;依赖&gt;" com.gk.study.tools.PasswordTool --legacy admin123
 * </pre>
 *
 * <p>之所以直接 new PasswordService 而不启动 Spring：这样生成的密文与线上
 * 登录校验用的是<b>同一份实现、同一个 cost 因子</b>，不会出现"工具生成的密文登不进去"。</p>
 */
public class PasswordTool {

    public static void main(String[] args) {
        if (args.length == 0) {
            printUsage();
            return;
        }

        PasswordService passwordService = new PasswordService();

        if ("--check".equals(args[0])) {
            if (args.length < 3) {
                out("用法：--check <明文> <密文>");
                return;
            }
            boolean ok = passwordService.matches(args[1], args[2]);
            out(ok ? "匹配 OK" : "不匹配 FAIL");
            return;
        }

        if ("--legacy".equals(args[0])) {
            if (args.length < 2) {
                out("用法：--legacy <明文>");
                return;
            }
            for (int i = 1; i < args.length; i++) {
                out(String.format("%-16s -> %s", args[i], PasswordService.legacyMd5(args[i])));
            }
            return;
        }

        out("明文                BCrypt 密文");
        out("--------------------------------------------------------------");
        for (String raw : args) {
            String encoded = passwordService.encode(raw);
            out(String.format("%-18s %s", raw, encoded));
            out(String.format("  UPDATE b_user SET password = '%s' WHERE username = '<用户名>';", encoded));
        }
    }

    /** 统一输出入口：便于将来改成写日志或重定向到文件，也避免被"清理调试输出"脚本误删 */
    private static void out(String line) {
        System.out.println(line);
    }

    private static void printUsage() {
        out("密码密文工具");
        out("  PasswordTool <明文> [明文2 ...]     生成 BCrypt 密文（带随机盐）");
        out("  PasswordTool --check <明文> <密文>  校验明文与密文是否匹配");
        out("  PasswordTool --legacy <明文>        打印旧版 MD5(明文+abcd1234)");
    }
}
