package com.splitbill.service;

import com.splitbill.model.SplitType;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Component;

/**
 * Turns an expense amount into per-participant shares. The returned shares always sum exactly to
 * the amount: any rounding remainder (in cents) is handed out one cent at a time.
 */
@Component
public class SplitCalculator {
    private static final BigDecimal HUNDRED = BigDecimal.valueOf(100);
    private static final BigDecimal CENT = new BigDecimal("0.01");

    /**
     * @param participants who the expense is for, in a stable order
     * @param values       per-participant percentage (PERCENTAGE) or amount (EXACT); ignored for EQUAL
     */
    public Map<String, BigDecimal> split(BigDecimal amount, SplitType type, List<String> participants,
                                         Map<String, BigDecimal> values) {
        BigDecimal total = Money.of(amount);
        return switch (type) {
            case EQUAL -> equal(total, participants);
            case PERCENTAGE -> percentage(total, participants, values);
            case EXACT -> exact(total, participants, values);
        };
    }

    private Map<String, BigDecimal> equal(BigDecimal total, List<String> participants) {
        long cents = total.movePointRight(2).longValueExact();
        long base = cents / participants.size();
        long remainder = cents % participants.size();
        Map<String, BigDecimal> shares = new LinkedHashMap<>();
        for (int i = 0; i < participants.size(); i++) {
            shares.put(participants.get(i), BigDecimal.valueOf(base + (i < remainder ? 1 : 0)).movePointLeft(2));
        }
        return shares;
    }

    private Map<String, BigDecimal> percentage(BigDecimal total, List<String> participants,
                                               Map<String, BigDecimal> percentages) {
        BigDecimal sum = requireValues(participants, percentages).stream()
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        if (sum.compareTo(HUNDRED) != 0) {
            throw ApiException.badRequest("Percentages must add up to 100 but add up to " + sum.stripTrailingZeros().toPlainString());
        }
        Map<String, BigDecimal> shares = new LinkedHashMap<>();
        BigDecimal allocated = Money.zero();
        for (String p : participants) {
            BigDecimal share = total.multiply(percentages.get(p)).divide(HUNDRED, Money.SCALE, RoundingMode.DOWN);
            shares.put(p, share);
            allocated = allocated.add(share);
        }
        distributeRemainder(shares, total.subtract(allocated));
        return shares;
    }

    private Map<String, BigDecimal> exact(BigDecimal total, List<String> participants, Map<String, BigDecimal> amounts) {
        Map<String, BigDecimal> shares = new LinkedHashMap<>();
        BigDecimal sum = Money.zero();
        for (BigDecimal v : requireValues(participants, amounts)) {
            if (v.scale() > Money.SCALE && v.stripTrailingZeros().scale() > Money.SCALE) {
                throw ApiException.badRequest("Amounts can have at most 2 decimal places");
            }
        }
        for (String p : participants) {
            BigDecimal share = Money.of(amounts.get(p));
            shares.put(p, share);
            sum = sum.add(share);
        }
        if (sum.compareTo(total) != 0) {
            throw ApiException.badRequest("Exact amounts must add up to " + total.toPlainString() + " but add up to " + sum.toPlainString());
        }
        return shares;
    }

    private List<BigDecimal> requireValues(List<String> participants, Map<String, BigDecimal> values) {
        return participants.stream().map(p -> {
            BigDecimal v = values.get(p);
            if (v == null) throw ApiException.badRequest("A value is required for participant '" + p + "'");
            if (v.signum() < 0) throw ApiException.badRequest("Values cannot be negative");
            return v;
        }).toList();
    }

    private void distributeRemainder(Map<String, BigDecimal> shares, BigDecimal remainder) {
        BigDecimal left = remainder;
        for (Map.Entry<String, BigDecimal> e : shares.entrySet()) {
            if (left.signum() <= 0) break;
            e.setValue(e.getValue().add(CENT));
            left = left.subtract(CENT);
        }
    }
}
