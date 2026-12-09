package com.splitbill.model;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Map;
import java.util.UUID;

/** An expense paid by one participant; {@code shares} is what each participant owes for it. */
public record Expense(
        UUID id,
        String description,
        BigDecimal amount,
        String paidBy,
        String category,
        SplitType splitType,
        Map<String, BigDecimal> shares,
        Instant createdAt) {
}
