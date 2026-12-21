package com.gk.study.controller;

import com.gk.study.common.APIResponse;
import com.gk.study.common.ResponeCode;
import com.gk.study.entity.User;
import com.gk.study.permission.Access;
import com.gk.study.permission.AccessLevel;
import com.gk.study.service.RecommendEvaluator;
import com.gk.study.service.RecommendService;
import com.gk.study.service.UserService;
import com.gk.study.security.AuthContext;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.util.StringUtils;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestMethod;
import org.springframework.web.bind.annotation.RestController;

/**
 * 岗位智能推荐接口
 *
 * <pre>
 *   GET /api/recommend/list?userId=&size=      个性化推荐（未登录自动走冷启动）
 *   GET /api/recommend/similar?thingId=&size=  相似职位（详情页用）
 *   GET /api/recommend/hot?size=               热门职位榜
 *   GET /api/recommend/evaluate?...            推荐效果离线评估（管理员，用于论文实验）
 * </pre>
 *
 * <p>用户身份识别优先级：显式 userId &gt; 登录 token 反查。
 * 未登录用户返回基于热度与新鲜度的冷启动推荐，保证首页永远有内容。</p>
 */
@RestController
@RequestMapping("/recommend")
public class RecommendController {

    private final static Logger logger = LoggerFactory.getLogger(RecommendController.class);

    @Autowired
    RecommendService recommendService;

    @Autowired
    RecommendEvaluator recommendEvaluator;

    @Autowired
    UserService userService;

    /** 个性化岗位推荐 */
    @RequestMapping(value = "/list", method = RequestMethod.GET)
    public APIResponse list(String userId, String token, String size) {
        String uid = resolveUserId(userId, token);
        return new APIResponse(ResponeCode.SUCCESS, "推荐成功",
                recommendService.recommendForUser(uid, parseInt(size, 12)));
    }

    /** 相似职位推荐 */
    @RequestMapping(value = "/similar", method = RequestMethod.GET)
    public APIResponse similar(String thingId, String size) {
        return new APIResponse(ResponeCode.SUCCESS, "查询成功",
                recommendService.similarItems(thingId, parseInt(size, 6)));
    }

    /** 热门职位榜 */
    @RequestMapping(value = "/hot", method = RequestMethod.GET)
    public APIResponse hot(String size) {
        return new APIResponse(ResponeCode.SUCCESS, "查询成功",
                recommendService.hotList(parseInt(size, 10)));
    }

    /**
     * 推荐效果离线评估（论文实验用）。
     *
     * <p>这是"智能推荐"这个题目的实验支撑：用留一法算出各策略的
     * HitRate / Precision / Recall / F1 / NDCG / MRR / Coverage，
     * 并给出随机与热门两个基线做对照。</p>
     *
     * <pre>
     *   mode=strategy       对比消融策略（默认）：随机 / 热门 / 纯CB / 纯CF / 融合
     *   mode=grid           融合权重网格搜索（38 组权重，按命中率排序）
     *   dataset=real        真实行为数据（样本量小，作可行性验证）
     *   dataset=synthetic   合成行为日志（默认，用于正式对比实验）
     *   k=5                 截断位
     *   users=40            合成用户数
     *   seed=42             随机种子（固定即可复现）
     *   poolSize=0          偏好池容量：0=按岗位库比例（默认）；&gt;0=固定容量
     * </pre>
     *
     * <p><b>关于 poolSize：</b>合成数据的命中难度由"偏好池 / K"决定。池子按比例
     * （岗位库的 30%）计算时会随岗位库扩容而变大，HitRate@K 的理论上限
     * （≈ K / 池大小）机械下降 —— 岗位库 60 → 210 时上限从 27.8% 掉到 7.9%。
     * 要让不同规模的实验可比，指定一个固定的 poolSize（例如 18）。</p>
     *
     * <p>限定管理员访问：评估会遍历全部用户与全部候选岗位重建模型，
     * 属于离线批处理任务，不应该对外公开。</p>
     */
    @Access(level = AccessLevel.SUPER)
    @RequestMapping(value = "/evaluate", method = RequestMethod.GET)
    public APIResponse evaluate(String mode, String dataset, String k, String users,
                                String minAct, String maxAct, String seed, String poolSize) {
        boolean grid = "grid".equalsIgnoreCase(mode == null ? "" : mode.trim());
        int ps = Math.max(0, parseInt(poolSize, 0));
        return new APIResponse(ResponeCode.SUCCESS, grid ? "权重调优完成" : "评估完成",
                grid
                        ? recommendEvaluator.tuneWeights(dataset, parseInt(k, 5), parseInt(users, 40),
                        parseInt(minAct, 4), parseInt(maxAct, 9), parseLong(seed, 42L), ps)
                        : recommendEvaluator.evaluate(dataset, parseInt(k, 5), parseInt(users, 40),
                        parseInt(minAct, 4), parseInt(maxAct, 9), parseLong(seed, 42L), ps));
    }

    /**
     * 解析用户身份：优先取前端显式传入的 userId，其次用登录 token 反查。
     * 都拿不到时返回 null，由推荐服务走冷启动策略。
     */
    private String resolveUserId(String userId, String token) {
        // 推荐结果只允许基于当前登录用户生成，避免通过参数读取他人的偏好。
        return AuthContext.isLogin() ? AuthContext.userId() : null;
    }

    private int parseInt(String s, int def) {
        if (StringUtils.isEmpty(s)) {
            return def;
        }
        try {
            return Integer.parseInt(s.trim());
        } catch (NumberFormatException e) {
            return def;
        }
    }

    private long parseLong(String s, long def) {
        if (StringUtils.isEmpty(s)) {
            return def;
        }
        try {
            return Long.parseLong(s.trim());
        } catch (NumberFormatException e) {
            return def;
        }
    }
}
