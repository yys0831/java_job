package com.gk.study.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.io.Serializable;

/**
 * 用户技能标签关联表
 * <p>
 * 这是「岗位智能推荐」中"用户显式画像"的数据来源：
 * 用户在个人中心勾选的技能标签（Java、Spring Boot、Vue ...）会写入本表，
 * 推荐时与岗位标签做余弦相似度匹配。
 */
@Data
@TableName("b_user_tag")
public class UserTag implements Serializable {
    @TableId(value = "id", type = IdType.AUTO)
    public Long id;
    @TableField
    public String userId;
    @TableField
    public Long tagId;
    /** 用户自评熟练度 1~5，参与画像权重计算 */
    @TableField
    public String weight;
}
