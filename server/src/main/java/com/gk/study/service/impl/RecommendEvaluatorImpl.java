package com.gk.study.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.gk.study.entity.Post;
import com.gk.study.entity.Thing;
import com.gk.study.entity.ThingCollect;
import com.gk.study.entity.ThingTag;
import com.gk.study.entity.ThingWish;
import com.gk.study.entity.vo.EvalReportVO;
import com.gk.study.mapper.PostMapper;
import com.gk.study.mapper.ThingCollectMapper;
import com.gk.study.mapper.ThingMapper;
import com.gk.study.mapper.ThingTagMapper;
import com.gk.study.mapper.ThingWishMapper;
import com.gk.study.service.RecommendEvaluator;
import com.gk.study.service.RecommendService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.util.AbstractMap;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Random;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * 推荐算法离线评估实现。
 *
 * <p>评测流程（留一法 leave-one-out）：</p>
 * <pre>
 *   1. 取数据集：real（读行为表）或 synthetic（按偏好模型合成）
 *   2. 过滤出交互数 >= 2 的用户（留出 1 条后至少还剩 1 条可训练）
 *   3. 对每个用户：
 *        a. 随机留出 1 个交互岗位作为标准答案
 *        b. 训练画像 = 该用户其余交互；训练集 = 全部用户的交互去掉该留出项
 *        c. 候选集 = 全部在架岗位 - 该用户已交互过的岗位   ← 关键，见下方注释
 *        d. 用训练集重建共现矩阵（模型只为该用户构建一次），得到每个候选岗位的 CB/CF/HOT 分量
 *        e. 对每种权重组合做一次线性融合并排序，看留出项排第几
 *   4. 聚合得到各策略指标
 * </pre>
 *
 * <p>把"打分"与"融合"分开（见 {@code scoreComponentsForEvaluation}）之后，
 * 权重网格搜索只需在每个用户上多做几十次线性加权，模型构建次数从
 * O(用户数 × 权重组合数) 降到 O(用户数)。</p>
 */
@Service
public class RecommendEvaluatorImpl implements RecommendEvaluator {

    private static final Logger logger = LoggerFactory.getLogger(RecommendEvaluatorImpl.class);

    /** 行为强度：与线上推荐保持完全一致，否则评测结果不能代表线上效果 */
    private static final double W_POST = 5.0;
    private static final double W_COLLECT = 3.0;
    private static final double W_WISH = 2.0;

    /** 行为强度的三个档位，合成数据时随机取，模拟"投递/收藏/心愿"不同意图 */
    private static final double[] ACT_LEVELS = {W_POST, W_COLLECT, W_WISH};

    /** 合成用户偏好的构造参数 */
    private static final double AFF_TAG = 0.6;
    private static final double AFF_CLASS = 0.4;
    /**
     * 偏好池占岗位库的比例。合成用户 80% 的交互从这个池子里采样。
     *
     * <p>取值直接决定实验难度：太大则"偏好"过于宽泛，真实偏好信号被稀释，
     * 各策略都退化成接近随机；太小则任务过于简单，所有算法都能拿高分、
     * 区分不出优劣。0.3 是在 60 个岗位规模下能稳定区分各策略的量级。</p>
     */
    private static final double POOL_RATIO = 0.3;
    /**
     * 每个岗位类别下生成的"职业画像"数量。
     *
     * <p><b>这个参数决定了协同过滤有没有发挥空间。</b>最初的实现是让每个合成用户
     * 各自随机抽一组偏好标签，结果是 40 个用户在 6 个类别 × 数十种标签组合里
     * 几乎没有重合 —— 也就是说数据里<b>根本不存在"共同喜好"这一协同结构</b>，
     * Item-CF 自然学不到任何东西（实测命中率 0.025，比随机还差）。
     *
     * <p>现实中的求职者恰恰高度集中在若干典型画像上（"Java 后端""前端""数据分析"……）。
     * 所以改为先构造有限的画像集合，用户从中抽样，这样"被同一类人共同喜欢"
     * 才成为可学习的信号，CF 与 CB 的对比也才有意义。</p>
     */
    private static final int PERSONAS_PER_CLASS = 2;

