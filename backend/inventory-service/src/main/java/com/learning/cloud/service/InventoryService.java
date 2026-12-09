package com.learning.cloud.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.learning.cloud.dto.InventoryCommands;
import com.learning.cloud.entity.InventoryReservation;
import com.learning.cloud.entity.InventoryStock;
import com.learning.cloud.mapper.InventoryMapper;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class InventoryService {
  private final InventoryMapper mapper;
  private final ObjectMapper json;

  public InventoryService(InventoryMapper mapper, ObjectMapper json) {
    this.mapper = mapper;
    this.json = json;
  }

  public List<InventoryCommands.Stock> stocks() { return mapper.allStocks(); }
  public boolean exists(long productId) { return mapper.exists(productId); }

  public void initialize(InventoryCommands.Initialize request) {
    if (request.initialStock() < 0) throw new IllegalArgumentException("初始库存不能小于 0");
    // INSERT IGNORE 使 Feign 重试安全；重复初始化不会把已经成交的库存重置回初始值。
    mapper.initialize(request.productId(), request.initialStock());
  }

  @Transactional
  public void reserve(InventoryCommands.Reserve command) {
    if (mapper.markProcessed(command.eventId()) == 0) return;
    List<InventoryCommands.Line> lines = normalize(command.items());
    String rejection = null;
    // 所有 SKU 按固定顺序加锁，降低多商品订单之间的死锁概率。
    for (InventoryCommands.Line line : lines) {
      InventoryStock stock = mapper.lockStock(line.productId());
      if (stock == null) { rejection = "商品没有初始化库存：" + line.productId(); break; }
      if (stock.getAvailableStock() < line.quantity()) { rejection = "库存不足：" + line.productId(); break; }
    }
    if (rejection == null) {
      for (InventoryCommands.Line line : lines) {
        if (mapper.reserve(line.productId(), line.quantity()) != 1) {
          throw new IllegalStateException("库存条件更新与锁定读结果不一致");
        }
        mapper.insertReservation(command.orderNo(), line.productId(), line.quantity());
      }
    }
    InventoryCommands.Result result = new InventoryCommands.Result(
        "inventory-result:" + command.orderNo(), command.orderNo(), rejection == null, rejection);
    writeOutbox(result.eventId(), rejection == null ? "inventory.reserved.v1" : "inventory.rejected.v1",
        command.orderNo(), result);
  }

  @Transactional
  public void release(InventoryCommands.OrderAction command) {
    if (mapper.markProcessed(command.eventId()) == 0) return;
    for (InventoryReservation reservation : mapper.reservations(command.orderNo())) {
      if (!"RESERVED".equals(reservation.status())) continue;
      if (mapper.release(reservation.productId(), reservation.quantity()) != 1) {
        throw new IllegalStateException("库存预留记录与库存汇总不一致，需人工核对");
      }
      mapper.finishReservation(command.orderNo(), reservation.productId(), "RELEASED");
    }
  }

  @Transactional
  public void commit(InventoryCommands.OrderAction command) {
    if (mapper.markProcessed(command.eventId()) == 0) return;
    for (InventoryReservation reservation : mapper.reservations(command.orderNo())) {
      if (!"RESERVED".equals(reservation.status())) continue;
      if (mapper.commit(reservation.productId(), reservation.quantity()) != 1) {
        throw new IllegalStateException("库存预留记录与库存汇总不一致，需人工核对");
      }
      mapper.finishReservation(command.orderNo(), reservation.productId(), "COMMITTED");
    }
  }

  private List<InventoryCommands.Line> normalize(List<InventoryCommands.Line> requested) {
    if (requested == null || requested.isEmpty()) throw new IllegalArgumentException("订单没有商品明细");
    var quantities = new java.util.TreeMap<Long, Integer>();
    for (InventoryCommands.Line line : requested) {
      if (line.productId() <= 0 || line.quantity() <= 0) throw new IllegalArgumentException("商品与数量必须有效");
      quantities.merge(line.productId(), line.quantity(), Math::addExact);
    }
    List<InventoryCommands.Line> result = new ArrayList<>();
    quantities.forEach((productId, quantity) -> result.add(new InventoryCommands.Line(productId, quantity)));
    result.sort(Comparator.comparingLong(InventoryCommands.Line::productId));
    return result;
  }

  private void writeOutbox(String eventId, String type, String orderNo, Object event) {
    try {
      mapper.insertOutbox(eventId, type, orderNo, json.writeValueAsString(event));
    } catch (JsonProcessingException exception) {
      throw new IllegalStateException("无法序列化库存事件", exception);
    }
  }
}
