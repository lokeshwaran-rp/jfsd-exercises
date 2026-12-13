package com.ridehailing.model.ride;

import com.ridehailing.exception.InvalidOtpException;
import com.ridehailing.exception.InvalidRideStatusException;
import com.ridehailing.model.common.Location;
import com.ridehailing.model.common.Money;
import com.ridehailing.model.payment.PaymentMethod;
import com.ridehailing.model.user.Captain;
import com.ridehailing.model.user.Customer;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Random;
import java.util.Set;

/**
 * Ride aggregate managing its guarded lifecycle strictly through explicit domain transition methods.
 */
public class Ride {

    private static int nextSequence = 5001;

    private final String id;
    private final RideRequest request;
    private final String otp;
    private final double surgeMultiplier;
    private final FareEstimate fareEstimate;

    private RideStatus status;
    private Captain captain;
    private LocalDateTime captainAssignedAt;
    private LocalDateTime captainEta;
    private LocalDateTime captainArrivedAt;
    private long waitingMinutes;

    private LocalDateTime startedAt;
    private LocalDateTime legStartTime;
    private Location legStartLocation;
    private Location currentTargetDrop;
    private long legExpectedMinutes;
    private LocalDateTime expectedDropTime;
    private LocalDateTime endedAt;
    private LocalDateTime completedAt;

    private boolean destinationChanged;
    private int wrongOtpAttempts;

    private final List<Location> routePoints = new ArrayList<>();
    private final List<TimelineEntry> timeline = new ArrayList<>();
    private final Set<String> excludedCaptainIds = new HashSet<>();

    private FareReceipt receipt;
    private PaymentMethod paymentMethodUsed;
    private CancellationReason cancellationReason;
    private CancellationReason.Party cancellationParty;
    private Money cancellationFee = Money.ZERO;

    private boolean customerRated;
    private boolean captainRated;

    public Ride(RideRequest request, double surgeMultiplier, FareEstimate fareEstimate, Random random) {
        if (request == null || fareEstimate == null || random == null) {
            throw new IllegalArgumentException("Ride constructor arguments cannot be null");
        }
        this.id = "RIDE-" + (nextSequence++);
        this.request = request;
        this.otp = String.format("%04d", 1000 + random.nextInt(9000));
        this.surgeMultiplier = surgeMultiplier;
        this.fareEstimate = fareEstimate;
        this.status = RideStatus.REQUESTED;
        this.routePoints.add(request.getPickup());
        this.currentTargetDrop = request.getDrop();
        recordTimeline(request.getRequestedTime(), "Ride requested (" + request.getPickup().getName()
                + " -> " + request.getDrop().getName() + ", " + request.getVehicleType().getDisplayName() + ")");
    }

    public String getId() {
        return id;
    }

    public RideRequest getRequest() {
        return request;
    }

    public double getSurgeMultiplier() {
        return surgeMultiplier;
    }

    public FareEstimate getFareEstimate() {
        return fareEstimate;
    }

    public RideStatus getStatus() {
        return status;
    }

    public Captain getCaptain() {
        return captain;
    }

    public LocalDateTime getCaptainAssignedAt() {
        return captainAssignedAt;
    }

    public LocalDateTime getCaptainEta() {
        return captainEta;
    }

    public LocalDateTime getCaptainArrivedAt() {
        return captainArrivedAt;
    }

    public long getWaitingMinutes() {
        return waitingMinutes;
    }

    public LocalDateTime getStartedAt() {
        return startedAt;
    }

    public LocalDateTime getExpectedDropTime() {
        return expectedDropTime;
    }

    public LocalDateTime getEndedAt() {
        return endedAt;
    }

    public LocalDateTime getCompletedAt() {
        return completedAt;
    }

    public boolean isDestinationChanged() {
        return destinationChanged;
    }

    public Location getCurrentTargetDrop() {
        return currentTargetDrop;
    }

    public FareReceipt getReceipt() {
        return receipt;
    }

    public PaymentMethod getPaymentMethodUsed() {
        return paymentMethodUsed;
    }

    public CancellationReason getCancellationReason() {
        return cancellationReason;
    }

    public CancellationReason.Party getCancellationParty() {
        return cancellationParty;
    }

    public Money getCancellationFee() {
        return cancellationFee;
    }

