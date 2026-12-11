package com.ridehailing.model.user;

import com.ridehailing.exception.CaptainBusyException;
import com.ridehailing.exception.CaptainNotEligibleException;
import com.ridehailing.model.common.Location;
import com.ridehailing.model.common.Money;
import com.ridehailing.model.vehicle.Vehicle;
import java.time.LocalDateTime;

/**
 * Captain (driver) with final Vehicle composition, overloaded constructors, lifecycle state, and dues tracking.
 */
public class Captain extends User {

    public static final Money CASH_DUES_BLOCK_LIMIT = Money.of(500);
    private static int nextSequence = 2001;

    private final Vehicle vehicle;
    private CaptainStatus status;
    private final double maxPreferredTripKm;
    private Money duesOwed;
    private int offersReceived;
    private int offersAccepted;
    private LocalDateTime availableFrom;
    private String currentRideId;

    public Captain(String name, String phone, Vehicle vehicle) {
        this(name, phone, vehicle, 60.0);
    }

    public Captain(String name, String phone, Vehicle vehicle, double maxPreferredTripKm) {
        this(name, phone, vehicle, maxPreferredTripKm, 0, 0, Money.ZERO);
    }

    public Captain(String name, String phone, Vehicle vehicle, double maxPreferredTripKm,
                   int pastRatingCount, int pastRatingTotal, Money openingDues) {
        super("CAP-" + (nextSequence++), name, phone, null, pastRatingCount, pastRatingTotal);
        if (vehicle == null) {
            throw new IllegalArgumentException("Captain must own a non-null vehicle");
        }
        if (maxPreferredTripKm <= 0) {
            throw new IllegalArgumentException("Preferred trip distance must be positive");
        }
        if (openingDues == null) {
            throw new IllegalArgumentException("Opening dues cannot be null");
        }
        this.vehicle = vehicle;
        this.maxPreferredTripKm = maxPreferredTripKm;
        this.duesOwed = openingDues;
        this.status = CaptainStatus.KYC_PENDING;
    }

    @Override
    public String getRole() {
        return "CAPTAIN";
    }

    public Vehicle getVehicle() {
        return vehicle;
    }

    public CaptainStatus getStatus() {
        return status;
    }

    public double getMaxPreferredTripKm() {
        return maxPreferredTripKm;
    }

    public Money getDuesOwed() {
        return duesOwed;
    }

    public int getOffersReceived() {
        return offersReceived;
    }

    public int getOffersAccepted() {
        return offersAccepted;
    }

    public LocalDateTime getAvailableFrom() {
        return availableFrom;
    }

    public String getCurrentRideId() {
        return currentRideId;
    }

    public boolean isFlagged() {
        return getRatingCount() >= 5 && getAverageRating() < 4.0;
    }

    public boolean isBlockedForCash() {
        return duesOwed.isGreaterThan(CASH_DUES_BLOCK_LIMIT);
    }

    public double getAcceptanceRate() {
        if (offersReceived == 0) {
            return 0.0;
        }
        return Math.round(((offersAccepted * 100.0) / offersReceived) * 100.0) / 100.0;
    }

    public void verifyKyc() {
        if (status != CaptainStatus.KYC_PENDING) {
            throw new IllegalStateException("KYC can only be verified from KYC_PENDING, was " + status);
        }
        this.status = CaptainStatus.OFFLINE;
    }

    public void goOnline(Location location, LocalDateTime time) throws CaptainNotEligibleException {
        if (location == null || time == null) {
            throw new IllegalArgumentException("Location and time are required to go online");
        }
        if (status != CaptainStatus.OFFLINE) {
            throw new CaptainNotEligibleException("Captain " + getId() + " cannot go online from status " + status);
        }
        moveTo(location);
        this.availableFrom = time;
        this.status = CaptainStatus.AVAILABLE;
    }

    public void goOffline() throws CaptainBusyException {
        if (status == CaptainStatus.ON_RIDE) {
            throw new CaptainBusyException("Captain " + getId() + " cannot go offline while on ride " + currentRideId);
        }
        if (status != CaptainStatus.KYC_PENDING) {
            this.status = CaptainStatus.OFFLINE;
        }
    }

    public void recordOfferReceived() {
        this.offersReceived++;
    }

    public void acceptRide(String rideId, LocalDateTime at) throws CaptainBusyException {
        if (rideId == null || at == null) {
            throw new IllegalArgumentException("Ride id and time are required");
        }
        if (status != CaptainStatus.AVAILABLE) {
            throw new CaptainBusyException("Captain " + getId() + " is not AVAILABLE (status=" + status + ")");
        }
        this.offersAccepted++;
        this.currentRideId = rideId;
        this.status = CaptainStatus.ON_RIDE;
    }

    public void reachPickup(Location pickupLocation) {
        if (status != CaptainStatus.ON_RIDE) {
            throw new IllegalStateException("Captain must be ON_RIDE to reach pickup, was " + status);
        }
        moveTo(pickupLocation);
    }

    public void finishRide(Location dropLocation, LocalDateTime dropTime) {
        if (status != CaptainStatus.ON_RIDE) {
            throw new IllegalStateException("Captain must be ON_RIDE to finish ride, was " + status);
        }
        if (dropTime == null) {
            throw new IllegalArgumentException("Drop time cannot be null");
        }
        moveTo(dropLocation);
        this.availableFrom = dropTime;
        this.currentRideId = null;
        this.status = CaptainStatus.AVAILABLE;
    }

    public void addDues(Money amount) {
        if (amount == null) {
            throw new IllegalArgumentException("Dues amount cannot be null");
        }
        this.duesOwed = this.duesOwed.plus(amount);
    }

    public void settleDues() {
        this.duesOwed = Money.ZERO;
    }

    public void settleDues(Money payment) {
        if (payment == null) {
            throw new IllegalArgumentException("Settlement amount cannot be null");
        }
        if (payment.isGreaterThan(duesOwed)) {
            this.duesOwed = Money.ZERO;
        } else {
            this.duesOwed = duesOwed.minus(payment);
        }
    }
}
