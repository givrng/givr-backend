package com.backend.givr.shared.dtos;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public record VerificationPaymentDto(
        TransactionStatus status,
        BigDecimal amount,
        String transactionRef,
        LocalDateTime createdAt,
        String description,
        LocalDateTime updatedAt
) {
}
