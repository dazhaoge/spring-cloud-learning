package com.learning.cloud.entity;

public record PaymentWalletAccount(String accountNo, String ownerName,
    java.math.BigDecimal balance, long version) {}
