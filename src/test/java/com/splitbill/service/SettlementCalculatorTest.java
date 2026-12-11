package com.splitbill.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.splitbill.model.BillGroup;
import com.splitbill.model.Expense;
import com.splitbill.model.Payment;
import com.splitbill.model.SplitType;
import com.splitbill.service.SettlementCalculator.Balance;
import com.splitbill.service.SettlementCalculator.Transfer;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class SettlementCalculatorTest {
    private final SplitCalculator splitter = new SplitCalculator();
    private final SettlementCalculator calculator = new SettlementCalculator();

    private static BigDecimal bd(String v) { return new BigDecimal(v); }

    private Expense expense(BillGroup g, String payer, String amount, SplitType type, List<String> who, Map<String, BigDecimal> values) {
        Expense e = new Expense(UUID.randomUUID(), "x", Money.of(bd(amount)), payer, "food", type,
                splitter.split(bd(amount), type, who, values), Instant.now());
        g.getExpenses().add(e);
        return e;
    }

    @Test
    void equalSplitSettlesWhoOwesWhom() {
        BillGroup g = new BillGroup("Trip", List.of("Ana", "Budi", "Cici"));
        expense(g, "Ana", "90.00", SplitType.EQUAL, g.getParticipants(), Map.of());

        List<Balance> balances = calculator.balances(g);
        assertThat(balances.get(0).net()).isEqualByComparingTo("60.00");
        assertThat(balances.get(1).net()).isEqualByComparingTo("-30.00");

        List<Transfer> transfers = calculator.settle(balances);
        assertThat(transfers).hasSize(2);
        assertThat(transfers).allSatisfy(t -> {
            assertThat(t.to()).isEqualTo("Ana");
            assertThat(t.amount()).isEqualByComparingTo("30.00");
        });
    }

    @Test
    void roundingRemainderIsNeverLost() {
        Map<String, BigDecimal> shares = splitter.split(bd("100.00"), SplitType.EQUAL, List.of("A", "B", "C"), Map.of());
        assertThat(shares.values().stream().reduce(BigDecimal.ZERO, BigDecimal::add)).isEqualByComparingTo("100.00");
        assertThat(shares.get("A")).isEqualByComparingTo("33.34");
        assertThat(shares.get("B")).isEqualByComparingTo("33.33");
    }

    @Test
    void percentageAndExactSplitsAddUpToTheAmount() {
        Map<String, BigDecimal> pct = splitter.split(bd("100.01"), SplitType.PERCENTAGE, List.of("A", "B", "C"),
                Map.of("A", bd("33.33"), "B", bd("33.33"), "C", bd("33.34")));
        assertThat(pct.values().stream().reduce(BigDecimal.ZERO, BigDecimal::add)).isEqualByComparingTo("100.01");

        Map<String, BigDecimal> exact = splitter.split(bd("50.00"), SplitType.EXACT, List.of("A", "B"),
                Map.of("A", bd("20.00"), "B", bd("30.00")));
        assertThat(exact.get("B")).isEqualByComparingTo("30.00");
    }

    @Test
    void invalidSplitsAreRejected() {
        assertThatThrownBy(() -> splitter.split(bd("10"), SplitType.PERCENTAGE, List.of("A", "B"),
                Map.of("A", bd("50"), "B", bd("40")))).isInstanceOf(ApiException.class);
        assertThatThrownBy(() -> splitter.split(bd("10"), SplitType.EXACT, List.of("A", "B"),
                Map.of("A", bd("5"), "B", bd("4")))).isInstanceOf(ApiException.class);
    }

    @Test
    void settlementMinimisesNumberOfTransactions() {
        // A paid 60 for A,B,C (20 each); B paid 30 for B,C,D (10 each).
        // Net: A +40, B +0, C -30, D -10.
        BillGroup g = new BillGroup("Flat", List.of("A", "B", "C", "D"));
        expense(g, "A", "60.00", SplitType.EQUAL, List.of("A", "B", "C"), Map.of());
        expense(g, "B", "30.00", SplitType.EQUAL, List.of("B", "C", "D"), Map.of());

        List<Balance> balances = calculator.balances(g);
        List<Transfer> transfers = calculator.settle(balances);

        // 4 people, 2 creditors (A,B) and 2 debtors (C,D) => at most 3 transfers.
        assertThat(transfers.size()).isLessThanOrEqualTo(3);
        BigDecimal moved = transfers.stream().map(Transfer::amount).reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal credit = balances.stream().map(Balance::net).filter(n -> n.signum() > 0).reduce(BigDecimal.ZERO, BigDecimal::add);
        assertThat(moved).isEqualByComparingTo(credit);
    }

    @Test
    void recordedPaymentsReduceOutstandingBalances() {
        BillGroup g = new BillGroup("Lunch", List.of("Ana", "Budi"));
        expense(g, "Ana", "100.00", SplitType.EQUAL, g.getParticipants(), Map.of());
        g.getPayments().add(new Payment(UUID.randomUUID(), "Budi", "Ana", bd("50.00"), Instant.now()));

        assertThat(calculator.settle(calculator.balances(g))).isEmpty();
    }

    @Test
    void serviceChargePercentageIsDerivedFromUsername() {
        assertThat(ServiceChargeCalculator.percentageFor("johndoe47")).isZero(); // sum 850
        assertThat(ServiceChargeCalculator.percentageFor("Aldhi1211")).isEqualTo(1); // lower-cased, sum 711
        assertThat(new ServiceChargeCalculator("Aldhi1211").amountFor(bd("250.00"))).isEqualByComparingTo("2.50");
    }
}
