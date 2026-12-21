package com.gk.study.controller;

import com.gk.study.common.APIResponse;
import com.gk.study.common.ResponeCode;
import com.gk.study.entity.ThingWish;
import com.gk.study.permission.Access;
import com.gk.study.permission.AccessLevel;
import com.gk.study.security.AuthContext;
import com.gk.study.service.ThingService;
import com.gk.study.service.ThingWishService;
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
 * 岗位心愿单。
 *
 * <p>与 {@code ThingCollectController} 同样的问题与修法：取消时补上计数回退、
 * 校验记录归属、userId 以登录态为准（这三个都是原始代码里缺失的）。</p>
 */
@RestController
@RequestMapping("/thingWish")
public class ThingWishController {

    private final static Logger logger = LoggerFactory.getLogger(ThingWishController.class);

    @Autowired
    ThingWishService thingWishService;

    @Autowired
    ThingService thingService;

    @Access(level = AccessLevel.LOGIN)
    @RequestMapping(value = "/wish", method = RequestMethod.POST)
    @Transactional
    public APIResponse wish(ThingWish thingWish) throws IOException {
        thingWish.setUserId(AuthContext.userId());
        if (StringUtils.isEmpty(thingWish.getThingId())) {
            logger.warn("加入心愿单被拒：缺少岗位标识 userId={}", thingWish.getUserId());
            return new APIResponse(ResponeCode.FAIL, "缺少岗位标识");
        }
        com.gk.study.entity.Thing thing = thingService.getThingById(thingWish.getThingId().trim());
        if (thing == null || !"1".equals(thing.getStatus())) {
            return new APIResponse(ResponeCode.FAIL, "岗位不存在或已下架");
        }
        thingWish.setThingId(thingWish.getThingId().trim());
        if (thingWishService.getThingWish(thingWish.getUserId(), thingWish.getThingId()) != null) {
            logger.debug("重复加入心愿单已忽略 userId={} thingId={}",
                    thingWish.getUserId(), thingWish.getThingId());
            return new APIResponse(ResponeCode.SUCCESS, "您已添加过了");
        }
        thingWishService.createThingWish(thingWish);
        thingService.addWishCount(thingWish.getThingId());
        logger.info("加入心愿单成功 userId={} thingId={}", thingWish.getUserId(), thingWish.getThingId());
        return new APIResponse(ResponeCode.SUCCESS, "添加成功");
    }

    @Access(level = AccessLevel.LOGIN)
    @RequestMapping(value = "/unWish", method = RequestMethod.POST)
    @Transactional
    public APIResponse unWish(@RequestParam(required = false) String id,
                              @RequestParam(required = false) String thingId) throws IOException {
        // 详情页按岗位取消时直接按当前登录用户查记录；旧版个人中心仍可按记录 id 调用。
        ThingWish record = !StringUtils.isEmpty(thingId)
                ? thingWishService.getThingWish(AuthContext.userId(), thingId.trim())
                : thingWishService.getThingWishById(id);
        if (record == null) {
            return new APIResponse(ResponeCode.SUCCESS, "该记录已不存在");
        }
        if (!AuthContext.userId().equals(record.getUserId()) && !AuthContext.isAdminLevel()) {
            logger.warn("越权取消心愿 userId={} targetRecord={}", AuthContext.userId(), id);
            return new APIResponse(ResponeCode.FAIL, "只能取消自己的心愿单");
        }
        thingWishService.deleteThingWish(String.valueOf(record.getId()));
        thingService.reduceWishCount(record.getThingId());
        logger.info("取消心愿单 userId={} thingId={} recordId={}",
                AuthContext.userId(), record.getThingId(), record.getId());
        return new APIResponse(ResponeCode.SUCCESS, "取消成功");
    }

    @Access(level = AccessLevel.LOGIN)
    @RequestMapping(value = "/getUserWishList", method = RequestMethod.GET)
    @Transactional
    public APIResponse getUserWishList(String userId) throws IOException {
        String targetUserId = AuthContext.isAdminLevel() && !StringUtils.isEmpty(userId)
                ? userId : AuthContext.userId();
        List<Map> lists = thingWishService.getThingWishList(targetUserId);
        return new APIResponse(ResponeCode.SUCCESS, "获取成功", lists);
    }
}
