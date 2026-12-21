package com.gk.study.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.gk.study.entity.Classification;
import com.gk.study.entity.Company;
import com.gk.study.entity.Post;
import com.gk.study.entity.Resume;
import com.gk.study.entity.Tag;
import com.gk.study.entity.Thing;
import com.gk.study.entity.ThingCollect;
import com.gk.study.entity.ThingTag;
import com.gk.study.entity.ThingWish;
import com.gk.study.entity.UserTag;
import com.gk.study.mapper.ClassificationMapper;
import com.gk.study.mapper.CompanyMapper;
import com.gk.study.mapper.PostMapper;
import com.gk.study.mapper.ResumeMapper;
import com.gk.study.mapper.TagMapper;
import com.gk.study.mapper.ThingCollectMapper;
import com.gk.study.mapper.ThingMapper;
import com.gk.study.mapper.ThingTagMapper;
import com.gk.study.mapper.ThingWishMapper;
import com.gk.study.mapper.UserTagMapper;
import com.gk.study.service.RecommendService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/**
 * 岗位智能推荐服务实现。
 *
 * <p>整体流程：</p>
 * <pre>
 *   离线/懒加载：建立岗位特征库（标签向量、类别、TF-IDF 文本向量、热度、item-item 共现）
 *        │
 *   在线推荐：构建用户画像（显式技能标签 + 投递/收藏/意向行为）
 *        │
 *        ├─ CB  基于内容召回 —— 标签余弦 + 类别匹配 + 文本 TF-IDF 余弦 + 期望城市 + 期望薪资
 *        ├─ CF  协同过滤召回 —— 基于 item-item 共现相似度加权
 *        └─ HOT 热度召回     —— 冷启动与长尾兜底
 *        │
 *   加权融合排序 → 生成推荐理由 → 返回
 * </pre>
 *
 * <p>全部为纯 Java 实现，不引入第三方算法依赖，便于论文复现与实验对比。</p>
 */
@Service
public class RecommendServiceImpl implements RecommendService {

    private final static Logger logger = LoggerFactory.getLogger(RecommendServiceImpl.class);

    // ---------------- 召回权重 ----------------
    /**
     * 三路召回融合权重。
     *
     * <p>取值来自离线评测模块的<b>网格搜索</b>（{@code /recommend/evaluate?mode=grid}）：
     * 搜索空间 CB∈[0,1]、HOT∈[0,0.3]、CF=1−CB−HOT，以 HitRate@5 为目标，
     * 在 40 个合成用户、60 个岗位上调参集（seed=42）最优解为
     * <b>CB 0.90 + CF 0.10 + HOT 0.00</b>（HitRate 0.300，为随机基线的 3.26 倍）。</p>
     *
     * <p>三个对比点（详见论文第 5 章 / 本文档第 13 章）：
     * <ul>
     *   <li>最初"拍脑袋"的 0.50/0.35/0.15 从未被验证过，实测 HitRate 仅 0.125，
     *       甚至低于纯 CB（0.250）——属负向权重，故废弃；</li>
     *   <li>纯 CB（1,0,0）已经很强（0.250），说明本项目的内容特征（技能标签 +
     *       描述文本 + 岗位类别）刻画是有效的；</li>
     *   <li>CF 在小样本下信号弱（0.125），只宜作为少量补充（0.10），权重再大反而
     *       引入噪声；HOT 在"个性化命中"这一指标上始终劣于随机（0.050 &lt; 0.092），
     *       故融合权重设为 0。</li>
     * </ul></p>
     *
     * <p><b>HOT 通道并未删除</b>：它仍承担两个职责——①冷启动（见 {@link #score} 的
     * {@code profile.coldStart} 分支）用"热度 + 新鲜度"兜底；②当 CB/CF 得分相同时
     * 作为排序的次级关键字，避免出现任意顺序。所以 {@code W_HOT = 0} 只是说
     * "在已知用户画像的个性化排序里不给热度单独加权"，并非放弃热度召回。</p>
     */
    private static final double W_CB = 0.90;
    private static final double W_CF = 0.10;
    private static final double W_HOT = 0.00;
    /**
     * CB 内部权重：技能标签 / 描述文本 / 岗位类别 / 期望城市 / 期望薪资，合计 1.00。
     *
     * <p>取法与三路融合权重一致，都是"把能拿到的求职意向逐项拆开、再按重要程度分配"，
     * 参考了混合推荐加权融合的常见做法。技能标签最能反映"会不会"，权重最高；
     * 描述文本与类别次之；城市与薪资属于硬性约束，权重不高但一票不合就会让人
     * 直接放弃这个岗位（例如杭州的求职者不会去看乌鲁木齐的岗位），所以单列两项。</p>
     *
     * <p>简历里没填期望城市 / 薪资的用户，这两项不参与计算，权重按比例回补给
     * 前三个维度（见 {@link #components} 的归一化），避免"没填就永远拿不到高分"。</p>
     */
    private static final double W_CB_TAG = 0.35;
    private static final double W_CB_TEXT = 0.15;
    private static final double W_CB_CLASS = 0.10;
    private static final double W_CB_CITY = 0.30;
    private static final double W_CB_SALARY = 0.10;

    // ---------------- 行为权重（隐式反馈强度） ----------------
    private static final double ACT_POST = 5.0;    // 投递简历：强意图
    private static final double ACT_COLLECT = 3.0; // 收藏岗位：中意图
    private static final double ACT_WISH = 2.0;    // 加入心愿单：弱意图
    /** 行为反哺标签画像时的折扣系数 */
    private static final double TAG_FROM_ACTION = 0.6;

    /** 岗位特征库缓存有效期（毫秒）。避免每次推荐都全表扫描。 */
    private static final long CACHE_TTL = 60_000L;
    /** 冷启动时"新鲜度"的衰减周期（天） */
    private static final double FRESH_DAYS = 180.0;

    /** 匹配度展示区间，避免出现"匹配度 12%"这类不利于阅读的结果 */
    private static final int PERCENT_MIN = 62;
    private static final int PERCENT_MAX = 98;
    /** 推荐理由的最低贡献门槛：低于它的维度不足以单独作为一条解释 */
    private static final double REASON_MIN = 0.05;

