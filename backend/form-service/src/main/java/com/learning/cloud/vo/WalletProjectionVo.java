package com.learning.cloud.vo;

import java.math.BigDecimal;

public record WalletProjectionVo(String accountNo, BigDecimal balance, Long version,
    boolean synchronizedView) {}
