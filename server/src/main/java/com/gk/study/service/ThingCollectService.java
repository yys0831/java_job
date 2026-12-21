package com.gk.study.service;


import com.gk.study.entity.ThingCollect;

import java.util.List;
import java.util.Map;

public interface ThingCollectService {
    List<Map> getThingCollectList(String userId);
    void createThingCollect(ThingCollect thingCollect);
    void deleteThingCollect(String id);
    ThingCollect getThingCollect(String userId, String thingId);

    /**
     * 按主键取收藏记录。
     * <p>取消收藏时要用它反查这条记录属于谁、收藏的是哪个岗位，
     * 才能做归属校验并把对应岗位的收藏数减回去。</p>
     */
    ThingCollect getThingCollectById(String id);
}
