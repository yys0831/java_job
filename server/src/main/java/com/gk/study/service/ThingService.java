package com.gk.study.service;


import com.gk.study.entity.Thing;

import java.util.List;

public interface ThingService {
    List<Thing> getThingList(String keyword, String sort, String c, String tag);

    /**
     * 基于个性化推荐的岗位列表（sort=recommend 时走本方法）
     * <p>先由推荐服务按「CB + CF + 热度」三路融合打分排序，
     * 再按关键词 / 类别 / 标签做业务筛选。</p>
     */
    List<Thing> getRecommendThingList(String userId, String keyword, String c, String tag);

    void createThing(Thing thing);
    void deleteThing(String id);

    void updateThing(Thing thing);

    Thing getThingById(String id);

    /** 心愿单数 +1 */
    void addWishCount(String thingId);

    /** 心愿单数 -1（取消时调用，原实现漏了这步，导致计数只增不减） */
    void reduceWishCount(String thingId);

    /** 收藏数 +1 */
    void addCollectCount(String thingId);

    /** 收藏数 -1 */
    void reduceCollectCount(String thingId);

    /**
     * 浏览量 +1。
     * <p>原项目从头到尾没有任何地方累加 pv，新发布的岗位浏览量永远是 0，
     * 于是"最热排序"与推荐算法里的热度因子用的全是种子数据里的静态值。</p>
     */
    void increasePv(String thingId);

    List<Thing> getUserThing(String userId);

    /** 管理员审核岗位：只更新审核状态，不触碰标签与其它字段 */
    void auditThing(String id, String auditStatus);
}
