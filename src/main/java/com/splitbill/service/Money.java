package com.splitbill.service;

import java.math.BigDecimal;
import java.math.RoundingMode;

/** Money helpers: all amounts use scale 2 with HALF_UP rounding. */
public final class Money {
    public static final int SCALE = 2;
    public static final RoundingMode ROUNDING = RoundingMode.HALF_UP;

    private Money() { }

    public static BigDecimal of(BigDecimal value) { return value.setScale(SCALE, ROUNDING); }
    public static BigDecimal zero() { return BigDecimal.ZERO.setScale(SCALE); }
}
