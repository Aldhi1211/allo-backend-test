package com.splitbill.service;

import java.math.BigDecimal;
import java.util.Locale;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/**
 * Personalised service charge: the sum of the Unicode code points of the lower-cased GitHub
 * username, modulo 10, is a percentage applied to the total group expenses.
 */
@Component
public class ServiceChargeCalculator {
    private final int percentage;

    public ServiceChargeCalculator(@Value("${app.github-username}") String githubUsername) {
        this.percentage = percentageFor(githubUsername);
    }

    public static int percentageFor(String githubUsername) {
        return githubUsername.toLowerCase(Locale.ROOT).codePoints().sum() % 10;
    }

    public int percentage() { return percentage; }

    public BigDecimal amountFor(BigDecimal totalExpenses) {
        return Money.of(totalExpenses.multiply(BigDecimal.valueOf(percentage)).divide(BigDecimal.valueOf(100)));
    }
}
