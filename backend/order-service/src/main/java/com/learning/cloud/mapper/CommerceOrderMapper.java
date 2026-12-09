package com.learning.cloud.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.learning.cloud.entity.CommerceOrder;
import com.learning.cloud.entity.CommerceOrderItem;
import com.learning.cloud.entity.OrderOutbox;
import java.time.LocalDateTime;
import java.util.List;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

@Mapper
public interface CommerceOrderMapper extends BaseMapper<CommerceOrder> {
  @Select("SELECT id,order_no AS orderNo,username,idempotency_key AS idempotencyKey,request_hash AS requestHash,"
      + "total_amount AS totalAmount,status,payment_deadline AS paymentDeadline,payment_request_key AS paymentRequestKey,created_at AS createdAt,updated_at AS updatedAt "
      + "FROM commerce_order WHERE username=#{username} AND idempotency_key=#{key}")
  CommerceOrder findByIdempotency(@Param("username") String username, @Param("key") String key);

  @Select("SELECT id,order_no AS orderNo,username,idempotency_key AS idempotencyKey,request_hash AS requestHash,"
      + "total_amount AS totalAmount,status,payment_deadline AS paymentDeadline,payment_request_key AS paymentRequestKey,created_at AS createdAt,updated_at AS updatedAt "
      + "FROM commerce_order WHERE order_no=#{orderNo}")
  CommerceOrder findByOrderNo(@Param("orderNo") String orderNo);

  @Select("SELECT id,order_no AS orderNo,username,idempotency_key AS idempotencyKey,request_hash AS requestHash,"
      + "total_amount AS totalAmount,status,payment_deadline AS paymentDeadline,payment_request_key AS paymentRequestKey,created_at AS createdAt,updated_at AS updatedAt "
      + "FROM commerce_order WHERE username=#{username} AND payment_request_key=#{key}")
  CommerceOrder findByPaymentKey(@Param("username") String username, @Param("key") String key);

  @Select("SELECT id,order_no AS orderNo,username,idempotency_key AS idempotencyKey,request_hash AS requestHash,"
      + "total_amount AS totalAmount,status,payment_deadline AS paymentDeadline,payment_request_key AS paymentRequestKey,created_at AS createdAt,updated_at AS updatedAt "
      + "FROM commerce_order WHERE username=#{username} ORDER BY created_at DESC,id DESC LIMIT 50")
  List<CommerceOrder> findRecent(@Param("username") String username);

  @Select("SELECT o.id,o.order_no AS orderNo,o.username,o.idempotency_key AS idempotencyKey,o.request_hash AS requestHash,"
      + "o.total_amount AS totalAmount,o.status,o.payment_deadline AS paymentDeadline,o.payment_request_key AS paymentRequestKey,"
      + "o.created_at AS createdAt,o.updated_at AS updatedAt FROM commerce_active_checkout active "
      + "JOIN commerce_order o ON o.order_no=active.order_no WHERE active.username=#{username}")
  CommerceOrder findActiveCheckout(@Param("username") String username);

  @Insert("INSERT INTO commerce_active_checkout(username,order_no) VALUES(#{username},#{orderNo})")
  int claimActiveCheckout(@Param("username") String username, @Param("orderNo") String orderNo);

  @org.apache.ibatis.annotations.Delete("DELETE FROM commerce_active_checkout WHERE username=#{username} AND order_no=#{orderNo}")
  int releaseActiveCheckout(@Param("username") String username, @Param("orderNo") String orderNo);

  @Select("SELECT id,order_no AS orderNo,product_id AS productId,sku_snapshot AS skuSnapshot,"
      + "name_snapshot AS nameSnapshot,price_snapshot AS priceSnapshot,price_version AS priceVersion,"
      + "quantity,cart_line_token AS cartLineToken,line_amount AS lineAmount FROM commerce_order_item WHERE order_no=#{orderNo} ORDER BY id")
  List<CommerceOrderItem> findItems(@Param("orderNo") String orderNo);

