package com.learning.cloud.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.learning.cloud.dto.PaymentCommands;
import com.learning.cloud.entity.PaymentOutbox;
import com.learning.cloud.entity.PaymentTransaction;
import com.learning.cloud.entity.PaymentWalletAccount;
import java.util.List;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

@Mapper
public interface PaymentMapper extends BaseMapper<PaymentTransaction> {
  @Insert("INSERT IGNORE INTO payment_wallet_account(account_no,owner_name,balance) "
      + "VALUES(CONCAT('buyer:',#{username}),CONCAT(#{username},' 演示买家'),10000.00)")
  int ensureBuyerAccount(@Param("username") String username);

  @Select("SELECT id,payment_no AS paymentNo,order_no AS orderNo,username,attempt_no AS attemptNo,amount,"
      + "idempotency_key AS idempotencyKey,request_hash AS requestHash,status FROM payment_transaction WHERE username=#{username} AND idempotency_key=#{key}")
  PaymentTransaction findByKey(@Param("username") String username, @Param("key") String key);

  @Select("SELECT COALESCE(MAX(attempt_no),0) FROM payment_transaction WHERE order_no=#{orderNo}")
  int latestAttempt(@Param("orderNo") String orderNo);

  @Select("SELECT account_no AS accountNo,owner_name AS ownerName,balance,version FROM payment_wallet_account "
      + "WHERE account_no=#{accountNo} FOR UPDATE")
  PaymentWalletAccount lockAccount(@Param("accountNo") String accountNo);

  @Select("SELECT account_no AS accountNo,owner_name AS ownerName,balance,version FROM payment_wallet_account WHERE account_no=#{accountNo}")
  PaymentWalletAccount findAccount(@Param("accountNo") String accountNo);

  @Update("UPDATE payment_wallet_account SET balance=balance-#{amount},version=version+1 "
      + "WHERE account_no=#{accountNo} AND balance >= #{amount}")
  int debitIfSufficient(@Param("accountNo") String accountNo, @Param("amount") java.math.BigDecimal amount);

  @Update("UPDATE payment_wallet_account SET balance=balance+#{amount},version=version+1 WHERE account_no=#{accountNo}")
  int credit(@Param("accountNo") String accountNo, @Param("amount") java.math.BigDecimal amount);

  @Insert("INSERT INTO payment_ledger_entry(payment_no,account_no,entry_type,amount) "
      + "VALUES(#{paymentNo},#{accountNo},#{entryType},#{amount})")
  int insertLedger(@Param("paymentNo") String paymentNo, @Param("accountNo") String accountNo,
      @Param("entryType") String entryType, @Param("amount") java.math.BigDecimal amount);

  @Select("SELECT entry.payment_no AS paymentNo,entry.account_no AS accountNo,entry.entry_type AS entryType,entry.amount,entry.created_at AS createdAt "
      + "FROM payment_ledger_entry entry JOIN (SELECT payment_no FROM payment_transaction WHERE username=#{username} "
      + "ORDER BY id DESC LIMIT 25) recent ON recent.payment_no=entry.payment_no ORDER BY entry.id DESC")
  List<PaymentCommands.LedgerVo> recentLedger(@Param("username") String username);

  @Insert("INSERT INTO payment_outbox(event_id,event_type,aggregate_id,payload,status) "
      + "VALUES(#{eventId},#{eventType},#{aggregateId},CAST(#{payload} AS JSON),'PENDING')")
  int insertOutbox(@Param("eventId") String eventId, @Param("eventType") String eventType,
      @Param("aggregateId") String aggregateId, @Param("payload") String payload);

  @Select("SELECT id,event_id AS eventId,event_type AS eventType,aggregate_id AS aggregateId,payload,status,attempts "
      + "FROM payment_outbox WHERE (status='PENDING' AND next_attempt_at<=CURRENT_TIMESTAMP) "
      + "OR (status='CLAIMED' AND locked_until<CURRENT_TIMESTAMP) ORDER BY id LIMIT 30")
  List<PaymentOutbox> pendingOutbox();

  @Update("UPDATE payment_outbox SET status='CLAIMED',locked_until=DATE_ADD(CURRENT_TIMESTAMP,INTERVAL 30 SECOND) "
      + "WHERE id=#{id} AND ((status='PENDING' AND next_attempt_at<=CURRENT_TIMESTAMP) "
      + "OR (status='CLAIMED' AND locked_until<CURRENT_TIMESTAMP))")
  int claimOutbox(@Param("id") long id);

  @Update("UPDATE payment_outbox SET status='PUBLISHED',locked_until=NULL,last_error=NULL WHERE id=#{id}")
  int markPublished(@Param("id") long id);

  @Update("UPDATE payment_outbox SET status='PENDING',attempts=attempts+1,locked_until=NULL,last_error=#{error},"
      + "next_attempt_at=TIMESTAMPADD(SECOND,LEAST(POW(2,attempts),300),CURRENT_TIMESTAMP) WHERE id=#{id}")
  int markRetry(@Param("id") long id, @Param("error") String error);
}
