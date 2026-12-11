package com.ridehailing.model.ride;

import com.ridehailing.model.common.Money;
import com.ridehailing.model.user.Captain;

/**
 * Unpaid cancellation or no-show fee attached to a customer and paid to the affected captain on the next ride.
 */
public final class OutstandingFee {

    private final Money amount;
    private final Captain beneficiaryCaptain;
    private final String reason;
    private final String sourceRideId;

    public OutstandingFee(Money amount, Captain beneficiaryCaptain, String reason, String sourceRideId) {
        if (amount == null || amount.isZero()) {
            throw new IllegalArgumentException("Outstanding fee amount must be positive");
        }
        if (beneficiaryCaptain == null) {
            throw new IllegalArgumentException("Beneficiary captain is required");
        }
        this.amount = amount;
        this.beneficiaryCaptain = beneficiaryCaptain;
        this.reason = reason;
        this.sourceRideId = sourceRideId;
    }

    public Money getAmount() {
        return amount;
    }

    public Captain getBeneficiaryCaptain() {
        return beneficiaryCaptain;
    }

    public String getReason() {
        return reason;
    }

    public String getSourceRideId() {
        return sourceRideId;
    }

    @Override
    public String toString() {
        return reason + ": " + amount + " owed to " + beneficiaryCaptain.getName() + " (" + sourceRideId + ")";
    }
}
