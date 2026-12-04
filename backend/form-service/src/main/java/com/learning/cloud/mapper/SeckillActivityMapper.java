package com.learning.cloud.mapper;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

/** 活动库存的唯一权威账本；条件更新可避免数据库层面的超卖。 */
@Mapper
public interface SeckillActivityMapper {
  @Select("SELECT stock FROM seckill_activity WHERE id = #{activityId}")
  Long findStock(@Param("activityId") long activityId);

  @Update("UPDATE seckill_activity SET stock = stock - 1 WHERE id = #{activityId} AND stock > 0")
  int decrementStockIfAvailable(@Param("activityId") long activityId);
}
