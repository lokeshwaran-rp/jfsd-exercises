package com.ridehailing.service;

import com.ridehailing.model.common.Location;
import com.ridehailing.model.common.Money;
import com.ridehailing.model.common.ServiceArea;
import com.ridehailing.model.ride.FareEstimate;
import com.ridehailing.model.ride.FareReceipt;
import com.ridehailing.model.ride.OutstandingFee;
import com.ridehailing.model.ride.Ride;
import com.ridehailing.model.user.Captain;
import com.ridehailing.model.user.CaptainStatus;
import com.ridehailing.model.vehicle.Auto;
import com.ridehailing.model.vehicle.Bike;
import com.ridehailing.model.vehicle.CabEconomy;
import com.ridehailing.model.vehicle.CabPremium;
import com.ridehailing.model.vehicle.Vehicle;
import com.ridehailing.model.vehicle.VehicleType;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/**
 * Computes surge multipliers, pre-ride fare estimates for all 4 vehicle types, and itemised final receipts.
 */
public class FareService {

    public static final String COUPON_FIRSTRIDE = "FIRSTRIDE";
    public static final Money COUPON_DISCOUNT = Money.of(50);
    public static final Money COUPON_MIN_TRIP_FARE = Money.of(100);
    public static final int NIGHT_SURCHARGE_PERCENT = 20;
    public static final int FREE_WAITING_MINUTES = 3;
    public static final double SUPPLY_DEMAND_RADIUS_KM = 7.5;

    private final Map<VehicleType, Vehicle> rateTemplates = new EnumMap<>(VehicleType.class);

    public FareService() {
        rateTemplates.put(VehicleType.BIKE, new Bike("TN-01-AA-0001", "Template Bike"));
        rateTemplates.put(VehicleType.AUTO, new Auto("TN-01-AA-0002", "Template Auto"));
        rateTemplates.put(VehicleType.CAB_ECONOMY, new CabEconomy("TN-01-AA-0003", "Template Economy"));
        rateTemplates.put(VehicleType.CAB_PREMIUM, new CabPremium("TN-01-AA-0004", "Template Premium"));
    }

    public boolean isValidCoupon(String couponCode) {
        return COUPON_FIRSTRIDE.equalsIgnoreCase(couponCode);
    }

    public double calculateSurge(Location pickup, LocalDateTime at,
                                 int openRequestsNearPickup, int freeCaptainsNearPickup) {
        if (openRequestsNearPickup < 0 || freeCaptainsNearPickup < 0) {
            throw new IllegalArgumentException("Demand and supply counts cannot be negative");
        }
        double surge = 1.0;
        if (ServiceArea.isPeakHour(at)) {
            surge += 0.1;
            if (ServiceArea.isHotspot(pickup)) {
                surge += 0.3;
            }
        }
        int demand = openRequestsNearPickup + 1;
        int supply = freeCaptainsNearPickup;
        if (supply == 0) {
            surge += 0.5;
        } else if (demand > supply) {
            surge += 0.25 * (demand - supply) / supply;
        }
        double rounded = BigDecimal.valueOf(surge).setScale(1, RoundingMode.HALF_UP).doubleValue();
        return Math.min(2.0, rounded);
    }

    public double computeSurgeForRide(Location pickup, VehicleType type, LocalDateTime at,
                                      List<Ride> activeRides, List<Captain> captains) {
        int openRequests = 0;
        for (Ride ride : activeRides) {
            if (ride.getStatus().isActive()
                    && ride.getRequest().getPickup().isWithinKm(pickup, SUPPLY_DEMAND_RADIUS_KM)) {
                openRequests++;
            }
        }
        int freeCaptains = 0;
        for (Captain captain : captains) {
            if (captain.getStatus() == CaptainStatus.AVAILABLE
                    && captain.getVehicle().getType() == type
                    && captain.getLocation() != null
                    && captain.getLocation().isWithinKm(pickup, SUPPLY_DEMAND_RADIUS_KM)) {
                freeCaptains++;
            }
        }
        return calculateSurge(pickup, at, openRequests, freeCaptains);
    }

