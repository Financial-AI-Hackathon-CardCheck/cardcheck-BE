package com.cardcheck.cardcheck.card.dto;

import com.cardcheck.cardcheck.card.entity.Transaction;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public record TransactionResponse(
        Long id,
        String approvalNo,
        String merchantName,
        String merchantType,
        String category,
        BigDecimal amount,
        LocalDateTime approvedAt
) {
    public static TransactionResponse from(Transaction transaction) {
        return new TransactionResponse(
                transaction.getId(),
                transaction.getApprovalNo(),
                transaction.getMerchantName(),
                transaction.getMerchantType(),
                transaction.getCategory(),
                transaction.getAmount(),
                transaction.getApprovedAt()
        );
    }
}