    public boolean isCustomerRated() {
        return customerRated;
    }

    public boolean isCaptainRated() {
        return captainRated;
    }

    public List<TimelineEntry> getTimeline() {
        return Collections.unmodifiableList(timeline);
    }

    public void excludeCaptain(Captain c) {
        if (c != null) {
            excludedCaptainIds.add(c.getId());
        }
    }

    public boolean isCaptainExcluded(Captain c) {
        return c != null && excludedCaptainIds.contains(c.getId());
    }

    public String revealOtpTo(Customer requester) {
        if (!request.getCustomer().equals(requester)) {
            throw new IllegalArgumentException("Only the ride's own customer may view the OTP");
        }
        return otp;
    }

    public void assignCaptain(Captain captain, LocalDateTime at, LocalDateTime eta)
            throws InvalidRideStatusException {
        if (this.status != RideStatus.REQUESTED) {
            throw new InvalidRideStatusException("Cannot assign captain in status " + this.status);
        }
        if (captain == null || at == null || eta == null) {
            throw new IllegalArgumentException("Captain, assignment time, and ETA are required");
        }
        if (captain.getVehicle().getType() != request.getVehicleType()) {
            throw new IllegalArgumentException("Captain vehicle " + captain.getVehicle().getType()
                    + " does not match requested " + request.getVehicleType());
        }
        if (eta.isBefore(at)) {
            throw new IllegalArgumentException("Captain ETA cannot be before assignment time");
        }
        this.captain = captain;
        this.captainAssignedAt = at;
        this.captainEta = eta;
        this.status = RideStatus.CAPTAIN_ASSIGNED;
        recordTimeline(at, "Assigned to captain " + captain.getName() + " (" + captain.getId()
                + "), ETA " + eta.toLocalTime());
    }

    public void markArrived(LocalDateTime at) throws InvalidRideStatusException {
        if (this.status != RideStatus.CAPTAIN_ASSIGNED) {
            throw new InvalidRideStatusException("Captain can arrive only from CAPTAIN_ASSIGNED, was " + this.status);
        }
        if (at == null) {
            throw new IllegalArgumentException("Arrival time cannot be null");
        }
        if (at.isBefore(this.captainEta)) {
            throw new InvalidRideStatusException("Captain cannot arrive before ETA (" + captainEta + "): no teleporting");
        }
        if (captain.getLocation() == null || !captain.getLocation().isWithinMeters(request.getPickup(), 100.0)) {
            throw new InvalidRideStatusException("Captain must be within 100m of pickup to mark arrived");
        }
        this.captainArrivedAt = at;
        this.status = RideStatus.CAPTAIN_ARRIVED;
        recordTimeline(at, "Captain arrived at pickup " + request.getPickup().getName());
    }

    public void start(String enteredOtp, LocalDateTime at, long estimatedMinutes)
            throws InvalidRideStatusException, InvalidOtpException {
        if (this.status != RideStatus.CAPTAIN_ARRIVED) {
            throw new InvalidRideStatusException("Ride can start only from CAPTAIN_ARRIVED, was " + this.status);
        }
        if (at == null || estimatedMinutes < 1) {
            throw new IllegalArgumentException("Valid start time and positive estimated minutes required");
        }
        if (!this.otp.equals(enteredOtp)) {
            this.wrongOtpAttempts++;
            int attemptsLeft = 3 - this.wrongOtpAttempts;
            if (attemptsLeft <= 0) {
                this.status = RideStatus.CANCELLED;
                this.cancellationReason = CancellationReason.OTP_FAILED;
                this.cancellationParty = CancellationReason.Party.SYSTEM;
                this.cancellationFee = Money.ZERO;
                if (this.captain != null) {
                    this.captain.finishRide(request.getPickup(), at);
                }
                recordTimeline(at, "Auto-cancelled due to 3 wrong OTP attempts (fee: " + Money.ZERO + ")");
                throw new InvalidOtpException("Invalid OTP — 3 failed attempts, ride auto-cancelled", 0);
            }
            recordTimeline(at, "Invalid OTP entered (" + attemptsLeft + " attempts left)");
            throw new InvalidOtpException("Invalid OTP — " + attemptsLeft + " attempts left", attemptsLeft);
        }

        this.waitingMinutes = Math.max(0L, Duration.between(this.captainArrivedAt, at).toMinutes());
        this.startedAt = at;
        this.legStartTime = at;
        this.legStartLocation = request.getPickup();
        this.currentTargetDrop = request.getDrop();
        this.legExpectedMinutes = estimatedMinutes;
        this.expectedDropTime = at.plusMinutes(estimatedMinutes);
        this.status = RideStatus.IN_PROGRESS;
        recordTimeline(at, "OTP verified; trip started (wait=" + waitingMinutes + " min, ETA "
                + expectedDropTime.toLocalTime() + ")");
    }

