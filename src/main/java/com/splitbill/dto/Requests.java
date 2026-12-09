package com.splitbill.dto;

import com.splitbill.model.SplitType;
import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import java.math.BigDecimal;
import java.util.List;

public final class Requests {
    private Requests() { }

    public record CreateGroup(
            @NotBlank String name,
            @NotEmpty List<@NotBlank String> participants) { }

    /**
     * @param splitType EQUAL (default), PERCENTAGE or EXACT
     * @param shares    who the expense is for. Optional for EQUAL (defaults to everyone);
     *                  required for PERCENTAGE/EXACT, where {@code value} is a percentage or an amount.
     */
    public record CreateExpense(
            @NotBlank String description,
            @NotNull @Positive @Digits(integer = 13, fraction = 2) BigDecimal amount,
            @NotBlank String paidBy,
            String category,
            SplitType splitType,
            @Valid List<Share> shares) { }

    public record Share(@NotBlank String participant, @DecimalMax("1000000000000") BigDecimal value) { }

    public record CreatePayment(
            @NotBlank String from,
            @NotBlank String to,
            @NotNull @Positive @Digits(integer = 13, fraction = 2) BigDecimal amount) { }
}
