package com.gk.study.service;

import com.gk.study.entity.Thing;

import java.util.List;
import java.util.Map;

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

    /**
     * <b>离线评估专用</b>：给定训练集与目标用户画像，返回每个在架岗位的
     * <b>三路得分分量</b> {@code [CB, CF, HOT]}。
     *
     * <p>与 {@link #recommendForUser} 的区别（这两点决定了实验是否可信）：</p>
     * <ol>
     *   <li><b>不读库中的用户行为</b>，画像完全由传入的 {@code targetInteractions} 决定，
     *       这样才能把"留出的那一条"排除在训练之外；</li>
     *   <li><b>用训练集重建 item-item 共现矩阵</b>（{@code trainInteractions}）。
     *       线上路径的共现矩阵来自全量数据库行为，若评测时沿用，就等于
     *       "测试数据参与了模型构建" —— 这是典型的数据泄漏，会让指标虚高。</li>
     * </ol>
     *
     * <p><b>为什么返回分量而不是最终得分：</b>融合权重需要做网格搜索（调参），
     * 如果每次都要重新构建画像与共现矩阵，几十组权重的搜索会变得很慢。
     * 返回分量后，任意权重组合都只是一次廉价的线性加权，模型只需为每个用户构建一次。
     * 这也让"纯 CB / 纯 CF / 融合"的消融实验天然成为同一套数据的不同权重，
     * 对比结论才有说服力。</p>
     *
     * @param trainInteractions  全部训练交互：用户标识 → (岗位ID → 行为权重)，用于构建共现矩阵
     * @param targetInteractions 目标用户的训练画像：岗位ID → 行为权重（不含留出项）
     * @return 岗位ID → {@code double[3]{cb, cf, hot}}，覆盖全部在架岗位
     */
    Map<Long, double[]> scoreComponentsForEvaluation(Map<String, Map<Long, Double>> trainInteractions,
                                                     Map<Long, Double> targetInteractions);
}