    // ---------------- 分词相关 ----------------
    /** 英文/数字技术词，如 java、spring boot、mysql、vue3、c++ */
    private static final Pattern EN_WORD = Pattern.compile("[a-z0-9][a-z0-9+#.\\-]*");
    /** 薪资区间的写法，如 8-12K、15k-20k、8~12K */
    private static final Pattern SALARY_RANGE =
            Pattern.compile("(\\d+(?:\\.\\d+)?)\\s*[k千]?\\s*[-~—至]\\s*(\\d+(?:\\.\\d+)?)");
    /** 连续中文串 */
    private static final Pattern ZH_RUN = Pattern.compile("[\\u4e00-\\u9fa5]+");
    /** 停用词：招聘文本里的高频虚词，对区分度没有贡献 */
    private static final Set<String> STOP_WORDS = new HashSet<>(Arrays.asList(
            "岗位", "职位", "职责", "要求", "任职", "熟悉", "了解", "熟练", "使用", "经验", "优先",
            "能力", "相关", "负责", "参与", "以上", "具备", "良好", "掌握", "完成", "学历", "以及",
            "具有", "能够", "我们", "进行", "一个", "可以", "根据", "通过", "其他", "工作", "进行"
    ));
    /** 中文整串入向量时的最大长度，超过则只切 2-gram */
    private static final int ZH_WHOLE_MAX = 4;

    @Autowired
    private ThingMapper thingMapper;
    @Autowired
    private ThingTagMapper thingTagMapper;
    @Autowired
    private TagMapper tagMapper;
    @Autowired
    private ClassificationMapper classificationMapper;
    @Autowired
    private CompanyMapper companyMapper;
    @Autowired
    private UserTagMapper userTagMapper;
    @Autowired
    private ThingCollectMapper thingCollectMapper;
    @Autowired
    private ThingWishMapper thingWishMapper;
    @Autowired
    private PostMapper postMapper;
    @Autowired
    private ResumeMapper resumeMapper;

    /** 岗位特征库缓存 */
    private volatile ModelCache modelCache;

    // ==================================================================
    //  对外接口
    // ==================================================================

    @Override
    public List<Thing> recommendForUser(String userId, int size) {
        ModelCache model = getModel();
        if (model.items.isEmpty()) {
            return Collections.emptyList();
        }
        if (size <= 0) {
            size = 12;
        }

        // 1. 构建用户画像
        UserProfile profile = buildProfile(userId, model);

        // 2. 已投递的岗位不再重复推荐
        Set<Long> posted = profile.postedItems;

        // 3. 逐岗位打分
        List<Scored> scored = new ArrayList<>();
        for (Thing item : model.items) {
            if (posted.contains(item.getId())) {
                continue;
            }
            scored.add(score(item, profile, model));
        }
        if (scored.isEmpty()) {
            return Collections.emptyList();
        }

        // 4. 排序取 TopN
        scored.sort(RANKING);
        List<Scored> top = scored.subList(0, Math.min(size, scored.size()));

        // 5. 匹配度按本批结果做 min-max 映射，输出更直观的百分比
        double max = top.get(0).score;
        double min = top.get(top.size() - 1).score;
        for (Scored s : top) {
            s.percent = toPercent(s.score, min, max);
        }

        // 6. 组装返回
        List<Thing> result = new ArrayList<>(top.size());
        for (Scored s : top) {
            // ModelCache 会被多个请求共享，不能直接修改缓存里的实体，
            // 否则不同用户的匹配度/推荐理由会互相覆盖。
            Thing t = copyThing(s.thing);
            t.setMatchScore(round4(s.score));
            t.setMatchPercent(s.percent);
            t.setReason(s.reason);
            result.add(t);
        }
        decorate(result, model);
        // 推荐结果"看着不对"时，这条日志给出三个关键量：候选规模、命中条数、
        // 以及是否走了冷启动（没有行为数据时用的是热度 + 新鲜度策略）。
        // 排查"推荐为什么是空的"时，先看候选数是不是 0（全部岗位都被投递/交互过）。
        logger.info("个性化推荐 userId={} 候选岗位={} 返回={} 条 冷启动={}",
                userId, scored.size(), result.size(), profile.coldStart);
        return result;
    }

    @Override
    public List<Thing> similarItems(String thingId, int size) {
        ModelCache model = getModel();
        if (size <= 0) {
            size = 6;
        }
        Long id = parseLong(thingId);
        if (id == null || !model.itemIndex.containsKey(id)) {
            // 岗位不在特征库里（例如刚发布、或 id 非法）时退化为热门榜 ——
            // 这是设计好的降级路径，但必须记一笔，否则会误以为"相似度算错了"
            logger.debug("相似岗位降级为热门榜 thingId={}（特征库中不存在该岗位）", thingId);
            return hotList(size);
        }

        List<Scored> scored = new ArrayList<>();
        for (Thing item : model.items) {
            if (item.getId().equals(id)) {
                continue;
            }
            // 优先用协同过滤的共现相似度；共现为 0 时退化为内容相似度
            double cf = model.simOf(id, item.getId());
            double cb = contentSim(id, item.getId(), model);
            double score = cf > 0 ? 0.7 * cf + 0.3 * cb : cb;
            scored.add(new Scored(item, score, null));
        }
        scored.sort(Comparator.comparingDouble((Scored s) -> s.score).reversed());
        List<Scored> top = scored.subList(0, Math.min(size, scored.size()));
        if (top.isEmpty()) {
            return Collections.emptyList();
        }
        for (Scored s : top) {
            s.reason = s.score >= 0.5 ? "与当前岗位高度相似" : "同类岗位推荐";
        }
        List<Thing> result = top.stream().map(s -> {
            Thing copy = copyThing(s.thing);
            copy.setMatchScore(round4(s.score));
            copy.setMatchPercent(toPercent(s.score, top.get(top.size() - 1).score, top.get(0).score));
            copy.setReason(s.reason);
            return copy;
        }).collect(Collectors.toList());
        decorate(result, model);
        logger.debug("相似岗位计算完成 thingId={} 返回 {} 条", thingId, result.size());
        return result;
    }

    @Override
    public List<Thing> hotList(int size) {
        ModelCache model = getModel();
        if (size <= 0) {
            size = 10;
        }
        List<Thing> list = model.items.stream().map(this::copyThing).collect(Collectors.toList());
        list.sort(Comparator.comparingDouble((Thing t) -> model.hotOf(t.getId())).reversed());
        if (list.size() > size) {
            list = new ArrayList<>(list.subList(0, size));
        }
        decorate(list, model);
        return list;
    }

    // ==================================================================
    //  离线评估入口（供 RecommendEvaluator 使用）
    // ==================================================================

