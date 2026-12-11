package com.ridehailing.service;

import com.ridehailing.exception.RideHailingException;
import com.ridehailing.model.common.Money;
import com.ridehailing.model.payment.Payable;
import com.ridehailing.model.payment.PaymentStatus;

/**
 * Processes payments via dynamic dispatch on Payable. Never checks concrete payment classes with instanceof.
 */
public class PaymentService {

    public PaymentStatus collect(Payable payable, Money amount) throws RideHailingException {
        if (payable == null || amount == null) {
            throw new IllegalArgumentException("Payable and amount are required");
        }
        return payable.pay(amount);
    }
}
