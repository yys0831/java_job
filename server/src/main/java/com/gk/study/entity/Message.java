package com.gk.study.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.io.Serializable;

/**
 * 聊天消息。
 *
 * <p>字段风格与项目其余实体一致：除主键外全部 String。
 * 其中 {@code isRead} 在库里是 {@code varchar(4)} 的 '0'/'1'，
 * 与 b_user.status、b_thing.status 同样是"字符串状态位"。</p>
 */
@Data
@TableName("b_message")
public class Message implements Serializable {

    @TableId(value = "id", type = IdType.AUTO)
    public Long id;

    @TableField
    public String conversationId;

    /** 发送者用户ID */
    @TableField
    public String fromUserId;

    /** 接收者用户ID */
    @TableField
    public String toUserId;

    @TableField
    public String content;

    /** '0' 未读 / '1' 已读 */
    @TableField
    public String isRead;

    /** 发送时间（毫秒时间戳） */
    @TableField
    public String createTime;

    // ---------------- 非持久化展示字段 ----------------

    /** 发送者昵称，前端气泡上显示 */
    @TableField(exist = false)
    public String fromName;
}
