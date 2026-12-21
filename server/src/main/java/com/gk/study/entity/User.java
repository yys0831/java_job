package com.gk.study.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.fasterxml.jackson.annotation.JsonFormat;
import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import lombok.Data;
import org.springframework.web.multipart.MultipartFile;

import java.io.Serializable;

@Data
@TableName("b_user")
public class User implements Serializable {
    public static final int NormalUser = 1;
    public static final int DemoUser = 2;
    public static final int AdminUser = 3;

    @TableId(value = "id",type = IdType.AUTO)
    public String id;
    @TableField
    public String username;
    /**
     * 密码密文。
     *
     * <p>加 {@link JsonIgnore} 是为了<b>从源头堵住密文外泄</b>：原项目
     * {@code /api/user/list}、{@code /api/user/detail} 这两个接口会把整个 User
     * 对象序列化出去，password 字段也一并返回，等于把全库密码哈希公开了。
     * 在这里忽略后，任何接口都不会再序列化出该字段（数据库读写不受影响）。</p>
     */
    @TableField
    @JsonIgnore
    public String password;
    @TableField(exist = false)
    @JsonIgnore
    public String rePassword;
    @TableField
    public String nickname;
    @TableField
    public String mobile;
    @TableField
    public String email;
    @TableField
    public String description;
    @TableField
    public String role;
    @TableField
    public String status;
    @TableField
    public String score;
    @TableField
    public String avatar;
    @TableField(exist = false)
    public MultipartFile avatarFile;
    /**
     * 当前有效的登录令牌。
     *
     * <p>同样禁止序列化：{@code /user/detail?userId=2} 若能读出别人的 token，
     * 就等价于可以冒充任意用户，属于严重越权。token 只在登录接口的
     * 响应对象 {@code LoginVO} 里单独返回给本人。</p>
     */
    @TableField
    @JsonIgnore
    public String token;
    @TableField
    public String createTime;
    @TableField
    public String pushEmail;
    @TableField
    public String pushSwitch;



}