    @Override
    public Map<Long, double[]> scoreComponentsForEvaluation(Map<String, Map<Long, Double>> trainInteractions,
                                                           Map<Long, Double> targetInteractions) {
        ModelCache base = getModel();
        if (base.items.isEmpty()) {
            return Collections.emptyMap();
        }

        // 1. 用训练集重建共现矩阵（关键：防数据泄漏）
        ModelCache model = copyWithCooccurrence(base, buildItemUsers(trainInteractions));

        // 2. 用目标用户的训练画像（不含留出项）构建用户向量
        UserProfile profile = buildProfileFromInteractions(targetInteractions, model);

        // 3. 计算每个岗位的三路分量。
        //    注意不过滤已交互岗位，由调用方按候选集过滤（留出项必须留在候选集里才可能被命中）
        Map<Long, double[]> out = new LinkedHashMap<>();
        for (Thing item : model.items) {
            Components c = components(item, profile, model);
            out.put(item.getId(), new double[]{c.cb, c.cf, c.hot});
        }
        return out;
    }

    /** 把"用户 → (岗位 → 权重)"的训练集，转置成"岗位 → 用户集合"，用于算共现 */
    private Map<Long, Set<String>> buildItemUsers(Map<String, Map<Long, Double>> trainInteractions) {
        Map<Long, Set<String>> itemUsers = new HashMap<>();
        if (trainInteractions == null) {
            return itemUsers;
        }
        for (Map.Entry<String, Map<Long, Double>> e : trainInteractions.entrySet()) {
            if (e.getValue() == null) {
                continue;
            }
            for (Long itemId : e.getValue().keySet()) {
                if (itemId == null) {
                    continue;
                }
                itemUsers.computeIfAbsent(itemId, k -> new LinkedHashSet<>()).add(e.getKey());
            }
        }
        return itemUsers;
    }

    // ==================================================================
    //  用户画像
    // ==================================================================

    /** 用户画像：显式技能标签 + 隐式行为，全部归一化后的稀疏向量 */
    private static class UserProfile {
        /** 技能标签权重（L2 归一化） */
        Map<Long, Double> tagVec = new HashMap<>();
        /** 岗位类别权重（原始值，使用前除以最大值） */
        Map<Long, Double> classWeights = new HashMap<>();
        /** 描述文本 TF-IDF 向量（L2 归一化） */
        Map<String, Double> textVec = new HashMap<>();
        /** 交互过的岗位 -> 行为权重 */
        Map<Long, Double> interactions = new LinkedHashMap<>();
        /** 已投递岗位 */
        Set<Long> postedItems = new HashSet<>();
        /** 技能命中的标签名（用于生成推荐理由） */
        List<String> hitTagNames = new ArrayList<>();
        /** 期望城市（简历里填写的求职意向，未填为 null） */
        String expectCity;
        /** 期望薪资下限 / 上限，单位 K/月；未填或无法解析时均为 -1 */
        double salaryMin = -1;
        double salaryMax = -1;
        /** 是否冷启动（无标签、无行为、也没填求职意向） */
        boolean coldStart = true;
    }

    private UserProfile buildProfile(String userId, ModelCache model) {
        UserProfile p = new UserProfile();
        if (StringUtils.isEmpty(userId)) {
            return p;
        }

        // ---------- 1. 显式技能标签 ----------
        List<UserTag> userTags = userTagMapper.selectList(
                new QueryWrapper<UserTag>().eq("user_id", userId));
        for (UserTag ut : userTags) {
            if (ut.getTagId() == null) {
                continue;
            }
            double w = 1.0 + 0.5 * num(ut.getWeight(), 1);
            p.tagVec.merge(ut.getTagId(), w, Double::sum);
            String name = model.tagNames.get(ut.getTagId());
            if (name != null) {
                p.hitTagNames.add(name);
            }
        }

        // ---------- 2. 隐式行为：投递 / 收藏 / 意向 ----------
        collectInteractions(userId, p, model);

        // ---------- 3. 简历里的求职意向：职位 / 技能 / 城市 / 薪资 ----------
        // 在线简历是用户画像的重要来源。即使用户还没有收藏或投递，
        // 只要填写了技能和期望职位，也可以得到有针对性的推荐。
        loadResumeProfile(p, userId, model);

        // ---------- 4~6. 由行为反哺标签与类别画像 + 归一化 + 冷启动判定 ----------
        return finishProfile(p, model);
    }

    /**
     * 读取简历里的期望职位、技能、个人优势、城市和薪资，补充用户画像。
     *
     * <p>b_resume 与 b_user 按约定是一对一，但历史数据里可能存在多条记录，
     * 所以按 id 倒序取最新一条，而不是用 selectOne（后者遇到多条会直接抛异常，
     * 导致整个推荐接口 500）。字段为空时保持 Default 值（null / -1），
     * 由 {@link #components} 决定该项是否参与加权。</p>
     */
    private void loadResumeProfile(UserProfile p, String userId, ModelCache model) {
        List<Resume> list = resumeMapper.selectList(new QueryWrapper<Resume>()
                .eq("user_id", userId).orderByDesc("id").last("limit 1"));
        if (list == null || list.isEmpty()) {
            return;
        }
        Resume r = list.get(0);

        // 期望职位：与岗位类别做简单关键词匹配，避免用户刚注册时只能看热门岗位。
        if (!StringUtils.isEmpty(r.getExpectPosition())) {
            String position = r.getExpectPosition().trim();
            String normalizedPosition = normalizeText(position);
            for (Map.Entry<Long, String> e : model.classNames.entrySet()) {
                String className = normalizeText(e.getValue());
                if (!normalizedPosition.isEmpty() && !className.isEmpty()
                        && (normalizedPosition.contains(className)
                        || className.contains(normalizedPosition))) {
                    p.classWeights.merge(e.getKey(), 1.0, Double::sum);
                }
            }
        }

        // 简历技能与平台标签对齐，支持 Java、Spring Boot、MySQL 等显式技能匹配。
        addResumeSkillTags(p, r.getSkills(), model);

        // 期望职位、技能和个人优势进入文本画像，与岗位描述做 TF-IDF 余弦相似度。
        addResumeText(p, r.getExpectPosition(), r.getSkills(), r.getAdvantage(), model);

        if (!StringUtils.isEmpty(r.getExpectCity())) {
            p.expectCity = r.getExpectCity().trim();
        }
        double[] range = parseSalary(r.getExpectSalary());
        p.salaryMin = range[0];
        p.salaryMax = range[1];
    }

