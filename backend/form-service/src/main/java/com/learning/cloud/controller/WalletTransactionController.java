package com.learning.cloud.controller;

import com.learning.cloud.dto.WalletTransferRequestDto;
import com.learning.cloud.service.WalletTransactionService;
import com.learning.cloud.service.WalletProjectionService;
import com.learning.cloud.vo.WalletAccountVo;
import com.learning.cloud.vo.WalletTransferVo;
import com.learning.cloud.vo.WalletProjectionVo;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** 交易演示 API；真实授权仍由 Spring Security 在后端校验。 */
@RestController
@RequestMapping("/api/transactions")
public class WalletTransactionController {
  private final WalletTransactionService transactions;
  private final WalletProjectionService projections;

  public WalletTransactionController(WalletTransactionService transactions, WalletProjectionService projections) {
    this.transactions = transactions; this.projections = projections;
  }

  @GetMapping("/accounts")
  @PreAuthorize("hasAuthority('form:read')")
  public List<WalletAccountVo> accounts() { return transactions.accounts(); }

  @PostMapping("/transfers")
  @PreAuthorize("hasAuthority('form:create')")
  public WalletTransferVo transfer(@RequestHeader(value = "Idempotency-Key", required = false) String key,
      @Valid @RequestBody WalletTransferRequestDto request) {
    return transactions.transfer(key, request);
  }

  @GetMapping("/transfers/{id}")
  @PreAuthorize("hasAuthority('form:read')")
  public WalletTransferVo transfer(@PathVariable long id) { return transactions.getTransfer(id); }

  @GetMapping("/accounts/{accountNo}/projection")
  @PreAuthorize("hasAuthority('form:read')")
  public WalletProjectionVo projection(@PathVariable String accountNo) { return projections.projection(accountNo); }
}
