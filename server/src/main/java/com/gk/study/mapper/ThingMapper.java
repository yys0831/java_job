package com.gk.study.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.gk.study.entity.Thing;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Update;

/**
 * 岗位表 Mapper。
 *
 * <p><b>为什么计数要用 SQL 自增，而不是"查出来 +1 再存回去"？</b></p>
 * 原来的写法是：</p>
 * <pre>
 *   Thing thing = mapper.selectById(id);              // 读出 pv=100, collect=3
 *   thing.setCollectCount(collect + 1);
 *   mapper.updateById(thing);                          // 整行写回
 * </pre>
 * 这有三个问题：
 * <ol>
 *   <li><b>并发丢计数</b>：两个请求同时读到 3，各自算出 4 再写回，实际只 +1 而不是 +2；</li>
 *   <li><b>覆盖无关字段</b>：updateById 会把读到的整行写回去，如果这期间另一个请求把
 *       pv 从 100 改成了 101，本次写回会把它<b>压回 100</b> —— 浏览量被收藏操作"吃掉"；</li>
 *   <li><b>空值直接炸</b>：wish_count 为 NULL 时 {@code Integer.parseInt(null)}
 *       抛 NumberFormatException，接口 500。</li>
 * </ol>
 * 改成 {@code set x = x + 1} 形式的原子自增后，这三类问题一次性消失，
 * 且把运算下推到数据库，少一次往返。</p>
 *
 * <p>用 {@code cast(... as signed)} + {@code ifnull} 是因为历史数据的这几列是
 * varchar（见 sql/03_security_and_data_fix.sql 里的类型修正），改类型前后本 SQL 都成立。</p>
 */
@Mapper
public interface ThingMapper extends BaseMapper<Thing> {

    /** 浏览量 +1 */
    @Update("update b_thing set pv = ifnull(cast(pv as signed), 0) + 1 where id = #{id}")
    int increasePv(@Param("id") Long id);

    /**
     * 收藏数增量。delta 可为负（取消收藏）。
     * 外层 greatest(...,0) 保证计数不会被减成负数。
     */
    @Update("update b_thing set collect_count = greatest(ifnull(cast(collect_count as signed), 0) + #{delta}, 0) "
            + "where id = #{id}")
    int addCollectCount(@Param("id") Long id, @Param("delta") int delta);

    /** 心愿单数增量 */
    @Update("update b_thing set wish_count = greatest(ifnull(cast(wish_count as signed), 0) + #{delta}, 0) "
            + "where id = #{id}")
    int addWishCount(@Param("id") Long id, @Param("delta") int delta);
}