    /** 把简历中用逗号、顿号或空格分隔的技能映射到平台标签。 */
    private void addResumeSkillTags(UserProfile p, String skills, ModelCache model) {
        if (StringUtils.isEmpty(skills)) {
            return;
        }
        // 不按空格切分，否则 “Spring Boot” 会被拆成两个无法匹配的片段。
        String[] parts = skills.split("[,，;；、/|]+");
        for (String part : parts) {
            String skill = normalizeText(part);
            if (skill.isEmpty()) {
                continue;
            }
            for (Map.Entry<Long, String> e : model.tagNames.entrySet()) {
                if (skill.equals(normalizeText(e.getValue()))) {
                    p.tagVec.merge(e.getKey(), 2.0, Double::sum);
                    addHitTagName(p, e.getValue());
                }
            }
        }
    }

    private void addResumeText(UserProfile p, String position, String skills, String advantage, ModelCache model) {
        Map<String, Integer> tf = new HashMap<>();
        for (String term : tokenize(position, skills, advantage)) {
            if (model.termIdf.containsKey(term)) {
                tf.merge(term, 1, Integer::sum);
            }
        }
        tf.forEach((term, count) -> {
            double idf = model.termIdf.getOrDefault(term, 1.0);
            p.textVec.merge(term, (1.0 + Math.log(count)) * idf, Double::sum);
        });
    }

    private void addHitTagName(UserProfile p, String name) {
        if (name != null && !p.hitTagNames.contains(name)) {
            p.hitTagNames.add(name);
        }
    }

    /**
     * 由已经填好 {@code interactions} 的画像，反哺出标签 / 类别 / 文本画像，并归一化。
     *
     * <p>抽成独立方法是为了让"线上读库"和"离线评测喂训练集"两条路径
     * <b>共用同一套画像构建逻辑</b>，避免评测代码与线上代码实现不一致
     * （那样测出来的结果说明不了线上的效果）。</p>
     */
    private UserProfile finishProfile(UserProfile p, ModelCache model) {
        // ---------- 由行为反哺标签与类别画像 ----------
        for (Map.Entry<Long, Double> e : p.interactions.entrySet()) {
            double w = e.getValue();
            Thing item = model.itemIndex.get(e.getKey());
            if (item == null) {
                continue;
            }
            List<Long> tags = model.itemTags.get(item.getId());
            if (tags != null) {
                for (Long tagId : tags) {
                    p.tagVec.merge(tagId, TAG_FROM_ACTION * w, Double::sum);
                }
            }
            if (item.getClassificationId() != null) {
                p.classWeights.merge(item.getClassificationId(), 0.5 * w, Double::sum);
            }
        }

        // ---------- 文本画像：交互岗位的描述向量按行为权重叠加 ----------
        for (Map.Entry<Long, Double> e : p.interactions.entrySet()) {
            Map<String, Double> vec = model.itemVectors.get(e.getKey());
            if (vec == null) {
                continue;
            }
            final double w = e.getValue();
            vec.forEach((term, v) -> p.textVec.merge(term, v * w, Double::sum));
        }

        // ---------- 归一化 ----------
        l2Normalize(p.tagVec);
        l2Normalize(p.textVec);

        // 只要手里有任何一条可用信息就不算冷启动：简历里填了期望城市或薪资的新用户，
        // 虽然还没有标签和行为，但已经能按意向做初步排序，没必要退化成"只看热度"。
        p.coldStart = p.tagVec.isEmpty() && p.textVec.isEmpty() && p.classWeights.isEmpty()
                && p.interactions.isEmpty() && p.expectCity == null && p.salaryMin < 0;
        return p;
    }

    /**
     * <b>离线评测专用</b>：直接用给定的交互集合构建用户画像，不读数据库。
     *
     * <p>留一法评测要求"留出的那一条不得参与训练"，而
     * {@link #buildProfile} 会把库里该用户的全部行为读进来 —— 那样留出项又会
     * 通过行为反哺标签/文本画像泄回模型，导致指标虚高。所以评测必须走这条路径。</p>
     */
    private UserProfile buildProfileFromInteractions(Map<Long, Double> interactions, ModelCache model) {
        UserProfile p = new UserProfile();
        if (interactions != null) {
            for (Map.Entry<Long, Double> e : interactions.entrySet()) {
                if (e.getKey() != null && e.getValue() != null) {
                    p.interactions.put(e.getKey(), e.getValue());
                }
            }
        }
        return finishProfile(p, model);
    }

    /** 汇总三类行为，同一岗位取最大行为权重（避免重复计数） */
    private void collectInteractions(String userId, UserProfile p, ModelCache model) {
        for (ThingCollect c : thingCollectMapper.selectList(
                new QueryWrapper<ThingCollect>().eq("user_id", userId))) {
            mergeInteraction(p, c.getThingId(), ACT_COLLECT);
        }
        for (ThingWish w : thingWishMapper.selectList(
                new QueryWrapper<ThingWish>().eq("user_id", userId))) {
            mergeInteraction(p, w.getThingId(), ACT_WISH);
        }
        for (Post po : postMapper.selectList(
                new QueryWrapper<Post>().eq("user_id", userId))) {
            mergeInteraction(p, po.getThingId(), ACT_POST);
            Long pid = parseLong(po.getThingId());
            if (pid != null) {
                p.postedItems.add(pid);
            }
        }
    }

    private void mergeInteraction(UserProfile p, String thingId, double weight) {
        Long id = parseLong(thingId);
        if (id == null) {
            return;
        }
        p.interactions.merge(id, weight, Math::max);
    }

    // ==================================================================
    //  打分
    // ==================================================================

    private static class Scored {
        final Thing thing;
        final double score;
        /**
         * 热度分量，仅作"得分相同时的次级排序关键字"。
         *
         * <p>由于 {@code W_HOT = 0}，热度不再进入总分；但如果完全不看热度，
         * 两个内容特征完全相同的岗位（例如同标签同类别、描述高度重合）会得分相等，
         * 排序就退化成数据库返回顺序，结果不可控。用热度兜底可以让"同样匹配时
         * 更热门的岗位靠前"，更符合求职者的直觉。</p>
         */
        final double hot;
        String reason;
        int percent;

        Scored(Thing thing, double score, String reason) {
            this(thing, score, 0, reason);
        }

        Scored(Thing thing, double score, double hot, String reason) {
            this.thing = thing;
            this.score = score;
            this.hot = hot;
            this.reason = reason;
        }
    }

    /**
     * 推荐结果排序规则：先按融合得分降序，得分相同时按热度降序兜底。
     *
     * <p>之所以要把"热度"当作次级关键字，是因为 {@code W_HOT = 0} 之后热度不再
     * 进入总分，若两岗位得分完全相等（内容特征高度重合时会发生），
     * 排序将退化为列表插入顺序。详见 {@link Scored#hot}。</p>
     */
    private static final Comparator<Scored> RANKING =
            Comparator.comparingDouble((Scored s) -> s.score).reversed()
                    .thenComparing(Comparator.comparingDouble((Scored s) -> s.hot).reversed());