    public Location changeDestination(Location newDrop, LocalDateTime at, long newLegMinutes)
            throws InvalidRideStatusException {
        if (this.status != RideStatus.IN_PROGRESS) {
            throw new InvalidRideStatusException("Can change destination only while IN_PROGRESS");
        }
        if (this.destinationChanged) {
            throw new InvalidRideStatusException("Destination can only be changed once per ride");
        }
        if (newDrop == null || at == null || newLegMinutes < 1) {
            throw new IllegalArgumentException("Valid newDrop, time, and remaining minutes are required");
        }

        Location currentPos = interpolateCurrentPosition(at);
        this.routePoints.add(currentPos);
        this.legStartLocation = currentPos;
        this.legStartTime = at;
        this.currentTargetDrop = newDrop;
        this.legExpectedMinutes = newLegMinutes;
        this.expectedDropTime = at.plusMinutes(newLegMinutes);
        this.destinationChanged = true;
        recordTimeline(at, "Destination changed mid-trip from " + currentPos.getName() + " to " + newDrop.getName());
        return currentPos;
    }

    public Location endEarly(LocalDateTime at) throws InvalidRideStatusException {
        if (this.status != RideStatus.IN_PROGRESS) {
            throw new InvalidRideStatusException("Can end early only while IN_PROGRESS");
        }
        if (at == null) {
            throw new IllegalArgumentException("End-early time cannot be null");
        }
        Location stopPoint = interpolateCurrentPosition(at);
        this.routePoints.add(stopPoint);
        this.currentTargetDrop = stopPoint;
        this.expectedDropTime = at;
        this.endedAt = at;
        recordTimeline(at, "Trip ended early at " + stopPoint.getName());
        return stopPoint;
    }

    public void reachDestination(LocalDateTime at) throws InvalidRideStatusException {
        if (this.status != RideStatus.IN_PROGRESS) {
            throw new InvalidRideStatusException("Can reach destination only while IN_PROGRESS");
        }
        if (at == null) {
            throw new IllegalArgumentException("Arrival time cannot be null");
        }
        if (at.isBefore(this.expectedDropTime)) {
            throw new InvalidRideStatusException(
                    "Cannot arrive at destination before expected drop time " + expectedDropTime);
        }
        Location lastRecorded = this.routePoints.get(this.routePoints.size() - 1);
        if (!lastRecorded.equals(this.currentTargetDrop)) {
            this.routePoints.add(this.currentTargetDrop);
        }
        this.endedAt = at;
        recordTimeline(at, "Reached drop location " + this.currentTargetDrop.getName());
    }

    public void markPaymentPending(FareReceipt receipt, LocalDateTime at) throws InvalidRideStatusException {
        if (this.status != RideStatus.IN_PROGRESS && this.status != RideStatus.PAYMENT_PENDING) {
            throw new InvalidRideStatusException("Cannot mark PAYMENT_PENDING from status " + this.status);
        }
        if (receipt == null || at == null) {
            throw new IllegalArgumentException("Receipt and timestamp are required");
        }
        this.receipt = receipt;
        this.status = RideStatus.PAYMENT_PENDING;
        recordTimeline(at, "Payment failed -> PAYMENT_PENDING (amount due " + receipt.getTotal() + ")");
    }

    public void complete(FareReceipt receipt, PaymentMethod method, LocalDateTime at)
            throws InvalidRideStatusException {
        if (this.status != RideStatus.IN_PROGRESS && this.status != RideStatus.PAYMENT_PENDING) {
            throw new InvalidRideStatusException("Cannot complete ride from status " + this.status);
        }
        if (receipt == null || method == null || at == null) {
            throw new IllegalArgumentException("Receipt, payment method, and timestamp are required");
        }
        this.receipt = receipt;
        this.paymentMethodUsed = method;
        this.completedAt = at;
        this.status = RideStatus.COMPLETED;
        recordTimeline(at, "Payment " + method + " succeeded (" + receipt.getTotal() + ") -> COMPLETED");
    }

