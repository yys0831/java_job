package com.gk.study.service;


import com.gk.study.entity.ThingWish;

import java.util.List;
import java.util.Map;

public interface ThingWishService {
    List<Map> getThingWishList(String userId);
    void createThingWish(ThingWish thingWish);
    void deleteThingWish(String id);

    ThingWish getThingWish(String userId, String thingId);

    /** 按主键取心愿记录，用于取消心愿时的归属校验与计数回退 */
    ThingWish getThingWishById(String id);
}