    /** 对单个岗位计算三路融合得分（线上路径：使用默认权重并生成推荐理由） */
    private Scored score(Thing item, UserProfile profile, ModelCache model) {
        return score(item, profile, model, W_CB, W_CF, W_HOT, true);
    }

    /**
     * 对单个岗位计算融合得分。
     *
     * <p>权重做成参数是为了支撑<b>消融对比实验</b>：把三路召回的权重设为
     * (1,0,0) 就是"纯 CB"，(0,1,0) 就是"纯 CF"，(0,0,1) 就是"纯热度"基线。
     * 这样对比实验复用的是同一套特征与同一套打分代码，只有权重不同，
     * 结论才有说服力 —— 不存在"两个算法实现细节不同所以没法比"的问题。</p>
     *
     * @param explain 是否生成推荐理由。离线评测会遍历全部岗位打分，
     *                理由字符串用不上，跳过可以省掉大量无意义的字符串拼接。
     */
    private Scored score(Thing item, UserProfile profile, ModelCache model,
                         double wCb, double wCf, double wHot, boolean explain) {
        // ---------- 冷启动：没有画像可用，退化为"热度 + 新鲜度" ----------
        if (profile.coldStart) {
            double hot = model.hotOf(item.getId());
            double fresh = freshness(item);
            double s = 0.55 * hot + 0.45 * fresh;
            return new Scored(item, s, hot, explain
                    ? "热门岗位 · " + num(item.getPv(), 0) + " 人浏览" : null);
        }

        Components c = components(item, profile, model);
        double s = wCb * c.cb + wCf * c.cf + wHot * c.hot;
        String reason = explain
                ? buildReason(item, profile, model, c)
                : null;
        return new Scored(item, s, c.hot, reason);
    }

    /**
     * 三路召回的原始分量。单独算出来是为了让"打分"与"融合"解耦：
     * 融合权重可以随时调整（甚至做网格搜索调参），而特征计算只需做一次。
     */
    private static class Components {
        /** CB 基于内容的融合得分 */
        double cb;
        /** CF 协同过滤得分 */
        double cf;
        /** HOT 热度得分 */
        double hot;
        /** CB 内部构成，仅用于生成推荐理由 */
        double tagCos;
        double textCos;
        double classMatch;
        double cityMatch;
        double salaryMatch;
        /** 本次打分时各维度实际使用的权重（缺项已置 0）与权重和 */
        double wTag;
        double wText;
        double wClass;
        double wCity;
        double wSalary;
        double wSum;
    }

    /** 计算单个岗位的三路召回分量（不含融合权重） */
    private Components components(Thing item, UserProfile profile, ModelCache model) {
        Components c = new Components();

        // ---------- ① CB 基于内容：五个维度加权，缺项按比例回补 ----------
        c.tagCos = cosine(profile.tagVec, model.itemTagVectors.get(item.getId()));
        c.textCos = cosine(profile.textVec, model.itemVectors.get(item.getId()));
        c.classMatch = classMatch(profile, item, model);
        c.cityMatch = cityMatch(profile, item);
        c.salaryMatch = salaryMatch(profile, item);
        // 简历里没填期望城市 / 薪资时，对应维度不参与加权，其权重按比例回补给其余维度，
        // 否则这类用户的内容分上限只有 0.80，永远排在填了简历的人后面。
        c.wTag = W_CB_TAG;
        c.wText = W_CB_TEXT;
        c.wClass = W_CB_CLASS;
        c.wCity = profile.expectCity == null ? 0 : W_CB_CITY;
        c.wSalary = profile.salaryMin < 0 ? 0 : W_CB_SALARY;
        c.wSum = c.wTag + c.wText + c.wClass + c.wCity + c.wSalary;
        c.cb = (c.wTag * c.tagCos + c.wText * c.textCos + c.wClass * c.classMatch
                + c.wCity * c.cityMatch + c.wSalary * c.salaryMatch) / c.wSum;

        // ---------- ② CF 协同过滤 ----------
        double cf = 0;
        double simSum = 0;
        for (Map.Entry<Long, Double> e : profile.interactions.entrySet()) {
            double sim = model.simOf(e.getKey(), item.getId());
            if (sim > 0) {
                cf += sim * e.getValue();
                simSum += sim;
            }
        }
        c.cf = simSum > 0 ? cf / simSum : 0;

        // ---------- ③ HOT 热度 ----------
        c.hot = model.hotOf(item.getId());
        return c;
    }

    /**
     * 生成推荐理由：取"对最终得分贡献最大"的那一维度作为解释。
     *
     * <p>贡献 = 该维度实际使用的权重 × 该维度得分。用贡献而不是原始得分来比较，
     * 是因为各维度量纲相同（都是 0~1）但权重不同：技能标签得分 0.6 的贡献
     * （0.6×0.40=0.24）明显大于描述文本得分 0.6 的贡献（0.6×0.25=0.15），
     * 直接比得分会让理由与实际排序依据脱节。</p>
     */
    private String buildReason(Thing item, UserProfile p, ModelCache model, Components c) {
        double cTag = c.wTag * c.tagCos;
        double cText = c.wText * c.textCos;
        double cClass = c.wClass * c.classMatch;
        double cCity = c.wCity * c.cityMatch;
        double cSalary = c.wSalary * c.salaryMatch;
        double cCf = W_CF * c.cf;

        // 命中的技能标签（按权重降序，最多取 2 个）
        List<String> topTags = model.itemTags.getOrDefault(item.getId(), Collections.emptyList()).stream()
                .filter(t -> p.tagVec.containsKey(t))
                .sorted((a, b) -> Double.compare(p.tagVec.getOrDefault(b, 0d), p.tagVec.getOrDefault(a, 0d)))
                .limit(2)
                .map(model.tagNames::get)
                .filter(java.util.Objects::nonNull)
                .collect(Collectors.toList());

        // 按固定优先级挑一句最能被用户看懂的理由，而不是机械地比大小：
        // 技能是求职者最关心的，优先说；其次是城市与薪资这类硬条件；
        // 再其次是"看过类似岗位"，最后才是类别与描述文本这种间接依据。
        if (cTag >= REASON_MIN && !topTags.isEmpty()) {
            return "与你关注的「" + String.join("、", topTags) + "」等技能匹配";
        }
        if (cCity >= REASON_MIN) {
            return "工作地点在你期望的「" + p.expectCity + "」";
        }
        if (cSalary >= REASON_MIN) {
            return "薪资「" + item.getSalary() + "」与你的期望接近";
        }
        if (cCf >= REASON_MIN) {
            return "和你投递 / 收藏过的岗位相似";
        }
        if (cClass >= REASON_MIN) {
            String className = model.classNames.get(item.getClassificationId());
            if (className != null) {
                return "你关注过「" + className + "」方向的岗位";
            }
        }
        if (cText >= REASON_MIN) {
            return "岗位描述与你的求职意向高度相关";
        }
        return "热门岗位 · " + num(item.getPv(), 0) + " 人浏览";
    }

