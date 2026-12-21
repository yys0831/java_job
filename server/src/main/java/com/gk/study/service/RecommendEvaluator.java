package com.gk.study.service;

import com.gk.study.entity.vo.EvalReportVO;

/**
 * 推荐算法离线评估服务。
 *
 * <p>这是"智能推荐"这个题目的<b>实验支撑</b>：没有量化指标，推荐算法就只是"我觉得挺好"。
 * 评测同时支持两种数据集：</p>
 * <ul>
 *   <li>{@code real} —— 直接读 {@code b_post} / {@code b_thing_collect} / {@code b_thing_wish}
 *       里的真实用户行为。当前演示库只有 5 个用户有行为，样本量太小，
 *       只能作为"真实场景可行性验证"，指标仅供参考。</li>
 *   <li>{@code synthetic} —— 基于<b>真实岗位特征空间</b>合成用户行为日志：
 *       每个合成用户先随机指定"偏好类别 + 2~3 个偏好技能标签"，再按
 *       "与偏好的匹配度"从岗位库里采样交互项，并掺入少量随机噪声。
 *       交互规模、随机种子都可指定，实验可复现，用于正式的策略对比。</li>
 * </ul>
 *
 * <p><b>为什么要合成数据：</b>5 个用户的留一法只能产生 0 / 0.2 / 0.4 … 五个离散取值，
 * 统计上没有意义。论文里应当如实说明这一点，并用合成日志完成对比实验 ——
 * 这在推荐系统研究中是标准做法（模拟用户偏好模型）。</p>
 */
public interface RecommendEvaluator {

    /**
     * 执行一次离线评估。
     *
     * @param dataset 数据集类型：real / synthetic
     * @param k       截断位 K
     * @param users   合成数据集时的用户数（dataset=real 时忽略）
     * @param minAct  合成数据集时每个用户的最少交互数
     * @param maxAct  合成数据集时每个用户的最多交互数
     * @param seed    随机种子，固定种子可复现
     */
    EvalReportVO evaluate(String dataset, int k, int users, int minAct, int maxAct, long seed);

    /**
     * 执行一次离线评估（可指定偏好池的绝对大小）。
     *
     * <p><b>为什么需要 {@code poolSize}：</b>合成数据的"偏好池"默认取岗位库的
     * {@code POOL_RATIO}（30%）。池子随岗位库同比例放大，而截断位 K 是固定的，
     * 于是 {@code HitRate@K} 的理论上限 ≈ {@code K / (POOL_RATIO × 岗位数)} 会随岗位库
     * 增长而机械下降 —— 岗位库从 60 涨到 210 时，上限就从 27.8% 掉到 7.9%，
     * 指标失去区分度，也无法与历史实验对比。</p>
     *
     * <p>指定 {@code poolSize > 0} 时改用<b>绝对池大小</b>，使任务难度与岗位库规模解耦，
     * 不同规模的实验才可比。{@code poolSize <= 0} 时维持按比例（默认行为）。</p>
     *
     * @param poolSize 偏好池的绝对容量；&lt;=0 表示按 {@code POOL_RATIO} 比例计算
     */
    EvalReportVO evaluate(String dataset, int k, int users, int minAct, int maxAct, long seed, int poolSize);

    /**
     * 融合权重网格搜索。
     *
     * <p>项目最初的权重 (CB .50 / CF .35 / HOT .15) 是凭经验拍的，从未被验证。
     * 有了离线评估之后才发现：热度项在小规模候选集上会把少数"高浏览量岗位"
     * 推给所有人，反而拉低个性化效果。于是用网格搜索在数据上把权重选出来 ——
     * 这是"用实验驱动参数选择"，比拍脑袋的权重更有说服力。</p>
     *
     * <p>遍历方式：CB 权重 0~1 步长 0.1，热度权重 0~0.3 步长 0.1，
     * CF 权重 = 1 − CB − HOT（要求非负）。结果按命中率降序返回。</p>
     *
     * <p><b>关于过拟合：</b>调参用的数据集与验证用的数据集应当独立。
     * 用法上建议用 seed=A 搜索权重，再用 seed=B（即另一批用户与留出项）验证，
     * 报告中应同时给出两者，避免"在同一份数据上调参又评估"。</p>
     */
    EvalReportVO tuneWeights(String dataset, int k, int users, int minAct, int maxAct, long seed);

    /** 融合权重网格搜索（可指定偏好池的绝对大小，语义同 {@link #evaluate} 的重载）。 */
    EvalReportVO tuneWeights(String dataset, int k, int users, int minAct, int maxAct, long seed, int poolSize);
}
