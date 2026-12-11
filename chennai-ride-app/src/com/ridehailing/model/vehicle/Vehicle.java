package com.ridehailing.model.vehicle;

import com.ridehailing.model.common.Money;
import java.util.Objects;
import java.util.regex.Pattern;

/**
 * Abstract base class for vehicles. Holds concrete final fare and travel time formulas using polymorphic rate methods.
 */
public abstract class Vehicle {

    private static final Pattern TN_PLATE_PATTERN = Pattern.compile("^TN-\\d{2}-[A-Z]{1,2}-\\d{4}$");

    private final String registrationNumber;
    private final String model;
    private final String colour;

    protected Vehicle(String registrationNumber, String model) {
        this(registrationNumber, model, "White");
    }

    protected Vehicle(String registrationNumber, String model, String colour) {
        if (registrationNumber == null || !TN_PLATE_PATTERN.matcher(registrationNumber.trim()).matches()) {
            throw new IllegalArgumentException(
                    "Invalid Tamil Nadu number plate (expected TN-09-AB-1234): " + registrationNumber);
        }
        if (model == null || model.isBlank()) {
            throw new IllegalArgumentException("Vehicle model cannot be blank");
        }
        if (colour == null || colour.isBlank()) {
            throw new IllegalArgumentException("Vehicle colour cannot be blank");
        }
        this.registrationNumber = registrationNumber.trim();
        this.model = model.trim();
        this.colour = colour.trim();
    }

    public String getRegistrationNumber() {
        return registrationNumber;
    }

    public String getModel() {
        return model;
    }

    public String getColour() {
        return colour;
    }

    public abstract VehicleType getType();

    public abstract Money baseFare();

    public abstract Money perKmRate();

    public abstract Money perMinuteRate();

    public abstract Money minimumFare();

    public abstract int seatCapacity();

    public abstract double averageSpeedKmph();

    public abstract double peakSpeedKmph();

    public final Money calculateBaseFare(double distanceKm, long minutes) {
        if (distanceKm < 0 || minutes < 0) {
            throw new IllegalArgumentException("Distance and minutes cannot be negative");
        }
        Money computed = baseFare()
                .plus(perKmRate().times(distanceKm))
                .plus(perMinuteRate().times(minutes));
        return computed.max(minimumFare());
    }

    public long travelMinutes(double km, boolean peakHour, boolean congestedZone) {
        if (km < 0) {
            throw new IllegalArgumentException("Distance cannot be negative");
        }
        double speed = peakHour ? peakSpeedKmph() : averageSpeedKmph();
        if (peakHour && congestedZone) {
            speed = speed * 0.60;
        }
        return Math.max(1L, (long) Math.ceil((km / speed) * 60.0));
    }

    @Override
    public final boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (!(o instanceof Vehicle other)) {
            return false;
        }
        return registrationNumber.equals(other.registrationNumber);
    }

    @Override
    public final int hashCode() {
        return Objects.hash(registrationNumber);
    }

    @Override
    public String toString() {
        return getType().getDisplayName() + " [" + registrationNumber + ", " + model + ", " + colour + "]";
    }
}