    public List<FareEstimate> estimateAll(Location pickup, Location drop, LocalDateTime at,
                                          List<Ride> activeRides, List<Captain> captains) {
        List<FareEstimate> list = new ArrayList<>();
        for (VehicleType type : VehicleType.values()) {
            double surge = computeSurgeForRide(pickup, type, at, activeRides, captains);
            list.add(estimate(type, pickup, drop, at, surge));
        }
        return list;
    }

    public FareEstimate estimate(VehicleType type, Location pickup, Location drop, LocalDateTime at, double surge) {
        Vehicle template = rateTemplates.get(type);
        double km = pickup.distanceTo(drop);
        boolean peak = ServiceArea.isPeakHour(at);
        boolean congested = ServiceArea.isCongestedZone(pickup) || ServiceArea.isCongestedZone(drop);
        long minutes = template.travelMinutes(km, peak, congested);
        Money base = template.calculateBaseFare(km, minutes);
        Money surgeCharge = surge > 1.0 ? base.times(surge - 1.0) : Money.ZERO;
        Money nightCharge = ServiceArea.isNightHour(at)
                ? base.plus(surgeCharge).percent(NIGHT_SURCHARGE_PERCENT)
                : Money.ZERO;
        Money sub = base.plus(surgeCharge).plus(nightCharge);
        Money gst = sub.percent(FareReceipt.GST_PERCENT);
        return new FareEstimate(type, km, minutes, surge, base, surgeCharge, gst, sub.plus(gst));
    }

    public FareReceipt buildReceipt(Vehicle vehicle,
                                    double actualDistanceKm,
                                    long durationMinutes,
                                    long waitingMinutes,
                                    double surgeMultiplier,
                                    boolean nightHour,
                                    String couponCode,
                                    Money previousFees) {
        Money fareBeforeSurge = vehicle.calculateBaseFare(actualDistanceKm, durationMinutes);
        Money waitingCharge = Money.of(Math.max(0L, waitingMinutes - FREE_WAITING_MINUTES));
        Money surgeCharge = surgeMultiplier > 1.0
                ? fareBeforeSurge.times(surgeMultiplier - 1.0)
                : Money.ZERO;
        Money nightCharge = nightHour
                ? fareBeforeSurge.plus(surgeCharge).percent(NIGHT_SURCHARGE_PERCENT)
                : Money.ZERO;
        Money tripFare = fareBeforeSurge.plus(waitingCharge).plus(surgeCharge).plus(nightCharge);

        Money discount = Money.ZERO;
        String appliedCoupon = null;
        if (COUPON_FIRSTRIDE.equalsIgnoreCase(couponCode) && !tripFare.isLessThan(COUPON_MIN_TRIP_FARE)) {
            Money minFare = vehicle.minimumFare();
            Money reducible = tripFare.isGreaterThan(minFare) ? tripFare.minus(minFare) : Money.ZERO;
            discount = COUPON_DISCOUNT.min(reducible);
            appliedCoupon = COUPON_FIRSTRIDE;
        }

        Money prev = previousFees != null ? previousFees : Money.ZERO;
        return new FareReceipt(actualDistanceKm, durationMinutes, waitingMinutes, surgeMultiplier,
                fareBeforeSurge, waitingCharge, surgeCharge, nightCharge, appliedCoupon, discount, prev);
    }

    public FareReceipt buildReceiptForRide(Ride ride, List<OutstandingFee> feesToInclude, boolean applyCoupon) {
        Money previousFees = Money.ZERO;
        for (OutstandingFee fee : feesToInclude) {
            previousFees = previousFees.plus(fee.getAmount());
        }
        String coupon = applyCoupon ? ride.getRequest().getCouponCode() : null;
        boolean nightHour = ServiceArea.isNightHour(ride.getStartedAt());
        return buildReceipt(
                ride.getCaptain().getVehicle(),
                ride.actualDistanceKm(),
                ride.actualDurationMinutes(),
                ride.getWaitingMinutes(),
                ride.getSurgeMultiplier(),
                nightHour,
                coupon,
                previousFees
        );
    }
}
