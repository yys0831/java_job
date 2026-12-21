package com.gk.study.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

/**
 * 简历经历段落。
 *
 * <p>工作经历（WORK）、项目经历（PROJECT）、教育经历（EDU）三类段落的字段高度同构
 * （机构名称 / 角色 / 起止时间 / 描述），因此合在一张 b_resume_section 表里用
 * {@code type} 区分，而不是拆成三张表 —— 既省掉三套 CRUD，也避免了渲染在线简历时
 * 三表 JOIN。一份简历对应多条段落，构成一对多关系。</p>
 */
@Data
@TableName("b_resume_section")
public class ResumeSection {

    /** 段落类型：工作经历 */
    public static final String TYPE_WORK = "WORK";
    /** 段落类型：项目经历 */
    public static final String TYPE_PROJECT = "PROJECT";
    /** 段落类型：教育经历 */
    public static final String TYPE_EDU = "EDU";

    @TableId(value = "id", type = IdType.AUTO)
    public Long id;
    @TableField
    public String resumeId;
    @TableField
    public String type;
    @TableField
    public String title;
    @TableField
    public String subtitle;
    @TableField
    public String startDate;
    @TableField
    public String endDate;
    @TableField
    public String description;
    @TableField
    public Integer sortNo;
}
