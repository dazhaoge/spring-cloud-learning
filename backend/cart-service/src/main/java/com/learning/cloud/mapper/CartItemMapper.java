package com.learning.cloud.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.learning.cloud.entity.CartItem;
import java.util.List;
import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;
import org.apache.ibatis.annotations.Insert;

@Mapper
public interface CartItemMapper extends BaseMapper<CartItem> {
  @Insert("INSERT IGNORE INTO cart_processed_event(event_id) VALUES(#{eventId})")
  int markEventProcessed(@Param("eventId") String eventId);
  /** 唯一键保证并发加购汇总到同一行，避免先查后插造成重复购物车项。 */
  @Insert("INSERT INTO cart_item(username, product_id, quantity, line_token) VALUES(#{username}, #{productId}, #{quantity}, UUID()) "
      + "ON DUPLICATE KEY UPDATE quantity = LEAST(quantity + VALUES(quantity), 99), line_token=UUID(), updated_at = CURRENT_TIMESTAMP")
  int addQuantity(@Param("username") String username, @Param("productId") long productId,
      @Param("quantity") int quantity);

  @Select("SELECT id, username, product_id AS productId, quantity, line_token AS lineToken, created_at AS createdAt, updated_at AS updatedAt "
      + "FROM cart_item WHERE username = #{username} ORDER BY id")
  List<CartItem> findByUsername(@Param("username") String username);

  @Update("UPDATE cart_item SET quantity = #{quantity}, line_token=UUID(), updated_at = CURRENT_TIMESTAMP "
      + "WHERE username = #{username} AND product_id = #{productId}")
  int updateQuantity(@Param("username") String username, @Param("productId") long productId,
      @Param("quantity") int quantity);

  @Delete("DELETE FROM cart_item WHERE username = #{username} AND product_id = #{productId}")
  int remove(@Param("username") String username, @Param("productId") long productId);

  @Delete("DELETE FROM cart_item WHERE username=#{username} AND product_id=#{productId} AND line_token=#{lineToken}")
  int removeIfUnchanged(@Param("username") String username, @Param("productId") long productId,
      @Param("lineToken") String lineToken);

  @Delete("DELETE FROM cart_item WHERE username = #{username}")
  int clear(@Param("username") String username);
}
