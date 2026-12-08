package com.learning.cloud.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;

/** 转账请求 DTO；金额使用 BigDecimal，避免二进制浮点误差。 */
public record WalletTransferRequestDto(
    @NotBlank @Size(max = 40) String fromAccount,
    @NotBlank @Size(max = 40) String toAccount,
    @NotNull @DecimalMin("0.01") @Digits(integer = 17, fraction = 2) BigDecimal amount) {}
