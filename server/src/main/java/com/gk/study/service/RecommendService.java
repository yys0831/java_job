package com.gk.study.service;

import com.gk.study.entity.Thing;

import java.util.List;

/**
 * 岗位智能推荐服务
 * <p>
 * 采用「三路召回 + 加权融合」的推荐架构：
 * <ol>
 *   <li><b>CB（Content-Based，基于内容）</b>：把用户画像与岗位特征都向量化，
 *       计算技能标签余弦、岗位类别匹配度与描述文本 TF-IDF 余弦。</li>
 *   <li><b>Item-CF（基于物品的协同过滤）</b>：从投递/收藏/意向三类行为中挖掘
 *       "岗位-岗位"共现关系，推荐与用户历史行为相似的岗位。</li>
 *   <li><b>热度兜底</b>：按浏览量、投递量、收藏量计算热度，解决冷启动与长尾问题。</li>
 * </ol>
 * 最终得分 = 0.90 × CB + 0.10 × CF；热度只在冷启动和同分排序时使用。
 * CB 由技能标签、描述文本、岗位类别、期望城市和期望薪资组成；用户画像同时读取
 * 用户技能标签表、在线简历和投递/收藏/意向行为。
 */
public interface RecommendService {

    /**
     * 为指定用户生成个性化岗位推荐
     *
     * @param userId 用户ID，为空或不存在时走冷启动策略
     * @param size   返回条数
     */
    List<Thing> recommendForUser(String userId, int size);

    /**
     * 岗位详情页的"相似职位"推荐
     *
     * @param thingId 当前岗位ID
     * @param size    返回条数
     */
    List<Thing> similarItems(String thingId, int size);

    /** 热门岗位榜（纯热度排序，无个性化） */
    List<Thing> hotList(int size);
}
