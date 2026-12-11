package com.splitbill.service;

import com.splitbill.model.BillGroup;
import com.splitbill.model.Expense;
import com.splitbill.model.Payment;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Component;

/**
 * Computes net balances and a minimal-ish list of transfers that settles them.
 *
 * <p>Net balance = paid - owed + payments sent - payments received. A positive balance means the
 * participant is owed money. Matching the largest debtor with the largest creditor repeatedly
 * settles at least one person per transfer, so a group of n people needs at most n-1 transfers.
 */
@Component
public class SettlementCalculator {

    public record Transfer(String from, String to, BigDecimal amount) { }

    public record Balance(String participant, BigDecimal paid, BigDecimal owed, BigDecimal net) { }

    public List<Balance> balances(BillGroup group) {
        Map<String, BigDecimal> paid = zeroed(group.getParticipants());
        Map<String, BigDecimal> owed = zeroed(group.getParticipants());
        Map<String, BigDecimal> adjustments = zeroed(group.getParticipants());

        for (Expense e : group.getExpenses()) {
            paid.merge(e.paidBy(), e.amount(), BigDecimal::add);
            e.shares().forEach((p, share) -> owed.merge(p, share, BigDecimal::add));
        }
        for (Payment p : group.getPayments()) {
            adjustments.merge(p.from(), p.amount(), BigDecimal::add);
            adjustments.merge(p.to(), p.amount().negate(), BigDecimal::add);
        }

        List<Balance> result = new ArrayList<>();
        for (String name : group.getParticipants()) {
            BigDecimal net = paid.get(name).subtract(owed.get(name)).add(adjustments.get(name));
            result.add(new Balance(name, paid.get(name), owed.get(name), net));
        }
        return result;
    }

    public List<Transfer> settle(List<Balance> balances) {
        List<Map.Entry<String, BigDecimal>> creditors = new ArrayList<>();
        List<Map.Entry<String, BigDecimal>> debtors = new ArrayList<>();
        for (Balance b : balances) {
            if (b.net().signum() > 0) creditors.add(new java.util.AbstractMap.SimpleEntry<>(b.participant(), b.net()));
            if (b.net().signum() < 0) debtors.add(new java.util.AbstractMap.SimpleEntry<>(b.participant(), b.net().negate()));
        }
        Comparator<Map.Entry<String, BigDecimal>> largestFirst = Map.Entry.<String, BigDecimal>comparingByValue().reversed();

        List<Transfer> transfers = new ArrayList<>();
        while (!creditors.isEmpty() && !debtors.isEmpty()) {
            creditors.sort(largestFirst);
            debtors.sort(largestFirst);
            Map.Entry<String, BigDecimal> creditor = creditors.get(0);
            Map.Entry<String, BigDecimal> debtor = debtors.get(0);
            BigDecimal amount = creditor.getValue().min(debtor.getValue());

            transfers.add(new Transfer(debtor.getKey(), creditor.getKey(), amount));
            creditor.setValue(creditor.getValue().subtract(amount));
            debtor.setValue(debtor.getValue().subtract(amount));
            if (creditor.getValue().signum() == 0) creditors.remove(creditor);
            if (debtor.getValue().signum() == 0) debtors.remove(debtor);
        }
        return transfers;
    }

    private Map<String, BigDecimal> zeroed(List<String> participants) {
        Map<String, BigDecimal> map = new LinkedHashMap<>();
        participants.forEach(p -> map.put(p, Money.zero()));
        return map;
    }
}