    /**
     * 改造前线上使用的默认融合权重，作为"调参前"对照基准。
     *
     * <p>注意：这三个数是项目最初拍脑袋定的，从未被任何实验验证过。
     * 网格搜索结果（见 ②/① 两节）表明它们明显劣于纯 CB，属于<b>负向权重</b>——
     * 保留在这里正是为了在消融表里把"调参前 / 调参后"的差距摆出来。</p>
     */
    private static final double DEF_CB = 0.50;
    private static final double DEF_CF = 0.35;
    private static final double DEF_HOT = 0.15;

    /**
     * 网格搜索得到的融合权重，作为"调参后"的本文最终模型。
     *
     * <p>搜索空间 CB∈[0,1] 步长 0.1、HOT∈[0,0.3] 步长 0.1、CF=1−CB−HOT，
     * 在调参集（seed=42）上 HitRate@5 最优的一组即 (0.90, 0.10, 0.00)。</p>
     */
    private static final double TUNED_CB = 0.90;
    private static final double TUNED_CF = 0.10;
    private static final double TUNED_HOT = 0.00;

    /** 网格搜索结果的返回条数上限（避免 JSON 过大） */
    private static final int GRID_TOP_N = 15;

    /** 一种评测策略：权重向量，或随机基线 */
    private static class Strategy {
        final String key;
        final String label;
        final String weightsLabel;
        final double wCb;
        final double wCf;
        final double wHot;
        final boolean random;

        Strategy(String key, String label, String weightsLabel,
                 double wCb, double wCf, double wHot, boolean random) {
            this.key = key;
            this.label = label;
            this.weightsLabel = weightsLabel;
            this.wCb = wCb;
            this.wCf = wCf;
            this.wHot = wHot;
            this.random = random;
        }
    }

    @Autowired
    private RecommendService recommendService;
    @Autowired
    private ThingMapper thingMapper;
    @Autowired
    private ThingTagMapper thingTagMapper;
    @Autowired
    private PostMapper postMapper;
    @Autowired
    private ThingCollectMapper thingCollectMapper;
    @Autowired
    private ThingWishMapper thingWishMapper;

    // ==================================================================
    //  对外入口
    // ==================================================================

    @Override
    public EvalReportVO evaluate(String dataset, int k, int users, int minAct, int maxAct, long seed) {
        return evaluate(dataset, k, users, minAct, maxAct, seed, 0);
    }

    @Override
    public EvalReportVO evaluate(String dataset, int k, int users, int minAct, int maxAct,
                                 long seed, int poolSize) {
        List<Strategy> list = new ArrayList<>();
        list.add(new Strategy("RANDOM", "随机推荐（下限基线）", "无", 0, 0, 0, true));
        list.add(new Strategy("HOT_ONLY", "热门榜 MostPopular（基线）", "HOT 1.00", 0, 0, 1, false));
        list.add(new Strategy("CB_ONLY", "纯基于内容 CB", "CB 1.00", 1, 0, 0, false));
        list.add(new Strategy("CF_ONLY", "纯协同过滤 Item-CF", "CF 1.00", 0, 1, 0, false));
        list.add(new Strategy("HYBRID_DEF", "本文模型（调参前·默认权重）",
                fmtW(DEF_CB, DEF_CF, DEF_HOT), DEF_CB, DEF_CF, DEF_HOT, false));
        list.add(new Strategy("HYBRID_TUNED", "本文模型（调参后·网格搜索最优）",
                fmtW(TUNED_CB, TUNED_CF, TUNED_HOT), TUNED_CB, TUNED_CF, TUNED_HOT, false));
        return run(dataset, k, users, minAct, maxAct, seed, list, null, poolSize);
    }

    @Override
    public EvalReportVO tuneWeights(String dataset, int k, int users, int minAct, int maxAct, long seed) {
        return tuneWeights(dataset, k, users, minAct, maxAct, seed, 0);
    }

