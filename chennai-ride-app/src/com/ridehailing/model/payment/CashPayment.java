package com.ridehailing.model.payment;

import com.ridehailing.model.common.Money;
import com.ridehailing.model.user.Captain;

/**
 * Cash collection at drop-off; narrows pay() to declare zero checked exceptions.
 */
public class CashPayment implements Payable {

    private final Captain captain;
    private PaymentStatus status = PaymentStatus.NOT_ATTEMPTED;
    private String message = "Not attempted";

    public CashPayment(Captain captain) {
        if (captain == null) {
            throw new IllegalArgumentException("Captain is required for cash collection");
        }
        this.captain = captain;
    }

    @Override
    public PaymentStatus pay(Money amount) {
        if (status != PaymentStatus.NOT_ATTEMPTED) {
            throw new IllegalStateException("Payment object has already been used");
        }
        if (amount == null) {
            throw new IllegalArgumentException("Amount cannot be null");
        }
        this.status = PaymentStatus.SUCCESS;
        this.message = "Cash " + amount + " collected by " + captain.getName() + " (" + captain.getId() + ")";
        return status;
    }

    @Override
    public PaymentMethod method() {
        return PaymentMethod.CASH;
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
