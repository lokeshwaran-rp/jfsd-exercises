package com.ridehailing.model.common;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.util.Locale;

/**
 * Immutable value object for Indian Rupee amounts, always 2 decimals rounded HALF_UP and never negative.
 */
public final class Money implements Comparable<Money> {

    public static final Money ZERO = new Money(BigDecimal.ZERO);
    private static final BigDecimal HUNDRED = BigDecimal.valueOf(100);

    private final BigDecimal amount;

    private Money(BigDecimal raw) {
        if (raw == null) {
            throw new IllegalArgumentException("Money amount cannot be null");
        }
        BigDecimal scaled = raw.setScale(2, RoundingMode.HALF_UP);
        if (scaled.compareTo(BigDecimal.ZERO) < 0) {
            throw new IllegalArgumentException("Money cannot be negative: " + scaled);
        }
        this.amount = scaled;
    }

    public static Money of(long rupees) {
        return new Money(BigDecimal.valueOf(rupees));
    }

    public static Money of(String rupees) {
        if (rupees == null || rupees.isBlank()) {
            throw new IllegalArgumentException("Money string cannot be blank");
        }
        try {
            return new Money(new BigDecimal(rupees.trim()));
        } catch (NumberFormatException ex) {
            throw new IllegalArgumentException("Invalid money value: " + rupees, ex);
        }
    }

    public static Money of(BigDecimal rupees) {
        return new Money(rupees);
    }

    public BigDecimal getAmount() {
        return amount;
    }

    public Money plus(Money other) {
        requireNonNull(other);
        return new Money(this.amount.add(other.amount));
    }

    public Money minus(Money other) {
        requireNonNull(other);
        if (this.amount.compareTo(other.amount) < 0) {
            throw new IllegalArgumentException("Insufficient money: " + this + " minus " + other);
        }
        return new Money(this.amount.subtract(other.amount));
    }

    public Money times(double factor) {
        if (Double.isNaN(factor) || Double.isInfinite(factor) || factor < 0) {
            throw new IllegalArgumentException("Invalid multiplier: " + factor);
        }
        return new Money(this.amount.multiply(BigDecimal.valueOf(factor)));
    }

    public Money percent(int pct) {
        if (pct < 0) {
            throw new IllegalArgumentException("Percent cannot be negative: " + pct);
        }
        BigDecimal result = this.amount
                .multiply(BigDecimal.valueOf(pct))
                .divide(HUNDRED, 2, RoundingMode.HALF_UP);
        return new Money(result);
    }

    public boolean isGreaterThan(Money other) {
        requireNonNull(other);
        return this.amount.compareTo(other.amount) > 0;
    }

    public boolean isLessThan(Money other) {
        requireNonNull(other);
        return this.amount.compareTo(other.amount) < 0;
    }

    public Money max(Money other) {
        requireNonNull(other);
        return this.amount.compareTo(other.amount) >= 0 ? this : other;
    }

    public Money min(Money other) {
        requireNonNull(other);
        return this.amount.compareTo(other.amount) <= 0 ? this : other;
    }

    public boolean isZero() {
        return this.amount.compareTo(BigDecimal.ZERO) == 0;
    }

    private static void requireNonNull(Money other) {
        if (other == null) {
            throw new IllegalArgumentException("Money operand cannot be null");
        }
    }

    @Override
    public int compareTo(Money other) {
        requireNonNull(other);
        return this.amount.compareTo(other.amount);
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (!(o instanceof Money other)) {
            return false;
        }
        return this.amount.compareTo(other.amount) == 0;
    }

    @Override
    public int hashCode() {
        return this.amount.stripTrailingZeros().hashCode();
    }

    @Override
    public String toString() {
        DecimalFormat df = new DecimalFormat("#,##0.00", DecimalFormatSymbols.getInstance(Locale.US));
        return "\u20B9" + df.format(amount);
    }
}