    @Override
    public EvalReportVO tuneWeights(String dataset, int k, int users, int minAct, int maxAct,
                                    long seed, int poolSize) {
        List<Strategy> grid = new ArrayList<>();
        for (int ci = 0; ci <= 10; ci++) {
            double wCb = ci / 10.0;
            for (int hi = 0; hi <= 3; hi++) {
                double wHot = hi / 10.0;
                double wCf = 1.0 - wCb - wHot;
                if (wCf < -1e-9) {
                    continue;
                }
                wCf = Math.max(0, wCf);
                String label = "CB " + f2(wCb) + " + CF " + f2(wCf) + " + HOT " + f2(wHot);
                grid.add(new Strategy("W:" + f2(wCb) + "," + f2(wCf) + "," + f2(wHot),
                        label, label, wCb, wCf, wHot, false));
            }
        }
        return run(dataset, k, users, minAct, maxAct, seed, grid,
                "融合权重网格搜索：共遍历 " + grid.size() + " 组权重（CB 步长 0.1，HOT 步长 0.1，CF=1−CB−HOT）",
                poolSize);
    }

    // ==================================================================
    //  评测主流程
    // ==================================================================

    private EvalReportVO run(String dataset, int k, int users, int minAct, int maxAct,
                             long seed, List<Strategy> strategies, String extraDesc, int poolSize) {
        long start = System.currentTimeMillis();
        if (k <= 0) {
            k = 5;
        }
        boolean synthetic = !"real".equalsIgnoreCase(dataset == null ? "" : dataset.trim());
        if (synthetic) {
            if (users <= 0 || users > 500) {
                users = 40;
            }
            if (minAct < 2) {
                minAct = 4;
            }
            if (maxAct < minAct) {
                maxAct = minAct + 5;
            }
        }

        EvalReportVO report = new EvalReportVO();
        report.dataset = synthetic ? "synthetic" : "real";
        report.k = k;
        report.seed = seed;

        // ---------------- 1. 数据集 ----------------
        Map<String, Map<Long, Double>> data = synthetic
                ? buildSyntheticDataset(users, minAct, maxAct, seed, poolSize)
                : loadRealInteractions();

        Map<String, Map<Long, Double>> valid = new LinkedHashMap<>();
        for (Map.Entry<String, Map<Long, Double>> e : data.entrySet()) {
            if (e.getValue() != null && e.getValue().size() >= 2) {
                valid.put(e.getKey(), e.getValue());
            }
        }
        report.users = valid.size();
        report.interactions = valid.values().stream().mapToInt(Map::size).sum();

        String baseDesc = synthetic
                ? String.format("合成行为日志：基于真实岗位特征空间生成 %d 个用户，每人 %d~%d 次交互，种子 %d，偏好池 %s（可复现）",
                valid.size(), minAct, maxAct, seed,
                poolSize > 0
                        ? ("固定 " + poolSize + " 个岗位（与岗位库规模解耦，跨规模实验可比）")
                        : String.format("按岗位库的 %.0f%% 采样（池子随岗位库同比放大）", POOL_RATIO * 100))
                : String.format("真实行为数据：来自 b_post / b_thing_collect / b_thing_wish，共 %d 个用户、%d 条交互（样本量小，指标仅作可行性参考）",
                valid.size(), report.interactions);
        report.datasetDesc = extraDesc == null ? baseDesc : extraDesc + "；" + baseDesc;
        report.poolSize = poolSize;

        int itemCount = thingMapper.selectCount(new QueryWrapper<Thing>().eq("status", "1")).intValue();
        report.itemCount = itemCount;
        report.randomHitRate = 0;

        if (valid.isEmpty() || itemCount == 0) {
            report.costMs = System.currentTimeMillis() - start;
            report.datasetDesc += "（无可评测用户，指标为空）";
            for (Strategy s : strategies) {
                report.metrics.add(new EvalReportVO.Metric(s.key, s.label, s.weightsLabel));
            }
            return report;
        }

        // ---------------- 2. 逐个用户做留一法 ----------------
        Map<String, int[]> hits = new LinkedHashMap<>();
        Map<String, double[]> ndcg = new LinkedHashMap<>();
        Map<String, double[]> mrr = new LinkedHashMap<>();
        Map<String, double[]> rankSum = new LinkedHashMap<>();
        Map<String, Set<Long>> recommended = new LinkedHashMap<>();
        for (Strategy s : strategies) {
            hits.put(s.key, new int[1]);
            ndcg.put(s.key, new double[1]);
            mrr.put(s.key, new double[1]);
            rankSum.put(s.key, new double[1]);
            recommended.put(s.key, new LinkedHashSet<>());
        }

        List<Long> allItemIds = thingMapper.selectList(new QueryWrapper<Thing>()
                        .select("id").eq("status", "1"))
                .stream().map(Thing::getId).filter(Objects::nonNull)
                .sorted().collect(Collectors.toList());

        Random rnd = new Random(seed);
        double randomHitAccum = 0;
        int evaluated = 0;

        for (Map.Entry<String, Map<Long, Double>> entry : valid.entrySet()) {
            String uid = entry.getKey();
            Map<Long, Double> interactions = entry.getValue();

            // a. 留出 1 个（排序后随机取，保证同一种子下可复现）
            List<Long> liked = new ArrayList<>(interactions.keySet());
            liked.sort(Comparator.naturalOrder());
            Long heldOut = liked.get(rnd.nextInt(liked.size()));

            // b. 训练画像 + 训练集
            Map<Long, Double> trainForUser = new LinkedHashMap<>(interactions);
            trainForUser.remove(heldOut);
            Map<String, Map<Long, Double>> trainAll = new HashMap<>(valid);
            trainAll.put(uid, trainForUser);

            /*
             * c. ★ 候选集必须扣除"该用户已经交互过的岗位"。
             *
             * 这是留一法评测里最容易踩、后果也最严重的坑：用户画像正是由这些训练项
             * 构建出来的，它们与画像天然高度相似（标签余弦≈1、类别匹配=1），
             * 会把 Top-K 前几名全部占满，把真正要考察的"留出项"系统性挤到后面。
             *
             * 实测教训：不扣除时 CB 的平均命中排名是 11.4，而随机排序的理论值是 9.5 ——
             * 指标比随机还差，看起来像"算法失效"，其实是评测口径错了。
             * 现实中任何推荐系统也都不会把用户已经投递/收藏过的岗位再推给他。
             */
            Set<Long> seen = trainForUser.keySet();
            List<Long> candidates = allItemIds.stream()
                    .filter(id -> !seen.contains(id))
                    .collect(Collectors.toList());
            if (candidates.isEmpty()) {
                continue;
            }
            double kOverN = Math.min(1.0, k / (double) candidates.size());
            randomHitAccum += kOverN;
            evaluated++;

            // d. 模型（含共现矩阵）只为该用户构建一次，拿到分量后所有权重组合复用
            Map<Long, double[]> comp;
            try {
                comp = recommendService.scoreComponentsForEvaluation(trainAll, trainForUser);
            } catch (Exception ex) {
                logger.warn("用户 {} 的分量计算失败：{}", uid, ex.getMessage());
                continue;
            }
            if (comp == null || comp.isEmpty()) {
                continue;
            }

            // e. 逐策略融合排序
            for (Strategy s : strategies) {
                List<Long> ranking;
                if (s.random) {
                    ranking = new ArrayList<>(candidates);
                    Collections.shuffle(ranking, new Random(seed * 31 + uid.hashCode()));
                } else {
                    ranking = rank(comp, candidates, s.wCb, s.wCf, s.wHot);
                }
                if (ranking.isEmpty()) {
                    continue;
                }

                int pos = ranking.indexOf(heldOut);
                if (pos < 0) {
                    continue;
                }
                rankSum.get(s.key)[0] += (pos + 1);

                if (pos < k) {
                    hits.get(s.key)[0]++;
                    // NDCG：只有 1 个相关项，IDCG=1/log2(2)=1，故增益即 1/log2(pos+2)
                    ndcg.get(s.key)[0] += 1.0 / (Math.log(pos + 2) / Math.log(2));
                    mrr.get(s.key)[0] += 1.0 / (pos + 1);
                }
                for (int i = 0; i < Math.min(k, ranking.size()); i++) {
                    recommended.get(s.key).add(ranking.get(i));
                }
            }
        }

        if (evaluated == 0) {
            evaluated = 1;
        }

        // ---------------- 3. 聚合指标 ----------------
        int u = evaluated;
        report.randomHitRate = randomHitAccum / u;
        for (Strategy s : strategies) {
            int h = hits.get(s.key)[0];
            EvalReportVO.Metric m = new EvalReportVO.Metric(s.key, s.label, s.weightsLabel);
            m.hitRate = h / (double) u;
            m.precision = h / (double) (u * k);
            // 每个用户只有 1 个标准答案，故 Recall@K 在数值上等于 HitRate@K
            m.recall = m.hitRate;
            m.f1 = (m.precision + m.recall) == 0 ? 0
                    : 2 * m.precision * m.recall / (m.precision + m.recall);
            m.ndcg = ndcg.get(s.key)[0] / u;
            m.mrr = mrr.get(s.key)[0] / u;
            m.coverage = recommended.get(s.key).size() / (double) itemCount;
            m.liftVsRandom = report.randomHitRate <= 0 ? 0 : m.hitRate / report.randomHitRate;
            m.avgRank = rankSum.get(s.key)[0] / u;
            m.avgRankRatio = itemCount <= 0 ? 0 : m.avgRank / itemCount;
            report.metrics.add(m);
        }

        // 按命中率降序（并列时看平均排名，越小越好）
        report.metrics.sort(Comparator
                .comparingDouble((EvalReportVO.Metric m) -> m.hitRate).reversed()
                .thenComparingDouble(m -> m.avgRank));
        if (report.metrics.size() > GRID_TOP_N) {
            report.metrics = new ArrayList<>(report.metrics.subList(0, GRID_TOP_N));
        }

        report.costMs = System.currentTimeMillis() - start;
        logger.info("推荐离线评估完成：数据集={} 用户={} K={} 策略数={} 耗时={}ms 最优={}",
                report.dataset, report.users, k, strategies.size(), report.costMs,
                report.metrics.isEmpty() ? "-" : report.metrics.get(0).label);
        return report;
    }

