package com.learning.cloud.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.learning.cloud.dto.WalletTransferEvent;
import com.learning.cloud.dto.WalletTransferRequestDto;
import com.learning.cloud.mapper.WalletTransactionMapper;
import com.learning.cloud.mapper.WalletTransactionMapper.TransferRecord;
import com.learning.cloud.vo.WalletAccountVo;
import com.learning.cloud.vo.WalletTransferVo;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

/** 一次本地事务完成幂等记录、双边余额、借贷分录和 Outbox 写入。 */
@Service
public class WalletTransactionService {
  private final WalletTransactionMapper mapper;
  private final ObjectMapper json;

  public WalletTransactionService(WalletTransactionMapper mapper, ObjectMapper json) {
    this.mapper = mapper;
    this.json = json;
  }

  public List<WalletAccountVo> accounts() { return mapper.findAccounts(); }

  @Transactional
  public WalletTransferVo transfer(String idempotencyKey, WalletTransferRequestDto request) {
    if (idempotencyKey == null || idempotencyKey.isBlank() || idempotencyKey.length() > 100) {
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Idempotency-Key 必须为 1 到 100 个字符");
    }
    String from = request.fromAccount().trim();
    String to = request.toAccount().trim();
    BigDecimal amount;
    try {
      amount = request.amount().setScale(2, java.math.RoundingMode.UNNECESSARY);
    } catch (ArithmeticException ex) {
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "金额最多保留两位小数");
    }
    if (from.equals(to)) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "转出与转入账户不能相同");
    String hash = requestHash(from, to, amount);

    // 唯一键负责并发去重；重复请求会等待首个事务提交，再读取首笔结果。
    mapper.insertIdempotencyRecord(idempotencyKey, hash, from, to, amount);
    TransferRecord transfer = mapper.findTransferByKeyForUpdate(idempotencyKey);
    if (!hash.equals(transfer.requestHash())) {
      throw new ResponseStatusException(HttpStatus.CONFLICT, "该 Idempotency-Key 已用于不同的转账内容");
    }
    if (!"PROCESSING".equals(transfer.status())) return toVo(transfer, true);

    String firstAccount = from.compareTo(to) < 0 ? from : to;
    String secondAccount = from.compareTo(to) < 0 ? to : from;
    WalletAccountVo firstLocked = mapper.lockAccount(firstAccount);
    WalletAccountVo secondLocked = mapper.lockAccount(secondAccount);
    if (firstLocked == null || secondLocked == null) {
      throw new ResponseStatusException(HttpStatus.NOT_FOUND, "演示账户不存在");
    }
    if (mapper.debitIfSufficient(from, amount) != 1) {
      mapper.updateTransferStatus(transfer.id(), "REJECTED");
      return new WalletTransferVo(transfer.id(), "REJECTED", from, to, amount, false, "余额不足，未扣款");
    }
    if (mapper.credit(to, amount) != 1) throw new IllegalStateException("收款账户更新失败，整个事务已回滚");
    mapper.insertLedgerEntries(transfer.id(), from, to, amount);
    WalletAccountVo fromSnapshot = mapper.findAccount(from);
    WalletAccountVo toSnapshot = mapper.findAccount(to);
    String eventId = UUID.randomUUID().toString();
    WalletTransferEvent event = new WalletTransferEvent(eventId, transfer.id(),
        new WalletTransferEvent.AccountSnapshot(from, fromSnapshot.balance(), fromSnapshot.version()),
        new WalletTransferEvent.AccountSnapshot(to, toSnapshot.balance(), toSnapshot.version()));
    try {
      mapper.insertOutbox(eventId, transfer.id(), json.writeValueAsString(event));
    } catch (JsonProcessingException ex) {
      throw new IllegalStateException("无法序列化交易事件，事务已回滚", ex);
    }
    mapper.updateTransferStatus(transfer.id(), "SUCCEEDED");
    return new WalletTransferVo(transfer.id(), "SUCCEEDED", from, to, amount, false, "交易已提交；余额投影由 Outbox 异步同步");
  }

  @Transactional(readOnly = true)
  public WalletTransferVo getTransfer(long id) {
    TransferRecord record = mapper.findTransferById(id);
    if (record == null) throw new ResponseStatusException(HttpStatus.NOT_FOUND, "交易不存在");
    return toVo(record, false);
  }

  private WalletTransferVo toVo(TransferRecord record, boolean duplicate) {
    String message = "SUCCEEDED".equals(record.status()) ? "交易已提交" : "余额不足，未扣款";
    return new WalletTransferVo(record.id(), record.status(), record.fromAccount(), record.toAccount(),
        record.amount(), duplicate, duplicate ? "幂等请求：返回首次交易结果" : message);
  }

  private String requestHash(String from, String to, BigDecimal amount) {
    try {
      byte[] digest = MessageDigest.getInstance("SHA-256")
          .digest((from + "|" + to + "|" + amount.toPlainString()).getBytes(StandardCharsets.UTF_8));
      return HexFormat.of().formatHex(digest);
    } catch (NoSuchAlgorithmException ex) {
      throw new IllegalStateException("JDK 缺少 SHA-256", ex);
    }
  }
}
