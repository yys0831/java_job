package com.gk.study.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

/** A file attached to a resume. */
@Data
@TableName("b_resume_attachment")
public class ResumeAttachment {
    @TableId(value = "id", type = IdType.AUTO)
    private Long id;

    @TableField
    private Long resumeId;

    /** Safe generated file name on disk. */
    @TableField
    private String storedName;

    /** Original file name shown to the resume owner and HR. */
    @TableField
    private String originalName;

    @TableField
    private Integer sortNo;
}