    /**
     * 城市匹配度：岗位工作城市与简历里的期望城市一致记 1，否则记 0。
     *
     * <p>岗位的 location 存的是城市名（如"厦门"），个别数据写成"福建·厦门"这种
     * 带省份的形式，所以用双向包含判断，而不是严格相等。</p>
     */
    private double cityMatch(UserProfile p, Thing item) {
        if (p.expectCity == null || StringUtils.isEmpty(item.getLocation())) {
            return 0;
        }
        String want = p.expectCity;
        String job = item.getLocation().trim();
        if (job.equals(want) || job.contains(want) || want.contains(job)) {
            return 1;
        }
        return 0;
    }

    /**
     * 薪资匹配度：岗位薪资区间与期望薪资区间的重叠程度。
     *
     * <p>重叠部分占期望区间的比例即为得分；两段区间只是相邻（差距不到 2K）
     * 记 0.5；完全不搭边（例如期望 8-12K、岗位 25-40K）记 0 —— 薪资差得远
     * 通常意味着职级或能力要求也对不上，不能因为"给得多"就算匹配。</p>
     */
    private double salaryMatch(UserProfile p, Thing item) {
        if (p.salaryMin < 0) {
            return 0;
        }
        double[] job = parseSalary(item.getSalary());
        if (job[0] < 0) {
            return 0;
        }
        double overlap = Math.min(p.salaryMax, job[1]) - Math.max(p.salaryMin, job[0]);
        if (overlap > 0) {
            double span = Math.max(1e-6, p.salaryMax - p.salaryMin);
            return Math.max(0, Math.min(1, overlap / span));
        }
        double gap = Math.max(p.salaryMin - job[1], job[0] - p.salaryMax);
        return gap <= 2 ? 0.5 : 0;
    }

    /** "8-12K" / "15k-20k" / "8~12K" 这类薪资写法解析为 {下限, 上限}，解析失败返回 {-1,-1} */
    static double[] parseSalary(String text) {
        if (StringUtils.isEmpty(text)) {
            return new double[]{-1, -1};
        }
        Matcher m = SALARY_RANGE.matcher(text.toLowerCase());
        if (!m.find()) {
            return new double[]{-1, -1};
        }
        double a = Double.parseDouble(m.group(1));
        double b = Double.parseDouble(m.group(2));
        // 个别数据写成 "8000-12000元"，单位是元而不是 K，这里统一换算成 K/月
        if (a > 100) {
            a = a / 1000;
        }
        if (b > 100) {
            b = b / 1000;
        }
        return new double[]{Math.min(a, b), Math.max(a, b)};
    }

    /** 类别匹配度：画像里该类别的权重 / 画像中的最大类别权重 */
    private double classMatch(UserProfile p, Thing item, ModelCache model) {
        if (item.getClassificationId() == null || p.classWeights.isEmpty()) {
            return 0;
        }
        Double w = p.classWeights.get(item.getClassificationId());
        if (w == null) {
            return 0;
        }
        double max = p.classWeights.values().stream().mapToDouble(Double::doubleValue).max().orElse(1);
        return max <= 0 ? 0 : w / max;
    }

    /** 两个岗位之间的内容相似度（标签重叠 + 同类别 + 描述文本） */
    private double contentSim(Long a, Long b, ModelCache model) {
        double tagCos = cosine(model.itemTagVectors.get(a), model.itemTagVectors.get(b));
        double textCos = cosine(model.itemVectors.get(a), model.itemVectors.get(b));
        Thing ta = model.itemIndex.get(a);
        Thing tb = model.itemIndex.get(b);
        double cls = (ta != null && tb != null && ta.getClassificationId() != null
                && ta.getClassificationId().equals(tb.getClassificationId())) ? 1 : 0;
        return 0.45 * tagCos + 0.35 * textCos + 0.20 * cls;
    }

    /** 发布时间新鲜度，0~1 */
    private double freshness(Thing item) {
        Long ts = parseLong(item.getCreateTime());
        if (ts == null) {
            return 0.5;
        }
        double days = (System.currentTimeMillis() - ts) / 86400000.0;
        double f = 1 - days / FRESH_DAYS;
        return Math.max(0, Math.min(1, f));
    }

    // ==================================================================
    //  岗位特征库（带 TTL 缓存）
    // ==================================================================

    private static class ModelCache {
        long buildTime;
        List<Thing> items = new ArrayList<>();
        Map<Long, Thing> itemIndex = new HashMap<>();
        Map<Long, List<Long>> itemTags = new HashMap<>();
        /** 岗位标签权重向量（L2 归一化） */
        Map<Long, Map<Long, Double>> itemTagVectors = new HashMap<>();
        /** 岗位描述文本 TF-IDF 向量（L2 归一化） */
        Map<Long, Map<String, Double>> itemVectors = new HashMap<>();
        /** 岗位文本词表中的 IDF，供简历文本画像复用 */
        Map<String, Double> termIdf = new HashMap<>();
        Map<Long, String> tagNames = new HashMap<>();
        Map<Long, String> classNames = new HashMap<>();
        Map<Long, String> companyNames = new HashMap<>();
        /** 岗位 -> 交互用户集合 */
        Map<Long, Set<String>> itemUsers = new HashMap<>();
        /** 岗位热度原始值 */
        Map<Long, Double> hotRaw = new HashMap<>();
        double maxHot = 1;
        /** 预计算的 item-item 共现余弦相似度：i -> (j -> sim) */
        Map<Long, Map<Long, Double>> itemItemSim = new HashMap<>();

        double simOf(Long a, Long b) {
            Map<Long, Double> m = itemItemSim.get(a);
            if (m == null) {
                return 0;
            }
            return m.getOrDefault(b, 0d);
        }

        double hotOf(Long id) {
            if (maxHot <= 0) {
                return 0;
            }
            return hotRaw.getOrDefault(id, 0d) / maxHot;
        }
    }