    /** 按给定权重对候选集融合排序 */
    private List<Long> rank(Map<Long, double[]> comp, List<Long> candidates,
                            double wCb, double wCf, double wHot) {
        List<Map.Entry<Long, Double>> list = new ArrayList<>(candidates.size());
        for (Long id : candidates) {
            double[] c = comp.get(id);
            if (c == null) {
                continue;
            }
            list.add(new AbstractMap.SimpleEntry<>(id, wCb * c[0] + wCf * c[1] + wHot * c[2]));
        }
        if (list.isEmpty()) {
            return Collections.emptyList();
        }
        // 分数相同时按 ID 升序，保证排序稳定、实验可复现
        list.sort(Comparator.comparingDouble((Map.Entry<Long, Double> e) -> e.getValue())
                .reversed().thenComparing(Map.Entry::getKey));
        return list.stream().map(Map.Entry::getKey).collect(Collectors.toList());
    }

    private static String f2(double v) {
        return String.format(java.util.Locale.ROOT, "%.2f", v);
    }

    private static String fmtW(double cb, double cf, double hot) {
        return "CB " + f2(cb) + " + CF " + f2(cf) + " + HOT " + f2(hot);
    }

    // ==================================================================
    //  数据集：真实行为
    // ==================================================================

    /** 从投递 / 收藏 / 心愿三张表读取真实交互，同一岗位取最强行为 */
    private Map<String, Map<Long, Double>> loadRealInteractions() {
        Map<String, Map<Long, Double>> data = new LinkedHashMap<>();
        for (ThingCollect c : thingCollectMapper.selectList(new QueryWrapper<>())) {
            merge(data, c.getUserId(), c.getThingId(), W_COLLECT);
        }
        for (ThingWish w : thingWishMapper.selectList(new QueryWrapper<>())) {
            merge(data, w.getUserId(), w.getThingId(), W_WISH);
        }
        for (Post p : postMapper.selectList(new QueryWrapper<>())) {
            merge(data, p.getUserId(), p.getThingId(), W_POST);
        }
        return data;
    }

