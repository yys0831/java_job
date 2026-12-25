package com.gk.study.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.UpdateWrapper;
import com.baomidou.mybatisplus.core.toolkit.StringUtils;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.gk.study.entity.Company;
import com.gk.study.entity.Tag;
import com.gk.study.entity.Thing;
import com.gk.study.entity.ThingTag;
import com.gk.study.mapper.CompanyMapper;
import com.gk.study.mapper.TagMapper;
import com.gk.study.mapper.ThingMapper;
import com.gk.study.mapper.ThingTagMapper;
import com.gk.study.service.RecommendService;
import com.gk.study.service.ThingService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

@Service
public class ThingServiceImpl extends ServiceImpl<ThingMapper, Thing> implements ThingService {

    private static final Logger logger = LoggerFactory.getLogger(ThingServiceImpl.class);

    @Autowired
    ThingMapper mapper;

    @Autowired
    ThingTagMapper thingTagMapper;

    @Autowired
    TagMapper tagMapper;

    @Autowired
    CompanyMapper companyMapper;

    @Autowired
    RecommendService recommendService;

    @Override
    public List<Thing> getThingList(String keyword, String sort, String c, String tag) {
        QueryWrapper<Thing> queryWrapper = new QueryWrapper<>();

        // 搜索职位名称、描述、企业名称和技能标签，和前台搜索提示保持一致。
        if (StringUtils.isNotBlank(keyword)) {
            String searchKeyword = keyword.trim();
            List<Long> matchedCompanyIds = companyMapper.selectList(
                            new QueryWrapper<Company>().like("title", searchKeyword))
                    .stream()
                    .map(Company::getId)
                    .filter(Objects::nonNull)
                    .collect(Collectors.toList());

            List<Long> matchedTagIds = tagMapper.selectList(
                            new QueryWrapper<Tag>().like("title", searchKeyword))
                    .stream()
                    .map(Tag::getId)
                    .filter(Objects::nonNull)
                    .collect(Collectors.toList());
            List<Long> matchedThingIds = matchedTagIds.isEmpty()
                    ? Collections.emptyList()
                    : thingTagMapper.selectList(new QueryWrapper<ThingTag>().in("tag_id", matchedTagIds))
                            .stream()
                            .map(ThingTag::getThingId)
                            .filter(Objects::nonNull)
                            .distinct()
                            .collect(Collectors.toList());

            queryWrapper.and(matches -> {
                matches.like("title", searchKeyword)
                        .or()
                        .like("description", searchKeyword);
                if (!matchedCompanyIds.isEmpty()) {
                    matches.or().in("company_id", matchedCompanyIds);
                }
                if (!matchedThingIds.isEmpty()) {
                    matches.or().in("id", matchedThingIds);
                }
            });
        }

        // 排序
        if (StringUtils.isNotBlank(sort)) {
            if (sort.equals("recent")) {
                queryWrapper.orderBy(true, false, "create_time");
            } else if (sort.equals("hot") || sort.equals("recommend")) {
                queryWrapper.orderBy(true, false, "pv");
            }
        }else {
            queryWrapper.orderBy(true, false, "create_time");
        }

        // 根据分类筛选
        if (StringUtils.isNotBlank(c) && !c.equals("-1")) {
            queryWrapper.eq(true, "classification_id", c);
        }

        List<Thing> things = mapper.selectList(queryWrapper);

        // tag筛选
        if (StringUtils.isNotBlank(tag)) {
            List<Thing> tThings = new ArrayList<>();
            QueryWrapper<ThingTag> thingTagQueryWrapper = new QueryWrapper<>();
            thingTagQueryWrapper.eq("tag_id", tag);
            List<ThingTag> thingTagList = thingTagMapper.selectList(thingTagQueryWrapper);
            for (Thing thing : things) {
                for (ThingTag thingTag : thingTagList) {
                    if (thing.getId().equals(thingTag.getThingId())) {
                        tThings.add(thing);
                    }
                }
            }
            things.clear();
            things.addAll(tThings);
        }

        // 附加标签名与企业名称
        decorate(things);
        return things;
    }

