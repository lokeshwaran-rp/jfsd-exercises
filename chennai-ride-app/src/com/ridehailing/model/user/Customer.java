package com.ridehailing.model.user;

import com.ridehailing.exception.InsufficientWalletBalanceException;
import com.ridehailing.model.common.Location;
import com.ridehailing.model.common.Money;
import com.ridehailing.model.ride.OutstandingFee;
import com.ridehailing.model.ride.Ride;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

public class Customer extends User {

    private static final Money MAX_WALLET_TOPUP = Money.of(10_000);
    private static int nextSequence = 1001;

    private final String upiId;
    private Money walletBalance;
    private final List<Ride> rideHistory = new ArrayList<>();
    private final List<OutstandingFee> outstandingFees = new ArrayList<>();
    private final Set<String> usedCoupons = new HashSet<>();

    public Customer(String name, String phone, Location initialLocation, String upiId) {
        this(name, phone, initialLocation, upiId, Money.ZERO);
    }

    public Customer(String name, String phone, Location initialLocation, String upiId, Money openingWallet) {
        super("CUS-" + (nextSequence++), name, phone, initialLocation, 0, 0);
        if (upiId == null || !upiId.contains("@")) {
            throw new IllegalArgumentException("UPI ID must contain '@': " + upiId);
        }
        if (openingWallet == null) {
            throw new IllegalArgumentException("Opening wallet balance cannot be null");
        }
        this.upiId = upiId.trim();
        this.walletBalance = openingWallet;
    }

    @Override
    public String getRole() {
        return "CUSTOMER";
    }

    public String getUpiId() {
        return upiId;
    }

    public Money getWalletBalance() {
        return walletBalance;
    }

    public void topUpWallet(Money amount) {
        if (amount == null || amount.isZero()) {
            throw new IllegalArgumentException("Top-up amount must be positive");
        }
        if (amount.isGreaterThan(MAX_WALLET_TOPUP)) {
            throw new IllegalArgumentException("Top-up amount cannot exceed " + MAX_WALLET_TOPUP);
        }
        this.walletBalance = this.walletBalance.plus(amount);
    }

    public void debitWallet(Money amount) throws InsufficientWalletBalanceException {
        if (amount == null) {
            throw new IllegalArgumentException("Debit amount cannot be null");
        }
        if (this.walletBalance.isLessThan(amount)) {
            throw new InsufficientWalletBalanceException(this.walletBalance, amount);
        }
        this.walletBalance = this.walletBalance.minus(amount);
    }

    public void addRideToHistory(Ride ride) {
        if (ride == null) {
            throw new IllegalArgumentException("Ride cannot be null");
        }
        if (!this.rideHistory.contains(ride)) {
            this.rideHistory.add(ride);
        }
    }

    public List<Ride> getRideHistory() {
        return Collections.unmodifiableList(rideHistory);
    }

    public void addOutstandingFee(OutstandingFee fee) {
        if (fee == null) {
            throw new IllegalArgumentException("OutstandingFee cannot be null");
        }
        this.outstandingFees.add(fee);
    }

    public List<OutstandingFee> getOutstandingFees() {
        return Collections.unmodifiableList(outstandingFees);
    }

    public Money getTotalOutstandingFees() {
        Money total = Money.ZERO;
        for (OutstandingFee fee : outstandingFees) {
            total = total.plus(fee.getAmount());
        }
        return total;
    }

    public List<OutstandingFee> clearOutstandingFees() {
        List<OutstandingFee> snapshot = List.copyOf(outstandingFees);
        outstandingFees.clear();
        return snapshot;
    }

    public boolean hasUsedCoupon(String couponCode) {
        if (couponCode == null) {
            return false;
        }
        return usedCoupons.contains(couponCode.trim().toUpperCase());
    }

    public void markCouponUsed(String couponCode) {
        if (couponCode != null && !couponCode.isBlank()) {
            usedCoupons.add(couponCode.trim().toUpperCase());
        }
    }

    public void updateLocation(Location location) {
        moveTo(location);
    }
}
