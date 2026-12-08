package com.learning.cloud.vo;

import java.math.BigDecimal;

public record WalletTransferVo(long transferId, String status, String fromAccount, String toAccount,
    BigDecimal amount, boolean duplicateRequest, String message) {}
