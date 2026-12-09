package com.splitbill.model;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

/** A recorded settlement payment from one participant to another. */
public record Payment(UUID id, String from, String to, BigDecimal amount, Instant createdAt) {
}
