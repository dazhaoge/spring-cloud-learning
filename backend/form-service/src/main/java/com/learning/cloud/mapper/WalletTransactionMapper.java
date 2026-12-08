package com.learning.cloud.mapper;

import com.learning.cloud.vo.WalletAccountVo;
import com.learning.cloud.entity.WalletAccount;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import java.math.BigDecimal;
import java.util.List;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

/** 钱包交易 SQL：锁账户、条件扣款、分录和 Outbox 都是可直接阅读的 SQL。 */
@Mapper
public interface WalletTransactionMapper extends BaseMapper<WalletAccount> {
  @Select("SELECT account_no accountNo, display_name displayName, balance, version FROM wallet_account ORDER BY account_no")
  List<WalletAccountVo> findAccounts();

  @Select("SELECT account_no accountNo, display_name displayName, balance, version FROM wallet_account WHERE account_no = #{account} FOR UPDATE")
  WalletAccountVo lockAccount(@Param("account") String account);

  @Insert("INSERT INTO wallet_transfer(idempotency_key, request_hash, from_account, to_account, amount, status) " +
      "VALUES(#{key}, #{hash}, #{from}, #{to}, #{amount}, 'PROCESSING') " +
      "ON DUPLICATE KEY UPDATE idempotency_key = VALUES(idempotency_key)")
  int insertIdempotencyRecord(@Param("key") String key, @Param("hash") String hash,
      @Param("from") String from, @Param("to") String to, @Param("amount") BigDecimal amount);

  @Select("SELECT id, request_hash requestHash, from_account fromAccount, to_account toAccount, amount, status " +
      "FROM wallet_transfer WHERE idempotency_key = #{key} FOR UPDATE")
  TransferRecord findTransferByKeyForUpdate(@Param("key") String key);

  @Update("UPDATE wallet_account SET balance = balance - #{amount}, version = version + 1 " +
      "WHERE account_no = #{account} AND balance >= #{amount}")
  int debitIfSufficient(@Param("account") String account, @Param("amount") BigDecimal amount);

  @Update("UPDATE wallet_account SET balance = balance + #{amount}, version = version + 1 WHERE account_no = #{account}")
  int credit(@Param("account") String account, @Param("amount") BigDecimal amount);

  @Select("SELECT account_no accountNo, display_name displayName, balance, version FROM wallet_account WHERE account_no = #{account}")
  WalletAccountVo findAccount(@Param("account") String account);

  @Update("UPDATE wallet_transfer SET status = #{status} WHERE id = #{id}")
  int updateTransferStatus(@Param("id") long id, @Param("status") String status);

  @Insert("INSERT INTO wallet_ledger(transfer_id, account_no, entry_type, amount) VALUES " +
      "(#{id}, #{from}, 'DEBIT', #{amount}), (#{id}, #{to}, 'CREDIT', #{amount})")
  int insertLedgerEntries(@Param("id") long id, @Param("from") String from,
      @Param("to") String to, @Param("amount") BigDecimal amount);

  @Insert("INSERT INTO wallet_outbox(event_id, transfer_id, payload, status) " +
      "VALUES(#{eventId}, #{transferId}, CAST(#{payload} AS JSON), 'PENDING')")
  int insertOutbox(@Param("eventId") String eventId, @Param("transferId") long transferId,
      @Param("payload") String payload);

  @Select("SELECT id, request_hash, from_account, to_account, amount, status FROM wallet_transfer WHERE id = #{id}")
  TransferRecord findTransferById(@Param("id") long id);

  @Select("SELECT id, event_id eventId, payload FROM wallet_outbox WHERE status = 'PENDING' ORDER BY id LIMIT 50")
  List<OutboxRecord> findPendingOutbox();

  @Update("UPDATE wallet_outbox SET status = 'PUBLISHING', attempts = attempts + 1 WHERE id = #{id} AND status = 'PENDING'")
  int claimOutbox(@Param("id") long id);

  @Update("UPDATE wallet_outbox SET status = 'PUBLISHED' WHERE id = #{id} AND status = 'PUBLISHING'")
  int markOutboxPublished(@Param("id") long id);

  @Update("UPDATE wallet_outbox SET status = 'PENDING' WHERE id = #{id} AND status = 'PUBLISHING'")
  int releaseOutbox(@Param("id") long id);

  @Update("UPDATE wallet_outbox SET status = 'PENDING' WHERE status = 'PUBLISHING' AND updated_at < CURRENT_TIMESTAMP - INTERVAL 1 MINUTE")
  int recoverStuckOutbox();

  @Insert("INSERT IGNORE INTO wallet_processed_event(event_id) VALUES(#{eventId})")
  int markEventProcessed(@Param("eventId") String eventId);

  @Insert("INSERT INTO wallet_balance_projection(account_no, balance, version) VALUES(#{account}, #{balance}, #{version}) " +
      "ON DUPLICATE KEY UPDATE balance = IF(VALUES(version) >= version, VALUES(balance), balance), " +
      "version = GREATEST(version, VALUES(version))")
  int upsertProjection(@Param("account") String account, @Param("balance") BigDecimal balance,
      @Param("version") long version);

  @Select("SELECT account_no accountNo, balance, version FROM wallet_balance_projection WHERE account_no = #{account}")
  ProjectionRecord findProjection(@Param("account") String account);

  record TransferRecord(long id, String requestHash, String fromAccount, String toAccount,
      BigDecimal amount, String status) {}
  record OutboxRecord(long id, String eventId, String payload) {}
  record ProjectionRecord(String accountNo, BigDecimal balance, long version) {}
}
