package com.splitbill.dto;

import com.splitbill.model.BillGroup;
import com.splitbill.model.Expense;
import com.splitbill.model.Payment;
import com.splitbill.model.SplitType;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public final class Responses {
    private Responses() { }

    public record GroupResponse(UUID id, String name, List<String> participants, Instant createdAt) {
        public static GroupResponse from(BillGroup g) {
            return new GroupResponse(g.getId(), g.getName(), g.getParticipants(), g.getCreatedAt());
        }
    }

    public record ExpenseResponse(UUID id, String description, BigDecimal amount, String paidBy, String category,
                                  SplitType splitType, Map<String, BigDecimal> shares, Instant createdAt) {
        public static ExpenseResponse from(Expense e) {
            return new ExpenseResponse(e.id(), e.description(), e.amount(), e.paidBy(), e.category(),
                    e.splitType(), e.shares(), e.createdAt());
        }
    }

    public record PaymentResponse(UUID id, String from, String to, BigDecimal amount, Instant createdAt) {
        public static PaymentResponse from(Payment p) {
            return new PaymentResponse(p.id(), p.from(), p.to(), p.amount(), p.createdAt());
        }
    }

    public record BalanceResponse(String participant, BigDecimal paid, BigDecimal owed, BigDecimal net) { }

    public record TransferResponse(String from, String to, BigDecimal amount) { }

    public record SettlementResponse(
            UUID groupId,
            String groupName,
            BigDecimal totalExpenses,
            int serviceChargePct,
            BigDecimal serviceChargeAmount,
            boolean settled,
            List<BalanceResponse> balances,
            List<TransferResponse> transactions,
            Map<String, BigDecimal> categorySummary) { }

    public record ErrorResponse(Instant timestamp, int status, String error, List<String> details) { }
}
