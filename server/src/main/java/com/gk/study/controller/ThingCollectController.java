package com.gk.study.controller;

import com.gk.study.common.APIResponse;
import com.gk.study.common.ResponeCode;
import com.gk.study.entity.ThingCollect;
import com.gk.study.permission.Access;
import com.gk.study.permission.AccessLevel;
import com.gk.study.security.AuthContext;
import com.gk.study.service.ThingCollectService;
import com.gk.study.service.ThingService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestMethod;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.io.IOException;
import java.util.List;
import java.util.Map;

/**
 * 岗位收藏。
 *
 * <p><b>本次修掉的问题：</b></p>
 * <ol>
 *   <li><b>取消收藏不减计数</b>：原来只有 {@code addCollectCount}，没有反向操作，
 *       删掉收藏记录后岗位卡片上的"收藏数"仍然挂着，时间越久偏差越大。</li>
 *   <li><b>水平越权</b>：{@code unCollect(id)} 只要传入收藏记录主键就能删除，
 *       不校验这条记录属不属于当前登录用户 —— 遍历 id 就能清空别人的收藏夹。
 *       现在会先查记录、比对 userId。</li>
 *   <li><b>可以替别人收藏</b>：{@code collect} 直接信任表单里的 userId，
 *       伪造 userId 就能污染其他用户的行为数据（会直接影响协同过滤的推荐结果）。
 *       现在 userId 一律以登录态为准。</li>
 * </ol>
 */
@RestController
@RequestMapping("/thingCollect")
public class ThingCollectController {

    private final static Logger logger = LoggerFactory.getLogger(ThingCollectController.class);

    @Autowired
    ThingCollectService thingCollectService;

    @Autowired
    ThingService thingService;

    @Access(level = AccessLevel.LOGIN)
    @RequestMapping(value = "/collect", method = RequestMethod.POST)
    @Transactional
    public APIResponse collect(ThingCollect thingCollect) throws IOException {
        // 行为数据必须归属真实登录用户，否则协同过滤会被伪造行为带偏
        thingCollect.setUserId(AuthContext.userId());
        if (StringUtils.isEmpty(thingCollect.getThingId())) {
            logger.warn("收藏被拒：缺少岗位标识 userId={}", thingCollect.getUserId());
            return new APIResponse(ResponeCode.FAIL, "缺少岗位标识");
        }
        com.gk.study.entity.Thing thing = thingService.getThingById(thingCollect.getThingId().trim());
        if (thing == null || !"1".equals(thing.getStatus())) {
            return new APIResponse(ResponeCode.FAIL, "岗位不存在或已下架");
        }
        thingCollect.setThingId(thingCollect.getThingId().trim());
        if (thingCollectService.getThingCollect(thingCollect.getUserId(), thingCollect.getThingId()) != null) {
            logger.debug("重复收藏已忽略 userId={} thingId={}",
                    thingCollect.getUserId(), thingCollect.getThingId());
            return new APIResponse(ResponeCode.SUCCESS, "您已收藏过了");
        }
        thingCollectService.createThingCollect(thingCollect);
        thingService.addCollectCount(thingCollect.getThingId());
        // 收藏行为会喂给协同过滤（影响推荐结果），成功写入的这一条值得留痕：
        // 推荐结果"不对劲"时，可以从这里回头看行为数据是怎么攒起来的
        logger.info("收藏成功 userId={} thingId={}", thingCollect.getUserId(), thingCollect.getThingId());
        return new APIResponse(ResponeCode.SUCCESS, "收藏成功");
    }

    @Access(level = AccessLevel.LOGIN)
    @RequestMapping(value = "/unCollect", method = RequestMethod.POST)
    @Transactional
    public APIResponse unCollect(@RequestParam(required = false) String id,
                                 @RequestParam(required = false) String thingId) throws IOException {
        // 详情页按岗位取消时只查当前登录用户的记录；兼容旧版按记录 id 移除。
        ThingCollect record = !StringUtils.isEmpty(thingId)
                ? thingCollectService.getThingCollect(AuthContext.userId(), thingId.trim())
                : thingCollectService.getThingCollectById(id);
        if (record == null) {
            return new APIResponse(ResponeCode.SUCCESS, "该收藏记录已不存在");
        }
        // 归属校验：只能取消自己的收藏
        if (!AuthContext.userId().equals(record.getUserId()) && !AuthContext.isAdminLevel()) {
            logger.warn("越权取消收藏 userId={} targetRecord={}", AuthContext.userId(), id);
            return new APIResponse(ResponeCode.FAIL, "只能取消自己的收藏");
        }
        thingCollectService.deleteThingCollect(String.valueOf(record.getId()));
        // 补上原来缺失的反向计数，否则收藏数只增不减
        thingService.reduceCollectCount(record.getThingId());
        logger.info("取消收藏 userId={} thingId={} recordId={}",
                AuthContext.userId(), record.getThingId(), record.getId());
        return new APIResponse(ResponeCode.SUCCESS, "取消收藏成功");
    }

    @Access(level = AccessLevel.LOGIN)
    @RequestMapping(value = "/getUserCollectList", method = RequestMethod.GET)
    @Transactional
    public APIResponse getUserCollectList(String userId) throws IOException {
        // 不信任前端传的 userId，管理级除外，从根本上堵住"查别人收藏夹"
        String targetUserId = AuthContext.isAdminLevel() && !StringUtils.isEmpty(userId)
                ? userId : AuthContext.userId();
        List<Map> lists = thingCollectService.getThingCollectList(targetUserId);
        return new APIResponse(ResponeCode.SUCCESS, "获取成功", lists);
    }
}
