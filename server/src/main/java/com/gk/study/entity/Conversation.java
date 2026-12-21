package com.gk.study.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.io.Serializable;

/**
 * 聊天会话（一次"求职者 <-> 招聘方"围绕某个岗位的沟通）。
 *
 * <p>表设计见 sql/05_chat.sql 的注释。这里只说实体层面的两个约定：</p>
 * <ul>
 *   <li>除主键 id 外<b>全部用 String</b>，与项目其它实体保持一致
 *       （计数列在库里是 INT，MyBatis 用 rs.getString 读取，隐式转换没问题）；</li>
 *   <li>带 {@code @TableField(exist = false)} 的字段是"查询时顺带带出来的展示信息"，
 *       不落库 —— 由 {@code ConversationMapper.selectMyConversations} 的联表 SQL 填充。</li>
 * </ul>
 */
@Data
@TableName("b_conversation")
public class Conversation implements Serializable {

    @TableId(value = "id", type = IdType.AUTO)
    public Long id;

    /** 求职者用户ID */
    @TableField
    public String userId;

    /** 招聘方(HR)用户ID */
    @TableField
    public String hrId;

    /** 关联岗位ID，'0' 表示不关联具体岗位 */
    @TableField
    public String thingId;

    /** 最后一条消息摘要 */
    @TableField
    public String lastContent;

    /** 最后消息时间（毫秒时间戳） */
    @TableField
    public String lastTime;

    /** 求职者一侧未读数 */
    @TableField
    public String userUnread;

    /** 招聘方一侧未读数 */
    @TableField
    public String hrUnread;

    @TableField
    public String createTime;

    // ---------------- 以下为非持久化字段，仅供前端展示 ----------------

    /** 对方用户ID（我若是求职者则是 HR，反之亦然） */
    @TableField(exist = false)
    public String peerId;

    /** 对方昵称 */
    @TableField(exist = false)
    public String peerName;

    /** 对方头像文件名 */
    @TableField(exist = false)
    public String peerAvatar;

    /** 关联岗位名称 */
    @TableField(exist = false)
    public String thingTitle;

    /** 以"当前登录者"为视角的未读数 */
    @TableField(exist = false)
    public String unread;

    /**
     * 当前登录者在该会话里的身份：{@code user}（求职者）或 {@code hr}（招聘方）。
     * 前端据此决定气泡靠左还是靠右、以及页面标题显示"沟通 HR"还是"沟通求职者"。
     */
    @TableField(exist = false)
    public String myRole;
}
