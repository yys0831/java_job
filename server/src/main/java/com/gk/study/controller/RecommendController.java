package com.gk.study.controller;

import com.gk.study.common.APIResponse;
import com.gk.study.common.ResponeCode;
import com.gk.study.service.RecommendService;
import com.gk.study.service.UserService;
import com.gk.study.security.AuthContext;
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
 * </pre>
 *
 * <p>用户身份识别优先级：显式 userId &gt; 登录 token 反查。
 * 未登录用户返回基于热度与新鲜度的冷启动推荐，保证首页永远有内容。</p>
 */
@RestController
@RequestMapping("/recommend")
public class RecommendController {

    @Autowired
    RecommendService recommendService;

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
}