  @Insert("INSERT INTO commerce_order_item(order_no,product_id,sku_snapshot,name_snapshot,price_snapshot,price_version,quantity,cart_line_token,line_amount) "
      + "VALUES(#{orderNo},#{productId},#{sku},#{name},#{price},#{priceVersion},#{quantity},#{cartLineToken},#{lineAmount})")
  int insertItem(@Param("orderNo") String orderNo, @Param("productId") long productId,
      @Param("sku") String sku, @Param("name") String name, @Param("price") java.math.BigDecimal price,
      @Param("priceVersion") long priceVersion, @Param("quantity") int quantity,
      @Param("cartLineToken") String cartLineToken,
      @Param("lineAmount") java.math.BigDecimal lineAmount);

  @Insert("INSERT INTO commerce_order_state_history(order_no,from_status,to_status,reason) VALUES(#{orderNo},#{from},#{to},#{reason})")
  int insertHistory(@Param("orderNo") String orderNo, @Param("from") String from,
      @Param("to") String to, @Param("reason") String reason);

  @Insert("INSERT IGNORE INTO commerce_order_processed_event(event_id) VALUES(#{eventId})")
  int markProcessed(@Param("eventId") String eventId);

  @Insert("INSERT INTO commerce_order_outbox(event_id,event_type,aggregate_id,payload,status) "
      + "VALUES(#{eventId},#{eventType},#{aggregateId},CAST(#{payload} AS JSON),'PENDING')")
  int insertOutbox(@Param("eventId") String eventId, @Param("eventType") String eventType,
      @Param("aggregateId") String aggregateId, @Param("payload") String payload);

  @Select("SELECT id,event_id AS eventId,event_type AS eventType,aggregate_id AS aggregateId,payload,status,attempts "
      + "FROM commerce_order_outbox WHERE (status='PENDING' AND next_attempt_at<=CURRENT_TIMESTAMP) "
      + "OR (status='CLAIMED' AND locked_until<CURRENT_TIMESTAMP) "
      + "ORDER BY id LIMIT 30")
  List<OrderOutbox> pendingOutbox();

  @Update("UPDATE commerce_order_outbox SET status='CLAIMED',locked_until=DATE_ADD(CURRENT_TIMESTAMP,INTERVAL 30 SECOND) "
      + "WHERE id=#{id} AND ((status='PENDING' AND next_attempt_at<=CURRENT_TIMESTAMP) "
      + "OR (status='CLAIMED' AND locked_until<CURRENT_TIMESTAMP))")
  int claimOutbox(@Param("id") long id);

  @Update("UPDATE commerce_order_outbox SET status='PUBLISHED',locked_until=NULL,last_error=NULL WHERE id=#{id}")
  int markPublished(@Param("id") long id);

  @Update("UPDATE commerce_order_outbox SET status='PENDING',attempts=attempts+1,locked_until=NULL,last_error=#{error},"
      + "next_attempt_at=TIMESTAMPADD(SECOND,LEAST(POW(2,attempts),300),CURRENT_TIMESTAMP) WHERE id=#{id}")
  int markRetry(@Param("id") long id, @Param("error") String error);

  @Select("SELECT order_no FROM commerce_order WHERE status='PENDING_PAYMENT' AND payment_deadline <= #{now} ORDER BY payment_deadline LIMIT 100")
  List<String> expiredOrderNos(@Param("now") LocalDateTime now);

  @Update("UPDATE commerce_order SET status=#{to},payment_deadline=#{deadline},updated_at=CURRENT_TIMESTAMP "
      + "WHERE order_no=#{orderNo} AND status=#{from}")
  int transition(@Param("orderNo") String orderNo, @Param("from") String from,
      @Param("to") String to, @Param("deadline") LocalDateTime deadline);

  @Update("UPDATE commerce_order SET status='PAYMENT_PROCESSING',payment_request_key=#{key},updated_at=CURRENT_TIMESTAMP "
      + "WHERE order_no=#{orderNo} AND status='PENDING_PAYMENT'")
  int beginPayment(@Param("orderNo") String orderNo, @Param("key") String key);
}