    public void cancel(CancellationReason reason, CancellationReason.Party party, Money fee, LocalDateTime at)
            throws InvalidRideStatusException {
        if (!this.status.canBeCancelled()) {
            throw new InvalidRideStatusException("Ride in status " + this.status + " cannot be cancelled");
        }
        if (reason == null || party == null || fee == null || at == null) {
            throw new IllegalArgumentException("Cancellation reason, party, fee, and time are required");
        }
        if (!reason.canBeUsedBy(party)) {
            throw new IllegalArgumentException("Reason " + reason + " cannot be used by party " + party);
        }
        this.cancellationReason = reason;
        this.cancellationParty = party;
        this.cancellationFee = fee;
        this.status = RideStatus.CANCELLED;
        recordTimeline(at, "Cancelled (" + reason + " by " + party + ", fee=" + fee + ")");
    }

    public void reopenForMatching(Captain previousCaptain, LocalDateTime at) throws InvalidRideStatusException {
        if (this.status != RideStatus.CAPTAIN_ASSIGNED && this.status != RideStatus.CAPTAIN_ARRIVED) {
            throw new InvalidRideStatusException("Cannot re-open ride from status " + this.status);
        }
        if (previousCaptain != null) {
            excludeCaptain(previousCaptain);
            previousCaptain.finishRide(previousCaptain.getLocation(), at);
        }
        this.captain = null;
        this.captainAssignedAt = null;
        this.captainEta = null;
        this.captainArrivedAt = null;
        this.status = RideStatus.REQUESTED;
        recordTimeline(at, "Captain cancelled -> returned to REQUESTED for matching");
    }

    public double actualDistanceKm() {
        if (routePoints.size() < 2) {
            return request.getPickup().distanceTo(currentTargetDrop);
        }
        double total = 0.0;
        for (int i = 0; i < routePoints.size() - 1; i++) {
            total += routePoints.get(i).distanceTo(routePoints.get(i + 1));
        }
        return total;
    }

    public long actualDurationMinutes() {
        if (startedAt == null || endedAt == null) {
            return 0L;
        }
        return Math.max(1L, Duration.between(startedAt, endedAt).toMinutes());
    }

    public void markCustomerRated() throws InvalidRideStatusException {
        if (this.status != RideStatus.COMPLETED) {
            throw new InvalidRideStatusException("Only COMPLETED rides can be rated");
        }
        if (this.customerRated) {
            throw new InvalidRideStatusException("Customer already rated this ride");
        }
        this.customerRated = true;
    }

    public void markCaptainRated() throws InvalidRideStatusException {
        if (this.status != RideStatus.COMPLETED) {
            throw new InvalidRideStatusException("Only COMPLETED rides can be rated");
        }
        if (this.captainRated) {
            throw new InvalidRideStatusException("Captain already rated on this ride");
        }
        this.captainRated = true;
    }

    public String timelineAsText() {
        StringBuilder sb = new StringBuilder("Timeline for " + id + ":\n");
        for (TimelineEntry entry : timeline) {
            sb.append("  ").append(entry).append("\n");
        }
        return sb.toString();
    }

    private Location interpolateCurrentPosition(LocalDateTime at) {
        if (at.isBefore(legStartTime)) {
            throw new IllegalArgumentException("Timestamp " + at + " cannot be before leg start " + legStartTime);
        }
        long elapsed = Duration.between(legStartTime, at).toMinutes();
        double fraction = legExpectedMinutes <= 0 ? 1.0 : Math.min(1.0, Math.max(0.1, (double) elapsed / legExpectedMinutes));
        return legStartLocation.pointTowards(currentTargetDrop, fraction,
                "En-route (" + legStartLocation.getName() + "->" + currentTargetDrop.getName() + ")");
    }

    private void recordTimeline(LocalDateTime at, String note) {
        timeline.add(new TimelineEntry(at, status, note));
    }

    @Override
    public final boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (!(o instanceof Ride other)) {
            return false;
        }
        return id.equals(other.id);
    }

    @Override
    public final int hashCode() {
        return Objects.hash(id);
    }
}