    private void merge(Map<String, Map<Long, Double>> data, String userId, String thingId, double weight) {
        if (StringUtils.isEmpty(userId)) {
            return;
        }
        Long itemId = parseLong(thingId);
        if (itemId == null) {
            return;
        }
        data.computeIfAbsent(userId, k -> new LinkedHashMap<>()).merge(itemId, weight, Math::max);
    }

    private static Long parseLong(String s) {
        if (s == null) {
            return null;
        }
        try {
            return Long.parseLong(s.trim());
        } catch (NumberFormatException e) {
            return null;
        }
    }

    // ==================================================================
    //  数据集：合成行为日志
    // ==================================================================

    /**
     * 合成用户行为日志。
     *
     * <p>合成模型（模拟"求职者有明确技术偏好"这一现实假设）：</p>
     * <ol>
     *   <li>每个合成用户随机指定 1 个<b>偏好岗位类别</b> + 2~3 个<b>偏好技能标签</b>；</li>
     *   <li>对每个岗位算"偏好契合度" = 0.6 × 标签命中率 + 0.4 × 类别是否相同；</li>
     *   <li>按契合度降序取前 {@link #POOL_RATIO} 作为"偏好池"，用户 80% 的交互从池中采样，
     *       其余从池外随机采（噪声）—— 有噪声才不至于让任务变成"按契合度排序"这种平凡问题；</li>
     *   <li>行为强度随机取投递(5.0)/收藏(3.0)/心愿(2.0)，与线上口径一致。</li>
     * </ol>
     *
     * <p>岗位特征空间用的是<b>数据库里真实的岗位、标签、类别</b>，只有"谁对什么感兴趣"是合成的，
     * 这样 CB 与 CF 才有真实的特征可算。</p>
     */
    private Map<String, Map<Long, Double>> buildSyntheticDataset(int userCount, int minAct, int maxAct,
                                                                 long seed, int poolSizeAbs) {
        List<Thing> items = thingMapper.selectList(new QueryWrapper<Thing>().eq("status", "1"));
        if (items.isEmpty()) {
            return Collections.emptyMap();
        }
        Map<Long, List<Long>> itemTags = thingTagMapper.selectList(new QueryWrapper<>())
                .stream().collect(Collectors.groupingBy(ThingTag::getThingId,
                        Collectors.mapping(ThingTag::getTagId, Collectors.toList())));

        Map<Long, List<Long>> classTags = new LinkedHashMap<>();
        Set<Long> allTags = new LinkedHashSet<>();
        for (Thing t : items) {
            List<Long> tags = itemTags.getOrDefault(t.getId(), Collections.emptyList());
            allTags.addAll(tags);
            if (t.getClassificationId() == null) {
                continue;
            }
            List<Long> cs = classTags.computeIfAbsent(t.getClassificationId(), k -> new ArrayList<>());
            for (Long tag : tags) {
                if (!cs.contains(tag)) {
                    cs.add(tag);
                }
            }
        }
        if (classTags.isEmpty()) {
            return Collections.emptyMap();
        }

        Random rnd = new Random(seed);

        // ---------- 1. 先构造有限的"职业画像" ----------
        // 每个画像 = 1 个偏好类别 + 2~3 个偏好标签
        List<Persona> personas = new ArrayList<>();
        List<Long> classIds = new ArrayList<>(classTags.keySet());
        classIds.sort(Comparator.naturalOrder());
        for (Long cls : classIds) {
            List<Long> tags = new ArrayList<>(classTags.getOrDefault(cls, Collections.emptyList()));
            for (int p = 0; p < PERSONAS_PER_CLASS; p++) {
                if (tags.isEmpty()) {
                    personas.add(new Persona(cls, Collections.emptySet()));
                    continue;
                }
                List<Long> shuffled = new ArrayList<>(tags);
                Collections.shuffle(shuffled, rnd);
                int want = Math.min(shuffled.size(), 2 + rnd.nextInt(2));   // 2~3 个
                personas.add(new Persona(cls, new LinkedHashSet<>(shuffled.subList(0, want))));
            }
        }
        if (personas.isEmpty()) {
            return Collections.emptyMap();
        }

        // ---------- 2. 每个画像预先算好偏好池（贴合度降序）----------
        for (Persona p : personas) {
            Map<Long, Double> affMap = new HashMap<>();
            for (Thing t : items) {
                double tagHit = 0;
                if (!p.tags.isEmpty()) {
                    List<Long> tags = itemTags.getOrDefault(t.getId(), Collections.emptyList());
                    long hit = tags.stream().filter(p.tags::contains).count();
                    tagHit = hit / (double) p.tags.size();
                }
                double clsHit = (p.classId != null && p.classId.equals(t.getClassificationId())) ? 1 : 0;
                affMap.put(t.getId(), AFF_TAG * tagHit + AFF_CLASS * clsHit);
            }
            List<Long> ranked = new ArrayList<>(affMap.keySet());
            // 契合度降序；并列按 ID 升序，保证同一 seed 下完全可复现
            ranked.sort(Comparator.comparingDouble((Long id) -> affMap.get(id))
                    .reversed().thenComparing(Comparator.naturalOrder()));
            // 偏好池容量：poolSizeAbs > 0 时用绝对大小（与岗位库规模解耦），否则按比例。
            // 按比例时池子会随岗位库同比放大，而 K 固定 ⇒ HitRate@K 上限 ≈ K/池大小
            // 会随库增长机械下降，跨规模的实验不可比（见 RecommendEvaluator#evaluate 重载的注释）。
            int poolSize = poolSizeAbs > 0
                    ? Math.min(poolSizeAbs, items.size())
                    : Math.min(Math.max(2, (int) Math.ceil(items.size() * POOL_RATIO)), items.size());
            p.pool = new ArrayList<>(ranked.subList(0, poolSize));
            p.outside = new ArrayList<>(ranked.subList(poolSize, ranked.size()));
        }

        // ---------- 3. 用户从画像集合中抽样 ----------
        Map<String, Map<Long, Double>> data = new LinkedHashMap<>();
        for (int ui = 0; ui < userCount; ui++) {
            Persona p = personas.get(rnd.nextInt(personas.size()));

            List<Long> pool = new ArrayList<>(p.pool);
            List<Long> outside = new ArrayList<>(p.outside);

            int n = minAct + rnd.nextInt(Math.max(1, maxAct - minAct + 1));
            n = Math.max(2, Math.min(n, items.size()));

            // 80% 从偏好池取、其余从池外取（噪声）。用洗牌+切片代替随机重试，
            // 既保证取到 n 个互不相同的岗位，也避免"池子不够大时死循环"。
            Collections.shuffle(pool, rnd);
            Collections.shuffle(outside, rnd);
            int fromPool = Math.min(pool.size(), Math.max(1, (int) Math.round(n * 0.8)));
            List<Long> picked = new ArrayList<>(pool.subList(0, fromPool));
            for (Long id : outside) {
                if (picked.size() >= n) {
                    break;
                }
                picked.add(id);
            }
            for (Long id : pool) {
                if (picked.size() >= n) {
                    break;
                }
                if (!picked.contains(id)) {
                    picked.add(id);
                }
            }

            Map<Long, Double> inter = new LinkedHashMap<>();
            for (Long id : picked) {
                inter.put(id, ACT_LEVELS[rnd.nextInt(ACT_LEVELS.length)]);
            }
            data.put("syn_u" + ui, inter);
        }
        return data;
    }

    /** 职业画像：一个偏好类别 + 一组偏好技能标签 + 预算好的偏好池 */
    private static class Persona {
        final Long classId;
        final Set<Long> tags;
        List<Long> pool = new ArrayList<>();
        List<Long> outside = new ArrayList<>();

        Persona(Long classId, Set<Long> tags) {
            this.classId = classId;
            this.tags = tags;
        }
    }
}
