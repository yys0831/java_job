package com.gk.study.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

@Data
@TableName("b_resume")
public class Resume {
    @TableId(value = "id",type = IdType.AUTO)
    public Long id;
    @TableField
    public String cover;
    @TableField(exist = false)
    public MultipartFile coverFile;
    @TableField
    public String name;
    @TableField
    public String sex;
    @TableField
    public String birthday;
    @TableField
    public String raw;
    @TableField(exist = false)
    public MultipartFile rawFile;
    @TableField
    public String education;
    @TableField
    public String school;
    @TableField
    public String email;
    @TableField
    public String mobile;

    // ---- 在线简历扩展字段（Boss 直聘风格） ----
    @TableField
    public String expectPosition;
    @TableField
    public String expectCity;
    @TableField
    public String expectSalary;
    @TableField
    public String workYears;
    @TableField
    public String advantage;
    @TableField
    public String skills;

    @TableField
    public String userId;

    /**
     * 经历段落（工作 / 项目 / 教育），真实数据在 b_resume_section。
     * 非表字段，查询详情时一并装配返回。
     */
    @TableField(exist = false)
    public List<ResumeSection> sections;

    /** Existing attachments, assembled from b_resume_attachment and legacy raw. */
    @TableField(exist = false)
    public List<ResumeAttachment> attachments;
}

