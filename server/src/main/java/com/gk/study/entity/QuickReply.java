package com.gk.study.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.io.Serializable;

/**
 * 聊天常用语。
 *
 * <p>每个用户维护自己的一组快捷话术，点击后直接填入聊天输入框。</p>
 */
@Data
@TableName("b_quick_reply")
public class QuickReply implements Serializable {

    @TableId(value = "id", type = IdType.AUTO)
    private Long id;

    /** 所属用户ID */
    private String userId;

    /** 常用语内容 */
    private String content;

    /** 排序值，越小越靠前 */
    private Integer sortOrder;

    /** 创建时间（毫秒时间戳字符串） */
    private String createTime;
}
