package com.learning.cloud.service;

import com.learning.cloud.mapper.WalletTransactionMapper;
import com.learning.cloud.mapper.WalletTransactionMapper.ProjectionRecord;
import com.learning.cloud.vo.WalletAccountVo;
import com.learning.cloud.vo.WalletProjectionVo;
import org.springframework.stereotype.Service;

@Service
public class WalletProjectionService {
  private final WalletTransactionMapper mapper;
  public WalletProjectionService(WalletTransactionMapper mapper) { this.mapper = mapper; }

  public WalletProjectionVo projection(String accountNo) {
    ProjectionRecord projection = mapper.findProjection(accountNo);
    WalletAccountVo source = mapper.findAccount(accountNo);
    if (source == null) throw new org.springframework.web.server.ResponseStatusException(
        org.springframework.http.HttpStatus.NOT_FOUND, "演示账户不存在");
    boolean synced = projection != null && projection.version() == source.version();
    return new WalletProjectionVo(accountNo, projection == null ? null : projection.balance(),
        projection == null ? null : projection.version(), synced);
  }
}
