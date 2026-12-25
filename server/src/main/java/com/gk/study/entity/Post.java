package com.gk.study.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import org.springframework.web.multipart.MultipartFile;

@Data
@TableName("b_post")
public class Post {
    @TableId(value = "id",type = IdType.AUTO)
    public Long id;
    @TableField
    public String resumeId;
    @TableField
    public String userId;
    @TableField
    public String thingId;
    @TableField
    public String companyId;
    @TableField
    public String createTime;

    /** 投递状态：PENDING待处理 / VIEWED已查看 / INVITED待确认 / INTERVIEWING面试中 / HIRED录用 / REJECTED未通过 / INVITE_REJECTED已拒绝面试 */
    @TableField
    public String status;

    /** 面试时间 */
    @TableField
    public String interviewTime;

    /** 面试方式：ONLINE线上 / OFFLINE线下 */
    @TableField
    public String interviewMode;

    /** 面试地点或线上会议链接 */
    @TableField
    public String interviewPlace;

    /** 面试补充说明 */
    @TableField
    public String interviewRemark;

    @TableField(exist = false)
    public String name;

    @TableField(exist = false)
    public String raw;

    /** 关联岗位名称（仅列表查询时带出，用于展示） */
    @TableField(exist = false)
    public String thingTitle;
}