    @Override
    public List<Thing> getRecommendThingList(String userId, String keyword, String c, String tag) {
        // 推荐服务按「CB + CF + 热度」三路融合给出全量打分结果
        List<Thing> scored = recommendService.recommendForUser(userId, 500);

        Long tagId = null;
        if (StringUtils.isNotBlank(tag)) {
            try {
                tagId = Long.parseLong(tag.trim());
            } catch (NumberFormatException ignored) {
                // 非法的标签参数直接忽略
            }
        }

        List<Thing> result = new ArrayList<>();
        for (Thing t : scored) {
            // 关键词：标题或岗位描述命中
            if (StringUtils.isNotBlank(keyword)) {
                String title = t.getTitle() == null ? "" : t.getTitle();
                String desc = t.getDescription() == null ? "" : t.getDescription();
                if (!title.contains(keyword) && !desc.contains(keyword)) {
                    continue;
                }
            }
            // 岗位类别
            if (StringUtils.isNotBlank(c) && !"-1".equals(c)
                    && !c.equals(String.valueOf(t.getClassificationId()))) {
                continue;
            }
            // 技能标签
            if (tagId != null && (t.getTags() == null || !t.getTags().contains(tagId))) {
                continue;
            }
            result.add(t);
        }
        return result;
    }

    /**
     * 为岗位补充标签ID、标签名称与企业名称。
     * 批量查询，避免列表页逐条查库造成的 N+1 问题。
     */
    private void decorate(List<Thing> things) {
        if (things == null || things.isEmpty()) {
            return;
        }
        List<Long> thingIds = things.stream().map(Thing::getId)
                .filter(Objects::nonNull).collect(Collectors.toList());
        if (thingIds.isEmpty()) {
            return;
        }

        // 岗位 -> 标签 关联
        List<ThingTag> rels = thingTagMapper.selectList(
                new QueryWrapper<ThingTag>().in("thing_id", thingIds));
        Map<Long, List<Long>> thingTagMap = new HashMap<>();
        for (ThingTag rel : rels) {
            thingTagMap.computeIfAbsent(rel.getThingId(), k -> new ArrayList<>()).add(rel.getTagId());
        }

        // 标签ID -> 标签名
        Set<Long> tagIds = rels.stream().map(ThingTag::getTagId).collect(Collectors.toSet());
        Map<Long, String> tagNames = new HashMap<>();
        if (!tagIds.isEmpty()) {
            for (Tag t : tagMapper.selectList(new QueryWrapper<Tag>().in("id", tagIds))) {
                tagNames.put(t.getId(), t.getTitle());
            }
        }

        // 企业ID -> 企业名
        Set<Long> companyIds = things.stream()
                .map(Thing::getCompanyId)
                .filter(StringUtils::isNotBlank)
                .map(s -> {
                    try {
                        return Long.parseLong(s.trim());
                    } catch (NumberFormatException e) {
                        return null;
                    }
                })
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());
        Map<Long, String> companyNames = new HashMap<>();
        if (!companyIds.isEmpty()) {
            for (Company company : companyMapper.selectList(new QueryWrapper<Company>().in("id", companyIds))) {
                companyNames.put(company.getId(), company.getTitle());
            }
        }

