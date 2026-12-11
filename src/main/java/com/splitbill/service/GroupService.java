package com.splitbill.service;

import com.splitbill.dto.Requests.CreateExpense;
import com.splitbill.dto.Requests.CreateGroup;
import com.splitbill.dto.Requests.CreatePayment;
import com.splitbill.dto.Requests.Share;
import com.splitbill.dto.Responses.BalanceResponse;
import com.splitbill.dto.Responses.SettlementResponse;
import com.splitbill.dto.Responses.TransferResponse;
import com.splitbill.model.BillGroup;
import com.splitbill.model.Expense;
import com.splitbill.model.Payment;
import com.splitbill.model.SplitType;
import com.splitbill.repository.GroupRepository;
import com.splitbill.service.SettlementCalculator.Balance;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.stereotype.Service;

@Service
public class GroupService {
    private static final String DEFAULT_CATEGORY = "uncategorized";

    private final GroupRepository repository;
    private final SplitCalculator splitCalculator;
    private final SettlementCalculator settlementCalculator;
    private final ServiceChargeCalculator serviceChargeCalculator;

    public GroupService(GroupRepository repository, SplitCalculator splitCalculator,
                        SettlementCalculator settlementCalculator, ServiceChargeCalculator serviceChargeCalculator) {
        this.repository = repository;
        this.splitCalculator = splitCalculator;
        this.settlementCalculator = settlementCalculator;
        this.serviceChargeCalculator = serviceChargeCalculator;
    }

    public BillGroup createGroup(CreateGroup request) {
        List<String> names = request.participants().stream().map(String::trim).toList();
        if (new LinkedHashSet<>(names).size() != names.size()) {
            throw ApiException.badRequest("Participant names must be unique");
        }
        return repository.save(new BillGroup(request.name().trim(), names));
    }

    public BillGroup getGroup(UUID id) {
        return repository.findById(id).orElseThrow(() -> ApiException.notFound("Group " + id + " not found"));
    }

    public Expense addExpense(UUID groupId, CreateExpense request) {
        BillGroup group = getGroup(groupId);
        String payer = request.paidBy().trim();
        requireParticipant(group, payer);

        SplitType type = request.splitType() == null ? SplitType.EQUAL : request.splitType();
        List<Share> requested = request.shares() == null ? List.of() : request.shares();

        List<String> beneficiaries;
        Map<String, BigDecimal> values = new LinkedHashMap<>();
        if (requested.isEmpty()) {
            if (type != SplitType.EQUAL) {
                throw ApiException.badRequest("shares are required for split_type " + type);
            }
            beneficiaries = group.getParticipants();
        } else {
            beneficiaries = requested.stream().map(s -> s.participant().trim()).toList();
            if (new LinkedHashSet<>(beneficiaries).size() != beneficiaries.size()) {
                throw ApiException.badRequest("A participant can only appear once in shares");
            }
            beneficiaries.forEach(p -> requireParticipant(group, p));
            requested.forEach(s -> values.put(s.participant().trim(), s.value()));
        }

        Map<String, BigDecimal> shares = splitCalculator.split(request.amount(), type, beneficiaries, values);
        String category = request.category() == null || request.category().isBlank()
                ? DEFAULT_CATEGORY : request.category().trim().toLowerCase();
        Expense expense = new Expense(UUID.randomUUID(), request.description().trim(), Money.of(request.amount()),
                payer, category, type, shares, Instant.now());

        synchronized (group) {
            group.getExpenses().add(expense);
        }
        return expense;
    }

    public Payment addPayment(UUID groupId, CreatePayment request) {
        BillGroup group = getGroup(groupId);
        String from = request.from().trim();
        String to = request.to().trim();
        requireParticipant(group, from);
        requireParticipant(group, to);
        if (from.equals(to)) {
            throw ApiException.badRequest("A participant cannot pay themselves");
        }
        BigDecimal amount = Money.of(request.amount());

        synchronized (group) {
            Map<String, BigDecimal> net = netByParticipant(group);
            BigDecimal owes = net.get(from).negate();
            BigDecimal receivable = net.get(to);
            if (owes.signum() <= 0 || receivable.signum() <= 0) {
                throw ApiException.badRequest(from + " does not owe anything, or " + to + " is not owed anything");
            }
            BigDecimal max = owes.min(receivable);
            if (amount.compareTo(max) > 0) {
                throw ApiException.badRequest("Payment exceeds the outstanding amount of " + max.toPlainString());
            }
            Payment payment = new Payment(UUID.randomUUID(), from, to, amount, Instant.now());
            group.getPayments().add(payment);
            return payment;
        }
    }

    public SettlementResponse settlement(UUID groupId) {
        BillGroup group = getGroup(groupId);
        List<Balance> balances;
        List<SettlementCalculator.Transfer> transfers;
        BigDecimal total;
        Map<String, BigDecimal> categories = new LinkedHashMap<>();

        synchronized (group) {
            balances = settlementCalculator.balances(group);
            transfers = settlementCalculator.settle(balances);
            total = group.getExpenses().stream().map(Expense::amount).reduce(Money.zero(), BigDecimal::add);
            group.getExpenses().forEach(e -> categories.merge(e.category(), e.amount(), BigDecimal::add));
        }

        return new SettlementResponse(
                group.getId(), group.getName(), total,
                serviceChargeCalculator.percentage(), serviceChargeCalculator.amountFor(total),
                transfers.isEmpty(),
                balances.stream().map(b -> new BalanceResponse(b.participant(), b.paid(), b.owed(), b.net())).toList(),
                transfers.stream().map(t -> new TransferResponse(t.from(), t.to(), t.amount())).toList(),
                categories);
    }

    private Map<String, BigDecimal> netByParticipant(BillGroup group) {
        Map<String, BigDecimal> net = new LinkedHashMap<>();
        settlementCalculator.balances(group).forEach(b -> net.put(b.participant(), b.net()));
        return net;
    }

    private void requireParticipant(BillGroup group, String name) {
        if (!group.hasParticipant(name)) {
            throw ApiException.badRequest("'" + name + "' is not a participant of this group");
        }
    }
}
