package com.gk.study.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import org.springframework.web.multipart.MultipartFile;

import java.io.Serializable;
import java.util.List;

@Data
@TableName("b_thing")
public class Thing implements Serializable {
    @TableId(value = "id",type = IdType.AUTO)
    public Long id;
    @TableField
    public String title;
    @TableField
    public String cover;
    @TableField
    public String description;
    @TableField
    public String education;
    @TableField
    public String status;
    /** 审核状态：PENDING待审核 / APPROVED已通过 / REJECTED已驳回 */
    @TableField
    public String auditStatus;
    @TableField
    public String createTime;
    @TableField
    public String location;
    @TableField
    public String salary;
    @TableField
    public String workExpe;
    @TableField
    public String pv;
    @TableField
    public String recommendCount;
    @TableField
    public String wishCount;
    @TableField
    public String collectCount;
    @TableField
    public Long classificationId;

    @TableField(exist = false)
    public List<Long> tags; // 标签

    @TableField(exist = false)
    public MultipartFile imageFile;

    // ---------------- 以下为推荐模块的非持久化字段 ----------------

    /** 匹配度得分 0~1，仅推荐接口返回 */
    @TableField(exist = false)
    public Double matchScore;

    /** 匹配度百分比展示值，如 92 表示 92% */
    @TableField(exist = false)
    public Integer matchPercent;

    /** 推荐理由，如"与你关注的「Java、Spring Boot」等技能匹配" */
    @TableField(exist = false)
    public String reason;

    /** 所属企业名称，列表/详情展示用 */
    @TableField(exist = false)
    public String companyTitle;

    /** 岗位标签名称列表，列表/详情展示用 */
    @TableField(exist = false)
    public List<String> tagTitles;

    @TableField
    public String userId;
    @TableField
    public String companyId;

}
