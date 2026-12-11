package com.ridehailing.model.ride;

import com.ridehailing.model.common.Money;
import com.ridehailing.model.vehicle.VehicleType;

public final class FareEstimate {

    private final VehicleType vehicleType;
    private final double distanceKm;
    private final long estimatedMinutes;
    private final double surgeMultiplier;
    private final Money fareBeforeSurge;
    private final Money surgeCharge;
    private final Money gst;
    private final Money totalEstimate;

    public FareEstimate(VehicleType vehicleType, double distanceKm, long estimatedMinutes,
                        double surgeMultiplier, Money fareBeforeSurge, Money surgeCharge,
                        Money gst, Money totalEstimate) {
        this.vehicleType = vehicleType;
        this.distanceKm = distanceKm;
        this.estimatedMinutes = estimatedMinutes;
        this.surgeMultiplier = surgeMultiplier;
        this.fareBeforeSurge = fareBeforeSurge;
        this.surgeCharge = surgeCharge;
        this.gst = gst;
        this.totalEstimate = totalEstimate;
    }

    public VehicleType getVehicleType() {
        return vehicleType;
    }

    public double getDistanceKm() {
        return distanceKm;
    }

    public long getEstimatedMinutes() {
        return estimatedMinutes;
    }

    public double getSurgeMultiplier() {
        return surgeMultiplier;
    }

    public Money getFareBeforeSurge() {
        return fareBeforeSurge;
    }

    public Money getSurgeCharge() {
        return surgeCharge;
    }

    public Money getGst() {
        return gst;
    }

    public Money getTotalEstimate() {
        return totalEstimate;
    }

    @Override
    public String toString() {
        return String.format("%-12s | %.2f km | %2d min | surge %.1fx | est %s (incl. GST %s)",
                vehicleType.getDisplayName(), distanceKm, estimatedMinutes, surgeMultiplier, totalEstimate, gst);
    }
}
