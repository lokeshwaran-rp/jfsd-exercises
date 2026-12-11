package com.ridehailing.model.ride;

import com.ridehailing.model.common.Money;

/**
 * Immutable itemised receipt that computes tripFare, subtotal, GST (5%), and total from its line items.
 */
public final class FareReceipt {

    public static final int GST_PERCENT = 5;

    private final double actualDistanceKm;
    private final long durationMinutes;
    private final long waitingMinutes;
    private final double surgeMultiplier;
    private final Money fareBeforeSurge;
    private final Money waitingCharge;
    private final Money surgeCharge;
    private final Money nightCharge;
    private final Money tripFare;
    private final String couponCode;
    private final Money couponDiscount;
    private final Money previousFees;
    private final Money subtotal;
    private final Money gst;
    private final Money total;

    public FareReceipt(double actualDistanceKm,
                       long durationMinutes,
                       long waitingMinutes,
                       double surgeMultiplier,
                       Money fareBeforeSurge,
                       Money waitingCharge,
                       Money surgeCharge,
                       Money nightCharge,
                       String couponCode,
                       Money couponDiscount,
                       Money previousFees) {
        if (fareBeforeSurge == null || waitingCharge == null || surgeCharge == null
                || nightCharge == null || couponDiscount == null || previousFees == null) {
            throw new IllegalArgumentException("Receipt line items cannot be null");
        }
        this.actualDistanceKm = actualDistanceKm;
        this.durationMinutes = durationMinutes;
        this.waitingMinutes = waitingMinutes;
        this.surgeMultiplier = surgeMultiplier;
        this.fareBeforeSurge = fareBeforeSurge;
        this.waitingCharge = waitingCharge;
        this.surgeCharge = surgeCharge;
        this.nightCharge = nightCharge;
        this.tripFare = fareBeforeSurge.plus(waitingCharge).plus(surgeCharge).plus(nightCharge);
        this.couponCode = couponCode;
        this.couponDiscount = couponDiscount;
        this.previousFees = previousFees;
        this.subtotal = this.tripFare.minus(couponDiscount).plus(previousFees);
        this.gst = this.subtotal.percent(GST_PERCENT);
        this.total = this.subtotal.plus(this.gst);
    }

    public double getActualDistanceKm() {
        return actualDistanceKm;
    }

    public long getDurationMinutes() {
        return durationMinutes;
    }

    public long getWaitingMinutes() {
        return waitingMinutes;
    }

    public double getSurgeMultiplier() {
        return surgeMultiplier;
    }

    public Money getFareBeforeSurge() {
        return fareBeforeSurge;
    }

    public Money getWaitingCharge() {
        return waitingCharge;
    }

    public Money getSurgeCharge() {
        return surgeCharge;
    }

    public Money getNightCharge() {
        return nightCharge;
    }

    public Money getTripFare() {
        return tripFare;
    }

    public String getCouponCode() {
        return couponCode;
    }

    public Money getCouponDiscount() {
        return couponDiscount;
    }

    public Money getPreviousFees() {
        return previousFees;
    }

    public Money getRideAmountNetOfCoupon() {
        return tripFare.minus(couponDiscount);
    }

    public Money getSubtotal() {
        return subtotal;
    }

    public Money getGst() {
        return gst;
    }

    public Money getTotal() {
        return total;
    }

    public String formatText() {
        StringBuilder sb = new StringBuilder();
        sb.append(String.format("  Distance / Time   : %.2f km, %d min (wait %d min, surge %.1fx)%n",
                actualDistanceKm, durationMinutes, waitingMinutes, surgeMultiplier));
        sb.append(String.format("  Fare before surge : %s%n", fareBeforeSurge));
        sb.append(String.format("  Waiting charge    : %s%n", waitingCharge));
        sb.append(String.format("  Surge charge      : %s%n", surgeCharge));
        sb.append(String.format("  Night charge      : %s%n", nightCharge));
        sb.append(String.format("  Trip fare         : %s%n", tripFare));
        if (!couponDiscount.isZero()) {
            sb.append(String.format("  Coupon (%s)  : -%s%n", couponCode, couponDiscount));
        }
        if (!previousFees.isZero()) {
            sb.append(String.format("  Previous fees     : %s%n", previousFees));
        }
        sb.append(String.format("  Subtotal          : %s%n", subtotal));
        sb.append(String.format("  GST (%d%%)          : %s%n", GST_PERCENT, gst));
        sb.append(String.format("  TOTAL             : %s", total));
        return sb.toString();
    }
}
