package com.ridehailing.service;

import com.ridehailing.model.common.Money;
import com.ridehailing.model.payment.PaymentMethod;
import com.ridehailing.model.ride.FareReceipt;
import com.ridehailing.model.ride.OutstandingFee;
import com.ridehailing.model.ride.Ride;
import com.ridehailing.model.user.Captain;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Tracks per-captain earnings, platform commissions, GST, cash vs digital collections, and accounting balance.
 */
public class EarningsService {

    public static final int COMMISSION_PERCENT = 20;

    public static final class DayEarnings {
        private final Captain captain;
        private int ridesCompleted;
        private Money netEarnings = Money.ZERO;
        private Money cashCollected = Money.ZERO;

        public DayEarnings(Captain captain) {
            this.captain = captain;
        }

        public Captain getCaptain() {
            return captain;
        }

        public int getRidesCompleted() {
            return ridesCompleted;
        }

        public Money getNetEarnings() {
            return netEarnings;
        }

        public Money getCashCollected() {
            return cashCollected;
        }

        private void addRideEarning(Money earning, boolean cash, Money totalCashReceived) {
            this.ridesCompleted++;
            this.netEarnings = this.netEarnings.plus(earning);
            if (cash) {
                this.cashCollected = this.cashCollected.plus(totalCashReceived);
            }
        }

        private void addFeeEarning(Money feeEarning) {
            this.netEarnings = this.netEarnings.plus(feeEarning);
        }
    }

    private final Map<String, DayEarnings> ledger = new LinkedHashMap<>();
    private Money totalPaidByCustomers = Money.ZERO;
    private Money totalCaptainEarnings = Money.ZERO;
    private Money totalPlatformCommission = Money.ZERO;
    private Money totalGst = Money.ZERO;
    private Money totalCashCollected = Money.ZERO;
    private Money totalDigitalCollected = Money.ZERO;

    public void recordPayment(Ride ride, List<OutstandingFee> settledFees, PaymentMethod method) {
        FareReceipt receipt = ride.getReceipt();
        Captain rideCaptain = ride.getCaptain();

        Money rideNet = receipt.getRideAmountNetOfCoupon();
        Money rideCommission = rideNet.percent(COMMISSION_PERCENT);
        Money rideCaptainShare = rideNet.minus(rideCommission);

        boolean isCash = (method == PaymentMethod.CASH);
        ledgerFor(rideCaptain).addRideEarning(rideCaptainShare, isCash, receipt.getTotal());

        Money feeCommissions = Money.ZERO;
        Money feeCaptainShares = Money.ZERO;
        for (OutstandingFee fee : settledFees) {
            Money feeComm = fee.getAmount().percent(COMMISSION_PERCENT);
            Money feeShare = fee.getAmount().minus(feeComm);
            ledgerFor(fee.getBeneficiaryCaptain()).addFeeEarning(feeShare);
            feeCommissions = feeCommissions.plus(feeComm);
            feeCaptainShares = feeCaptainShares.plus(feeShare);
        }

        totalPaidByCustomers = totalPaidByCustomers.plus(receipt.getTotal());
        totalCaptainEarnings = totalCaptainEarnings.plus(rideCaptainShare).plus(feeCaptainShares);
        totalPlatformCommission = totalPlatformCommission.plus(rideCommission).plus(feeCommissions);
        totalGst = totalGst.plus(receipt.getGst());

        if (isCash) {
            totalCashCollected = totalCashCollected.plus(receipt.getTotal());
            Money owesToPlatform = receipt.getTotal().minus(rideCaptainShare);
            rideCaptain.addDues(owesToPlatform);
        } else {
            totalDigitalCollected = totalDigitalCollected.plus(receipt.getTotal());
        }
    }

    public DayEarnings ledgerFor(Captain captain) {
        return ledger.computeIfAbsent(captain.getId(), k -> new DayEarnings(captain));
    }

    public Map<String, DayEarnings> getLedger() {
        return Map.copyOf(ledger);
    }

    public Money getTotalPaidByCustomers() {
        return totalPaidByCustomers;
    }

    public Money getTotalCaptainEarnings() {
        return totalCaptainEarnings;
    }

    public Money getTotalPlatformCommission() {
        return totalPlatformCommission;
    }

    public Money getTotalGst() {
        return totalGst;
    }

    public Money getTotalCashCollected() {
        return totalCashCollected;
    }

    public Money getTotalDigitalCollected() {
        return totalDigitalCollected;
    }

    public boolean isBalanced() {
        Money splitSum = totalCaptainEarnings.plus(totalPlatformCommission).plus(totalGst);
        Money channelSum = totalCashCollected.plus(totalDigitalCollected);
        return totalPaidByCustomers.equals(splitSum) && totalPaidByCustomers.equals(channelSum);
    }

    public String formatEndOfDayReport(List<Captain> allCaptains) {
        StringBuilder sb = new StringBuilder();
        sb.append("=== END-OF-DAY EARNINGS REPORT ===\n");
        for (Captain c : allCaptains) {
            DayEarnings e = ledger.get(c.getId());
            int rides = e == null ? 0 : e.getRidesCompleted();
            Money earned = e == null ? Money.ZERO : e.getNetEarnings();
            Money cash = e == null ? Money.ZERO : e.getCashCollected();
            sb.append(String.format("  %-8s %-16s (%-11s) | rides=%d | earned=%-10s | cash=%-10s | duesOwed=%-9s | accept=%.1f%% | rating=%.2f%n",
                    c.getId(), c.getName(), c.getVehicle().getType().getDisplayName(),
                    rides, earned, cash, c.getDuesOwed(), c.getAcceptanceRate(), c.getAverageRating()));
        }
        sb.append("----------------------------------\n");
        sb.append(String.format("  Total paid by customers : %s%n", totalPaidByCustomers));
        sb.append(String.format("  Captain earnings        : %s%n", totalCaptainEarnings));
        sb.append(String.format("  Platform commission     : %s%n", totalPlatformCommission));
        sb.append(String.format("  GST collected           : %s%n", totalGst));
        sb.append(String.format("  Cash collected          : %s%n", totalCashCollected));
        sb.append(String.format("  Digital collected       : %s%n", totalDigitalCollected));
        sb.append(String.format("  Books balanced          : %s%n", isBalanced() ? "YES" : "NO"));
        return sb.toString();
    }
}