    private ModelCache getModel() {
        ModelCache c = this.modelCache;
        if (c != null && System.currentTimeMillis() - c.buildTime < CACHE_TTL) {
            return c;
        }
        synchronized (this) {
            c = this.modelCache;
            if (c != null && System.currentTimeMillis() - c.buildTime < CACHE_TTL) {
                return c;
            }
            c = buildModel();
            this.modelCache = c;
        }
        return c;
    }

    private ModelCache buildModel() {
        long start = System.currentTimeMillis();
        ModelCache m = new ModelCache();

        // ---------- 1. 基础字典 ----------
        for (Tag t : tagMapper.selectList(new QueryWrapper<>())) {
            m.tagNames.put(t.getId(), t.getTitle());
        }
        for (Classification c : classificationMapper.selectList(new QueryWrapper<>())) {
            m.classNames.put(c.getId(), c.getTitle());
        }
        for (Company c : companyMapper.selectList(new QueryWrapper<>())) {
            m.companyNames.put(c.getId(), c.getTitle());
        }

        // ---------- 2. 在架岗位 ----------
        m.items = thingMapper.selectList(new QueryWrapper<Thing>().eq("status", "1"));
        for (Thing t : m.items) {
            m.itemIndex.put(t.getId(), t);
        }

        // ---------- 3. 岗位标签 ----------
        Map<Long, List<ThingTag>> tagRels = thingTagMapper.selectList(new QueryWrapper<>())
                .stream().collect(Collectors.groupingBy(ThingTag::getThingId));
        for (Thing t : m.items) {
            List<Long> tags = tagRels.getOrDefault(t.getId(), Collections.emptyList())
                    .stream().map(ThingTag::getTagId).distinct().collect(Collectors.toList());
            m.itemTags.put(t.getId(), tags);
            // 标签权重向量：有该标签记 1，L2 归一化后即 1/sqrt(n)
            Map<Long, Double> vec = new HashMap<>();
            for (Long tagId : tags) {
                vec.put(tagId, 1.0);
            }
            l2Normalize(vec);
            m.itemTagVectors.put(t.getId(), vec);
        }

        // ---------- 4. 描述文本 TF-IDF ----------
        Map<Long, List<String>> docTokens = new HashMap<>();
        Map<String, Integer> df = new HashMap<>();
        for (Thing t : m.items) {
            List<String> tokens = tokenize(t.getTitle(), t.getDescription());
            docTokens.put(t.getId(), tokens);
            for (String term : new HashSet<>(tokens)) {
                df.merge(term, 1, Integer::sum);
            }
        }
        int n = Math.max(1, m.items.size());
        for (Thing t : m.items) {
            List<String> tokens = docTokens.getOrDefault(t.getId(), Collections.emptyList());
            Map<String, Integer> tf = new HashMap<>();
            for (String term : tokens) {
                tf.merge(term, 1, Integer::sum);
            }
            Map<String, Double> vec = new HashMap<>();
            tf.forEach((term, cnt) -> {
                double idf = Math.log((n + 1.0) / (df.getOrDefault(term, 0) + 1.0)) + 1.0;
                m.termIdf.put(term, idf);
                vec.put(term, (1 + Math.log(cnt)) * idf);
            });
            l2Normalize(vec);
            m.itemVectors.put(t.getId(), vec);
        }

        // ---------- 5. 热度 ----------
        for (Thing t : m.items) {
            double raw = num(t.getPv(), 0) * 0.4
                    + num(t.getWishCount(), 0) * 1.2
                    + num(t.getCollectCount(), 0) * 1.5
                    + num(t.getRecommendCount(), 0) * 0.8;
            m.hotRaw.put(t.getId(), raw);
        }
        m.maxHot = m.hotRaw.values().stream().mapToDouble(Double::doubleValue).max().orElse(1);

        // ---------- 6. 物品-用户 共现矩阵（协同过滤） ----------
        collectUserItem(m, thingCollectMapper.selectList(new QueryWrapper<>()), ThingCollect::getThingId, ThingCollect::getUserId);
        collectUserItem(m, thingWishMapper.selectList(new QueryWrapper<>()), ThingWish::getThingId, ThingWish::getUserId);
        collectUserItem(m, postMapper.selectList(new QueryWrapper<>()), Post::getThingId, Post::getUserId);
        m.itemItemSim = cooccurrence(m.itemUsers);

        m.buildTime = System.currentTimeMillis();
        logger.info("推荐特征库构建完成：岗位 {} 个、标签 {} 个、共现边 {} 条，耗时 {} ms",
                m.items.size(), m.tagNames.size(),
                m.itemItemSim.values().stream().mapToInt(Map::size).sum(),
                m.buildTime - start);
        return m;
    }

    /**
     * 由"岗位 → 交互过的用户集合"计算 item-item 共现余弦相似度。
     *
     * <p>相似度 = 共同用户数 / sqrt(岗位A的用户数 × 岗位B的用户数)，
     * 即把每个岗位表示成"用户集合向量"后求余弦。抽成独立方法后，
     * 线上路径（全量行为）与离线评测（训练集）可以共用同一套计算，
     * 评测时只需把 {@code itemUsers} 换成训练集构建的那一份。</p>
     */
    private Map<Long, Map<Long, Double>> cooccurrence(Map<Long, Set<String>> itemUsers) {
        Map<Long, Map<Long, Double>> sim = new HashMap<>();
        for (Map.Entry<Long, Set<String>> a : itemUsers.entrySet()) {
            Map<Long, Double> sims = new HashMap<>();
            Set<String> ua = a.getValue();
            for (Map.Entry<Long, Set<String>> b : itemUsers.entrySet()) {
                if (a.getKey().equals(b.getKey())) {
                    continue;
                }
                Set<String> ub = b.getValue();
                long inter = ua.stream().filter(ub::contains).count();
                if (inter == 0) {
                    continue;
                }
                double v = inter / Math.sqrt((double) ua.size() * ub.size());
                if (v > 0) {
                    sims.put(b.getKey(), v);
                }
            }
            sim.put(a.getKey(), sims);
        }
        return sim;
    }

