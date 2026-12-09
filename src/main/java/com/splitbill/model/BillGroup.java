package com.splitbill.model;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

public class BillGroup {
    private final UUID id = UUID.randomUUID();
    private final String name;
    private final List<String> participants;
    private final List<Expense> expenses = new ArrayList<>();
    private final List<Payment> payments = new ArrayList<>();
    private final Instant createdAt = Instant.now();

    public BillGroup(String name, List<String> participants) {
        this.name = name;
        this.participants = List.copyOf(participants);
    }

    public UUID getId() { return id; }
    public String getName() { return name; }
    public List<String> getParticipants() { return participants; }
    public List<Expense> getExpenses() { return expenses; }
    public List<Payment> getPayments() { return payments; }
    public Instant getCreatedAt() { return createdAt; }

    public boolean hasParticipant(String participant) {
        return participants.contains(participant);
    }
}
