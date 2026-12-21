package com.gk.study.entity.vo;

import java.util.ArrayList;
import java.util.List;

/**
 * 推荐算法离线评估报告。
 *
 * <p>评测采用<b>留一法（leave-one-out）</b>：把每个用户交互过的岗位里随机留出 1 个作为
 * "测试集"（标准答案），其余作为"训练集"构建画像；再用各策略对<b>全部岗位</b>打分排序，
 * 看被留出的那个岗位排在第几位。排名越靠前说明推荐越准。</p>
 *
 * <p>指标都按 K 截断（M@K 表示只看前 K 个推荐位）：</p>
 * <ul>
 *   <li><b>HitRate@K</b> 命中率：有多少比例的用户，其留出岗位落进了前 K 位</li>
 *   <li><b>Precision@K</b> 准确率：前 K 位里命中多少 ÷ K（每个用户只有 1 个标准答案）</li>
 *   <li><b>Recall@K</b> 召回率：每个用户只有 1 个标准答案，所以数值上等于命中率</li>
 *   <li><b>F1@K</b> 准确率与召回率的调和平均</li>
 *   <li><b>NDCG@K</b> 归一化折损累计增益：命中位置越靠前得分越高，且考虑排序质量</li>
 *   <li><b>MRR@K</b> 平均倒数排名：命中排名的倒数的平均，同样体现"排得够不够前"</li>
 *   <li><b>Coverage</b> 覆盖率：所有用户的推荐结果一共覆盖了多少比例的岗位（体现多样性）</li>
 * </ul>
 *
 * <p><b>为什么必须带 Random 基线：</b>本项目在架岗位只有 18 个，K=5 时随机乱推也有
 * 5/18≈27.8% 的命中率。不给基线，任何算法都能"看起来不错"。所以报告里同时给出
 * {@link #randomHitRate}（理论随机基线）与每行的 {@link Metric#liftVsRandom}（相对随机提升倍数）。</p>
 */
public class EvalReportVO {

    /** 数据集类型：real（真实行为表）/ synthetic（合成行为日志） */
    public String dataset;
    /** 数据集说明，直接写进论文 */
    public String datasetDesc;
    /** 截断位 K */
    public int k;
    /** 参与评测的用户数（交互数 ≥2 的用户才可做留一法） */
    public int users;
    /** 数据集的交互总条数 */
    public int interactions;
    /** 在架岗位总数 */
    public int itemCount;
    /**
     * 随机基线命中率。注意<b>不是</b> K / 岗位总数，而是按每个用户的实际候选集算
     * K / |候选集| 后取平均 —— 因为候选集扣除了该用户已经交互过的岗位。
     */
    public double randomHitRate;
    /** 合成数据集的随机种子（可复现实验） */
    public long seed;
    /**
     * 本次评测使用的"偏好池"绝对容量；0 表示按岗位库比例自动计算。
     *
     * <p>合成数据的难点由"偏好池大小 / K"共同决定：池子越大、K 越小，命中越难。
     * 池子按岗位库比例放大时，岗位库扩容会直接压低 HitRate@K（理论上限 ≈ K/池大小），
     * 表现为"算法变差了"，其实是任务变难了。指定绝对池大小可让不同规模的数据集可比。</p>
     */
    public int poolSize;
    /** 评测耗时（毫秒） */
    public long costMs;
    /** 各策略的指标，按 HitRate 降序 */
    public List<Metric> metrics = new ArrayList<>();

    /** 单个策略的评测指标 */
    public static class Metric {
        /** 策略标识：RANDOM / HOT_ONLY / CB_ONLY / CF_ONLY / HYBRID */
        public String strategy;
        /** 中文名，便于前端与论文直接引用 */
        public String label;
        /** 该策略用到的融合权重，如 "CB .50 + CF .35 + HOT .15" */
        public String weights;
        public double hitRate;
        public double precision;
        public double recall;
        public double f1;
        public double ndcg;
        public double mrr;
        public double coverage;
        /** 相对随机基线的提升倍数 = hitRate / randomHitRate */
        public double liftVsRandom;
        /** 留出岗位的平均排名（从 1 开始）。候选集 18 个岗位时，随机排序的理论值约为 9.5 */
        public double avgRank;
        /** 留出岗位的平均排名分位（平均排名 / 候选集大小），0~1，越小越好 */
        public double avgRankRatio;

        public Metric() {
        }

        public Metric(String strategy, String label, String weights) {
            this.strategy = strategy;
            this.label = label;
            this.weights = weights;
        }
    }
}