    /**
     * 复制一份模型用于离线评测：静态特征（标签 / 文本 / 热度 / 类别）直接复用，
     * <b>只替换 item-item 共现矩阵</b>为训练集算出来的那一份。
     *
     * <p>静态特征与用户行为无关，可以安全共享；共现矩阵依赖用户行为，
     * 必须用训练集重算 —— 否则就是数据泄漏。这个复制的开销极小（只新建一个对象、
     * 复用十几个 Map 引用），却换来了实验的可信度。</p>
     */
    private ModelCache copyWithCooccurrence(ModelCache base, Map<Long, Set<String>> itemUsers) {
        ModelCache m = new ModelCache();
        m.buildTime = base.buildTime;
        m.items = base.items;
        m.itemIndex = base.itemIndex;
        m.itemTags = base.itemTags;
        m.itemTagVectors = base.itemTagVectors;
        m.itemVectors = base.itemVectors;
        m.termIdf = base.termIdf;
        m.tagNames = base.tagNames;
        m.classNames = base.classNames;
        m.companyNames = base.companyNames;
        m.hotRaw = base.hotRaw;
        m.maxHot = base.maxHot;
        m.itemUsers = itemUsers;
        m.itemItemSim = cooccurrence(itemUsers);
        return m;
    }

    private <T> void collectUserItem(ModelCache m, List<T> rows,
                                     java.util.function.Function<T, String> thingIdGetter,
                                     java.util.function.Function<T, String> userIdGetter) {
        for (T row : rows) {
            Long tid = parseLong(thingIdGetter.apply(row));
            String uid = userIdGetter.apply(row);
            if (tid == null || StringUtils.isEmpty(uid)) {
                continue;
            }
            m.itemUsers.computeIfAbsent(tid, k -> new LinkedHashSet<>()).add(uid);
        }
    }

    // ==================================================================
    //  工具方法
    // ==================================================================

    /** 中文按 2-gram、英文按词切分，并过滤停用词 */
    static List<String> tokenize(String... texts) {
        List<String> tokens = new ArrayList<>();
        for (String text : texts) {
            if (text == null || text.isEmpty()) {
                continue;
            }
            String s = text.toLowerCase();
            Matcher en = EN_WORD.matcher(s);
            while (en.find()) {
                String w = en.group();
                if (w.length() >= 2 && !STOP_WORDS.contains(w)) {
                    tokens.add(w);
                }
            }
            Matcher zh = ZH_RUN.matcher(s);
            while (zh.find()) {
                String run = zh.group();
                if (run.length() >= 2 && run.length() <= ZH_WHOLE_MAX && !STOP_WORDS.contains(run)) {
                    tokens.add(run);
                }
                for (int i = 0; i + 2 <= run.length(); i++) {
                    String bi = run.substring(i, i + 2);
                    if (!STOP_WORDS.contains(bi)) {
                        tokens.add(bi);
                    }
                }
            }
        }
        return tokens;
    }

    /** 技能/职位比较用的轻量归一化：忽略大小写、空格和常见标点。 */
    private static String normalizeText(String text) {
        if (text == null) {
            return "";
        }
        return text.toLowerCase(Locale.ROOT)
                .replaceAll("[^a-z0-9\\u4e00-\\u9fa5]+", "");
    }

    /** 余弦相似度；任一向量为空则返回 0 */
    static <K> double cosine(Map<K, Double> a, Map<K, Double> b) {
        if (a == null || b == null || a.isEmpty() || b.isEmpty()) {
            return 0;
        }
        Map<K, Double> small = a.size() <= b.size() ? a : b;
        Map<K, Double> large = small == a ? b : a;
        double dot = 0;
        for (Map.Entry<K, Double> e : small.entrySet()) {
            Double v = large.get(e.getKey());
            if (v != null) {
                dot += e.getValue() * v;
            }
        }
        // 两侧向量均已 L2 归一化，点积即余弦
        return Math.max(0, Math.min(1, dot));
    }

    /** 原地 L2 归一化 */
    static <K> void l2Normalize(Map<K, Double> vec) {
        double norm = Math.sqrt(vec.values().stream().mapToDouble(v -> v * v).sum());
        if (norm <= 0) {
            return;
        }
        vec.replaceAll((k, v) -> v / norm);
    }

    /** 把原始得分映射到 PERCENT_MIN ~ PERCENT_MAX */
    private int toPercent(double score, double min, double max) {
        if (max - min < 1e-6) {
            return (PERCENT_MIN + PERCENT_MAX) / 2 + 5;
        }
        double ratio = (score - min) / (max - min);
        return (int) Math.round(PERCENT_MIN + ratio * (PERCENT_MAX - PERCENT_MIN));
    }

    /** 填充企业名称与标签名，供前端列表直接展示 */
    private void decorate(List<Thing> list, ModelCache m) {
        for (Thing t : list) {
            if (!StringUtils.isEmpty(t.getCompanyId())) {
                Long cid = parseLong(t.getCompanyId());
                if (cid != null) {
                    t.setCompanyTitle(m.companyNames.get(cid));
                }
            }
            List<Long> tagIds = m.itemTags.get(t.getId());
            if (tagIds != null) {
                t.setTagTitles(tagIds.stream().map(m.tagNames::get)
                        .filter(java.util.Objects::nonNull).collect(Collectors.toList()));
                t.setTags(tagIds);
            }
        }
    }

    /** 复制岗位实体，避免把推荐计算的展示字段写回共享缓存对象。 */
    private Thing copyThing(Thing source) {
        Thing target = new Thing();
        target.setId(source.getId());
        target.setTitle(source.getTitle());
        target.setCover(source.getCover());
        target.setDescription(source.getDescription());
        target.setEducation(source.getEducation());
        target.setStatus(source.getStatus());
        target.setCreateTime(source.getCreateTime());
        target.setLocation(source.getLocation());
        target.setSalary(source.getSalary());
        target.setWorkExpe(source.getWorkExpe());
        target.setPv(source.getPv());
        target.setRecommendCount(source.getRecommendCount());
        target.setWishCount(source.getWishCount());
        target.setCollectCount(source.getCollectCount());
        target.setClassificationId(source.getClassificationId());
        target.setUserId(source.getUserId());
        target.setCompanyId(source.getCompanyId());
        if (source.getTags() != null) {
            target.setTags(new ArrayList<>(source.getTags()));
        }
        if (source.getTagTitles() != null) {
            target.setTagTitles(new ArrayList<>(source.getTagTitles()));
        }
        target.setCompanyTitle(source.getCompanyTitle());
        return target;
    }

    private static Long parseLong(String s) {
        if (StringUtils.isEmpty(s)) {
            return null;
        }
        try {
            return Long.parseLong(s.trim());
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private static int num(String s, int def) {
        Long v = parseLong(s);
        return v == null ? def : v.intValue();
    }

    private static double round4(double v) {
        return Math.round(v * 10000d) / 10000d;
    }
}
