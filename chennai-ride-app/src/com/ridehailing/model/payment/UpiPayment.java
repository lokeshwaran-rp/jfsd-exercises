package com.ridehailing.model.payment;

import com.ridehailing.model.common.Money;
import java.time.LocalDateTime;
import java.util.Random;

/**
 * UPI payment with bank outage-window simulation and deterministic 12-digit reference.
 * Narrows pay() to declare zero checked exceptions.
 */
public class UpiPayment implements Payable {

    private final String upiId;
    private final LocalDateTime attemptTime;
    private final LocalDateTime outageStart;
    private final LocalDateTime outageEnd;
    private final Random random;
    private PaymentStatus status = PaymentStatus.NOT_ATTEMPTED;
    private String message = "Not attempted";

    public UpiPayment(String upiId, LocalDateTime attemptTime, Random random) {
        this(upiId, attemptTime, null, null, random);
    }

    public UpiPayment(String upiId, LocalDateTime attemptTime, LocalDateTime outageStart,
                      LocalDateTime outageEnd, Random random) {
        if (upiId == null || !upiId.contains("@")) {
            throw new IllegalArgumentException("Valid UPI ID required: " + upiId);
        }
        if (attemptTime == null || random == null) {
            throw new IllegalArgumentException("Attempt time and Random are required");
        }
        this.upiId = upiId;
        this.attemptTime = attemptTime;
        this.outageStart = outageStart;
        this.outageEnd = outageEnd;
        this.random = random;
    }

    @Override
    public PaymentStatus pay(Money amount) {
        if (status != PaymentStatus.NOT_ATTEMPTED) {
            throw new IllegalStateException("Payment object has already been used");
        }
        if (amount == null) {
            throw new IllegalArgumentException("Amount cannot be null");
        }
        if (isDuringOutage()) {
            this.status = PaymentStatus.FAILED;
            this.message = "UPI bank outage for " + upiId + " at " + attemptTime;
            return status;
        }
        long refNum = 100_000_000_000L + (Math.abs(random.nextLong()) % 900_000_000_000L);
        this.status = PaymentStatus.SUCCESS;
        this.message = "UPI payment " + amount + " from " + upiId + " succeeded (Ref: " + refNum + ")";
        return status;
    }

    private boolean isDuringOutage() {
        if (outageStart == null || outageEnd == null) {
            return false;
        }
        return !attemptTime.isBefore(outageStart) && !attemptTime.isAfter(outageEnd);
    }

    @Override
    public PaymentMethod method() {
        return PaymentMethod.UPI;
    }

    @Override
    public PaymentStatus status() {
        return status;
    }

    @Override
    public String resultMessage() {
        return message;
    }
}
