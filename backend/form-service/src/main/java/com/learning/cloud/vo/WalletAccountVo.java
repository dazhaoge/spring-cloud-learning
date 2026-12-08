package com.learning.cloud.vo;

import java.math.BigDecimal;

public record WalletAccountVo(String accountNo, String displayName, BigDecimal balance, long version) {}
