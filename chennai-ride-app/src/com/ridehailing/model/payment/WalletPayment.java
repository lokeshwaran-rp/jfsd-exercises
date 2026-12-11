package com.ridehailing.model.payment;

import com.ridehailing.exception.InsufficientWalletBalanceException;
import com.ridehailing.model.common.Money;
import com.ridehailing.model.user.Customer;

/**
 * Debits the customer wallet; narrows pay() checked exception to InsufficientWalletBalanceException.
 */
public class WalletPayment implements Payable {

    private final Customer customer;
    private PaymentStatus status = PaymentStatus.NOT_ATTEMPTED;
    private String message = "Not attempted";

    public WalletPayment(Customer customer) {
        if (customer == null) {
            throw new IllegalArgumentException("Customer is required for wallet payment");
        }
        this.customer = customer;
    }

    @Override
    public PaymentStatus pay(Money amount) throws InsufficientWalletBalanceException {
        if (status != PaymentStatus.NOT_ATTEMPTED) {
            throw new IllegalStateException("Payment object has already been used");
        }
        if (amount == null) {
            throw new IllegalArgumentException("Amount cannot be null");
        }
        try {
            customer.debitWallet(amount);
            this.status = PaymentStatus.SUCCESS;
            this.message = "Wallet debited " + amount + "; remaining balance " + customer.getWalletBalance();
            return status;
        } catch (InsufficientWalletBalanceException ex) {
            this.status = PaymentStatus.FAILED;
            this.message = ex.getMessage();
            throw ex;
        }
    }

    @Override
    public PaymentMethod method() {
        return PaymentMethod.WALLET;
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
