package com.ridehailing.service;

import com.ridehailing.exception.CaptainBusyException;
import com.ridehailing.exception.InvalidRideStatusException;
import com.ridehailing.exception.NoCaptainAvailableException;
import com.ridehailing.model.common.Money;
import com.ridehailing.model.common.ServiceArea;
import com.ridehailing.model.payment.PaymentMethod;
import com.ridehailing.model.ride.CancellationReason;
import com.ridehailing.model.ride.Ride;
import com.ridehailing.model.ride.RideRequest;
import com.ridehailing.model.user.Captain;
import com.ridehailing.model.user.CaptainStatus;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * Matches rides to the nearest eligible captain using all 6 eligibility criteria and up to 3 offers.
 */
public class MatchingService {

    public static final double MATCH_RADIUS_KM = 7.5;
    public static final int MAX_REJECTIONS = 3;

    public String ineligibilityReason(Captain captain, RideRequest request, Ride ride, LocalDateTime now) {
        if (captain.getStatus() != CaptainStatus.AVAILABLE) {
            return switch (captain.getStatus()) {
                case KYC_PENDING -> "KYC pending";
                case OFFLINE -> "offline";
                case ON_RIDE -> "currently on ride " + captain.getCurrentRideId();
                case AVAILABLE -> null;
            };
        }
        if (captain.getAvailableFrom() != null && captain.getAvailableFrom().isAfter(now)) {
            return "busy until " + captain.getAvailableFrom().toLocalTime();
        }
        if (captain.getVehicle().getType() != request.getVehicleType()) {
            return "vehicle " + captain.getVehicle().getType() + " != " + request.getVehicleType();
        }
        double distanceKm = captain.getLocation().distanceTo(request.getPickup());
        if (distanceKm > MATCH_RADIUS_KM) {
            return String.format("too far (%.1f km at %s)", distanceKm, captain.getLocation().getName());
        }
        if (request.getPaymentMethod() == PaymentMethod.CASH && captain.isBlockedForCash()) {
            return "blocked for cash rides (owes " + captain.getDuesOwed() + ")";
        }
        if (ride != null && ride.isCaptainExcluded(captain)) {
            return "already rejected or cancelled this ride";
        }
        return null;
    }

    public List<String> dispatch(Ride ride, List<Captain> captains, LocalDateTime now)
            throws NoCaptainAvailableException, InvalidRideStatusException, CaptainBusyException {
        RideRequest req = ride.getRequest();
        double plannedKm = req.getPickup().distanceTo(req.getDrop());

        List<Captain> eligible = new ArrayList<>();
        List<String> offerLog = new ArrayList<>();

        for (Captain captain : captains) {
            String reason = ineligibilityReason(captain, req, ride, now);
            if (reason == null) {
                eligible.add(captain);
            } else {
                offerLog.add("  Skipped " + captain.getId() + " (" + captain.getName() + "): " + reason);
            }
        }

        eligible.sort(Comparator
                .comparingDouble((Captain c) -> c.getLocation().distanceTo(req.getPickup()))
                .thenComparing(Captain::getId));

        int rejections = 0;
        for (Captain candidate : eligible) {
            candidate.recordOfferReceived();
            double awayKm = candidate.getLocation().distanceTo(req.getPickup());
            if (plannedKm > candidate.getMaxPreferredTripKm()) {
                rejections++;
                ride.excludeCaptain(candidate);
                offerLog.add(String.format("  Offered %s (%s, %.2f km away) -> REJECTED (trip %.1f km > max %.1f km)",
                        candidate.getId(), candidate.getName(), awayKm, plannedKm, candidate.getMaxPreferredTripKm()));
                if (rejections >= MAX_REJECTIONS) {
                    break;
                }
                continue;
            }

            boolean peak = ServiceArea.isPeakHour(now);
            boolean congested = ServiceArea.isCongestedZone(candidate.getLocation())
                    || ServiceArea.isCongestedZone(req.getPickup());
            long pickupEtaMin = Math.max(2L, candidate.getVehicle().travelMinutes(awayKm, peak, congested));
            LocalDateTime eta = now.plusMinutes(pickupEtaMin);

            candidate.acceptRide(ride.getId(), now);
            ride.assignCaptain(candidate, now, eta);
            offerLog.add(String.format("  Offered %s (%s, %.2f km away) -> ACCEPTED (ETA %s, %d min)",
                    candidate.getId(), candidate.getName(), awayKm, eta.toLocalTime(), pickupEtaMin));
            return offerLog;
        }

        ride.cancel(CancellationReason.NO_CAPTAIN_AVAILABLE, CancellationReason.Party.SYSTEM, Money.ZERO, now);
        throw new NoCaptainAvailableException("No eligible captain accepted ride " + ride.getId()
                + " (rejections=" + rejections + ", checked=" + offerLog.size() + ")");
    }
}
