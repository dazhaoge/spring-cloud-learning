package com.learning.cloud.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.learning.cloud.entity.InventoryStock;
import com.learning.cloud.entity.InventoryReservation;
import com.learning.cloud.entity.InventoryOutbox;
import java.util.List;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

@Mapper
public interface InventoryMapper extends BaseMapper<InventoryStock> {
  @Insert("INSERT IGNORE INTO inventory_stock(product_id,total_stock,available_stock,reserved_stock,sold_stock) "
      + "VALUES(#{productId},#{initialStock},#{initialStock},0,0)")
  int initialize(@Param("productId") long productId, @Param("initialStock") int initialStock);

  @Select("SELECT EXISTS(SELECT 1 FROM inventory_stock WHERE product_id=#{productId})")
  boolean exists(@Param("productId") long productId);

  @Select("SELECT product_id AS productId,total_stock AS totalStock,available_stock AS availableStock,"
      + "reserved_stock AS reservedStock,sold_stock AS soldStock,version FROM inventory_stock "
      + "WHERE product_id=#{productId} FOR UPDATE")
  InventoryStock lockStock(@Param("productId") long productId);

  @Select("SELECT product_id AS productId,total_stock AS total,available_stock AS available,"
      + "reserved_stock AS reserved,sold_stock AS sold,version FROM inventory_stock ORDER BY product_id")
  List<com.learning.cloud.dto.InventoryCommands.Stock> allStocks();

  @Update("UPDATE inventory_stock SET available_stock=available_stock-#{quantity}, "
      + "reserved_stock=reserved_stock+#{quantity}, version=version+1 "
      + "WHERE product_id=#{productId} AND available_stock >= #{quantity}")
  int reserve(@Param("productId") long productId, @Param("quantity") int quantity);

  @Update("UPDATE inventory_stock SET available_stock=available_stock+#{quantity}, "
      + "reserved_stock=reserved_stock-#{quantity}, version=version+1 "
      + "WHERE product_id=#{productId} AND reserved_stock >= #{quantity}")
  int release(@Param("productId") long productId, @Param("quantity") int quantity);

  @Update("UPDATE inventory_stock SET reserved_stock=reserved_stock-#{quantity}, "
      + "sold_stock=sold_stock+#{quantity}, version=version+1 "
      + "WHERE product_id=#{productId} AND reserved_stock >= #{quantity}")
  int commit(@Param("productId") long productId, @Param("quantity") int quantity);

  @Insert("INSERT INTO inventory_reservation(order_no,product_id,quantity,status) "
      + "VALUES(#{orderNo},#{productId},#{quantity},'RESERVED')")
  int insertReservation(@Param("orderNo") String orderNo, @Param("productId") long productId,
      @Param("quantity") int quantity);

  @Select("SELECT product_id AS productId,quantity,status FROM inventory_reservation "
      + "WHERE order_no=#{orderNo} ORDER BY product_id FOR UPDATE")
  List<InventoryReservation> reservations(@Param("orderNo") String orderNo);

  @Update("UPDATE inventory_reservation SET status=#{status},updated_at=CURRENT_TIMESTAMP "
      + "WHERE order_no=#{orderNo} AND product_id=#{productId} AND status='RESERVED'")
  int finishReservation(@Param("orderNo") String orderNo, @Param("productId") long productId,
      @Param("status") String status);

  @Insert("INSERT IGNORE INTO inventory_processed_event(event_id) VALUES(#{eventId})")
  int markProcessed(@Param("eventId") String eventId);

  @Insert("INSERT INTO inventory_outbox(event_id,event_type,aggregate_id,payload,status) "
      + "VALUES(#{eventId},#{eventType},#{aggregateId},CAST(#{payload} AS JSON),'PENDING')")
  int insertOutbox(@Param("eventId") String eventId, @Param("eventType") String eventType,
      @Param("aggregateId") String aggregateId, @Param("payload") String payload);

  @Select("SELECT id,event_id AS eventId,event_type AS eventType,aggregate_id AS aggregateId,payload,"
      + "status,attempts,locked_until AS lockedUntil FROM inventory_outbox "
      + "WHERE (status='PENDING' AND next_attempt_at <= CURRENT_TIMESTAMP) OR (status='CLAIMED' AND locked_until < CURRENT_TIMESTAMP) ORDER BY id LIMIT 30")
  List<InventoryOutbox> pendingOutbox();

  @Update("UPDATE inventory_outbox SET status='CLAIMED',locked_until=DATE_ADD(CURRENT_TIMESTAMP,INTERVAL 30 SECOND) "
      + "WHERE id=#{id} AND ((status='PENDING' AND next_attempt_at <= CURRENT_TIMESTAMP) OR (status='CLAIMED' AND locked_until < CURRENT_TIMESTAMP))")
  int claimOutbox(@Param("id") long id);

  @Update("UPDATE inventory_outbox SET status='PUBLISHED',locked_until=NULL,last_error=NULL WHERE id=#{id}")
  int markPublished(@Param("id") long id);

  @Update("UPDATE inventory_outbox SET status='PENDING',attempts=attempts+1,locked_until=NULL,last_error=#{error},"
      + "next_attempt_at=TIMESTAMPADD(SECOND,LEAST(POW(2,attempts),300),CURRENT_TIMESTAMP) WHERE id=#{id}")
  int markRetry(@Param("id") long id, @Param("error") String error);
}