        for (Thing thing : things) {
            List<Long> tids = thingTagMap.getOrDefault(thing.getId(), new ArrayList<>());
            thing.setTags(tids);
            thing.setTagTitles(tids.stream().map(tagNames::get)
                    .filter(Objects::nonNull).collect(Collectors.toList()));
            if (StringUtils.isNotBlank(thing.getCompanyId())) {
                try {
                    thing.setCompanyTitle(companyNames.get(Long.parseLong(thing.getCompanyId().trim())));
                } catch (NumberFormatException ignored) {
                    // 企业ID 非数字时跳过
                }
            }
        }
    }

    @Override
    public void createThing(Thing thing) {
        thing.setCreateTime(String.valueOf(System.currentTimeMillis()));

        if (thing.getPv() == null) {
            thing.setPv("0");
        }

        if (thing.getWishCount() == null) {
            thing.setWishCount("0");
        }
        if (thing.getCollectCount() == null) {
            thing.setCollectCount("0");
        }
        if (thing.getRecommendCount() == null) {
            thing.setRecommendCount("0");
        }
        if (StringUtils.isBlank(thing.getStatus())) {
            // 新岗位默认上架，避免表单未传状态时创建后无法被公开列表看到。
            thing.setStatus("1");
        }
        mapper.insert(thing);
        // 更新tag
        setThingTags(thing);
    }

    @Override
    public void deleteThing(String id) {
        mapper.deleteById(id);
    }

    @Override
    public void updateThing(Thing thing) {

        // 更新tag
        setThingTags(thing);

        mapper.updateById(thing);
    }

    @Override
    public Thing getThingById(String id) {
        Thing thing = mapper.selectById(id);
        if (thing != null) {
            decorate(Collections.singletonList(thing));
        }
        return thing;
    }

    // 心愿数加1
    /**
     * 心愿单数 +1。
     * <p>改造前是"selectById → 字符串 +1 → updateById 整行写回"，
     * 存在并发丢计数、覆盖 pv 字段、计数列为 NULL 时抛 NumberFormatException
     * 三个问题（详见 {@link ThingMapper} 的注释）。现在下推为一条原子 UPDATE。</p>
     */
    @Override
    public void addWishCount(String thingId) {
        changeWishCount(thingId, 1);
    }

    @Override
    public void reduceWishCount(String thingId) {
        changeWishCount(thingId, -1);
    }

    // 收藏数加1
    @Override
    public void addCollectCount(String thingId) {
        changeCollectCount(thingId, 1);
    }

    @Override
    public void reduceCollectCount(String thingId) {
        changeCollectCount(thingId, -1);
    }

    @Override
    public void increasePv(String thingId) {
        Long id = parseId(thingId);
        if (id == null) {
            return;
        }
        try {
            mapper.increasePv(id);
        } catch (Exception e) {
            // 统计类数据失败不该影响主流程（岗位详情仍要正常展示）
            logger.warn("浏览量累加失败 thingId={}：{}", thingId, e.getMessage());
        }
    }

    private void changeWishCount(String thingId, int delta) {
        Long id = parseId(thingId);
        if (id == null) {
            return;
        }
        try {
            mapper.addWishCount(id, delta);
        } catch (Exception e) {
            logger.warn("心愿单计数更新失败 thingId={} delta={}：{}", thingId, delta, e.getMessage());
        }
    }

    private void changeCollectCount(String thingId, int delta) {
        Long id = parseId(thingId);
        if (id == null) {
            return;
        }
        try {
            mapper.addCollectCount(id, delta);
        } catch (Exception e) {
            logger.warn("收藏计数更新失败 thingId={} delta={}：{}", thingId, delta, e.getMessage());
        }
    }

    /** thingId 由前端传入，可能是空串或非法值；这里解析失败返回 null 而不是抛异常 */
    private Long parseId(String thingId) {
        if (thingId == null || thingId.trim().isEmpty()) {
            return null;
        }
        try {
            return Long.parseLong(thingId.trim());
        } catch (NumberFormatException e) {
            logger.warn("非法的 thingId：{}", thingId);
            return null;
        }
    }

    @Override
    public List<Thing> getUserThing(String userId) {
        QueryWrapper<Thing> queryWrapper = new QueryWrapper<>();
        queryWrapper.eq("user_id", userId);
        List<Thing> things = mapper.selectList(queryWrapper);
        decorate(things);
        return things;
    }

    @Override
    public void auditThing(String id, String auditStatus) {
        mapper.update(null, new UpdateWrapper<Thing>()
                .eq("id", id)
                .set("audit_status", auditStatus));
    }

    public void setThingTags(Thing thing) {
        // 删除tag
        Map<String, Object> map = new HashMap<>();
        map.put("thing_id", thing.getId());
        thingTagMapper.deleteByMap(map);
        // 新增tag
        if (thing.getTags() != null) {
            for (Long tag : thing.getTags()) {
                ThingTag thingTag = new ThingTag();
                thingTag.setThingId(thing.getId());
                thingTag.setTagId(tag);
                thingTagMapper.insert(thingTag);
            }
        }
    }

}
