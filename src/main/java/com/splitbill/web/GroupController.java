package com.splitbill.web;

import com.splitbill.dto.Requests.CreateExpense;
import com.splitbill.dto.Requests.CreateGroup;
import com.splitbill.dto.Requests.CreatePayment;
import com.splitbill.dto.Responses.ExpenseResponse;
import com.splitbill.dto.Responses.GroupResponse;
import com.splitbill.dto.Responses.PaymentResponse;
import com.splitbill.dto.Responses.SettlementResponse;
import com.splitbill.service.GroupService;
import jakarta.validation.Valid;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/groups")
public class GroupController {
    private final GroupService service;

    public GroupController(GroupService service) {
        this.service = service;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public GroupResponse create(@Valid @RequestBody CreateGroup request) {
        return GroupResponse.from(service.createGroup(request));
    }

    @GetMapping("/{groupId}")
    public GroupResponse get(@PathVariable UUID groupId) {
        return GroupResponse.from(service.getGroup(groupId));
    }

    @PostMapping("/{groupId}/expenses")
    @ResponseStatus(HttpStatus.CREATED)
    public ExpenseResponse addExpense(@PathVariable UUID groupId, @Valid @RequestBody CreateExpense request) {
        return ExpenseResponse.from(service.addExpense(groupId, request));
    }

    @GetMapping("/{groupId}/expenses")
    public List<ExpenseResponse> expenses(@PathVariable UUID groupId) {
        return service.getGroup(groupId).getExpenses().stream().map(ExpenseResponse::from).toList();
    }

    @GetMapping("/{groupId}/settlement")
    public SettlementResponse settlement(@PathVariable UUID groupId) {
        return service.settlement(groupId);
    }

    @PostMapping("/{groupId}/payments")
    @ResponseStatus(HttpStatus.CREATED)
    public PaymentResponse addPayment(@PathVariable UUID groupId, @Valid @RequestBody CreatePayment request) {
        return PaymentResponse.from(service.addPayment(groupId, request));
    }

    @GetMapping("/{groupId}/payments")
    public List<PaymentResponse> payments(@PathVariable UUID groupId) {
        return service.getGroup(groupId).getPayments().stream().map(PaymentResponse::from).toList();
    }
}
