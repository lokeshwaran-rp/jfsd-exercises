package com.ridehailing.model.common;

import java.util.Objects;

/**
 * Immutable geographic coordinate in Chennai. Equality is by coordinates; name is only a label.
 */
public final class Location {

    private static final double EARTH_RADIUS_KM = 6371.0;

    private final String name;
    private final double latitude;
    private final double longitude;

    public Location(String name, double latitude, double longitude) {
        if (name == null || name.isBlank()) {
            throw new IllegalArgumentException("Location name cannot be blank");
        }
        if (latitude < -90.0 || latitude > 90.0 || longitude < -180.0 || longitude > 180.0) {
            throw new IllegalArgumentException("Invalid coordinates: " + latitude + ", " + longitude);
        }
        this.name = name.trim();
        this.latitude = latitude;
        this.longitude = longitude;
    }

    public String getName() {
        return name;
    }

    public double getLatitude() {
        return latitude;
    }

    public double getLongitude() {
        return longitude;
    }

    public double distanceTo(Location other) {
        if (other == null) {
            throw new IllegalArgumentException("Target location cannot be null");
        }
        double lat1 = Math.toRadians(this.latitude);
        double lat2 = Math.toRadians(other.latitude);
        double dLat = Math.toRadians(other.latitude - this.latitude);
        double dLon = Math.toRadians(other.longitude - this.longitude);

        double a = Math.sin(dLat / 2) * Math.sin(dLat / 2)
                + Math.cos(lat1) * Math.cos(lat2) * Math.sin(dLon / 2) * Math.sin(dLon / 2);
        double c = 2 * Math.atan2(Math.sqrt(a), Math.sqrt(1 - a));
        return EARTH_RADIUS_KM * c;
    }

    public boolean isWithinKm(Location other, double km) {
        return distanceTo(other) <= km;
    }

    public boolean isWithinMeters(Location other, double meters) {
        return distanceTo(other) * 1000.0 <= meters;
    }

    public Location pointTowards(Location dest, double fraction, String pointName) {
        if (dest == null) {
            throw new IllegalArgumentException("Destination location cannot be null");
        }
        if (fraction < 0.0 || fraction > 1.0) {
            throw new IllegalArgumentException("Fraction must be between 0.0 and 1.0");
        }
        double newLat = this.latitude + (dest.latitude - this.latitude) * fraction;
        double newLon = this.longitude + (dest.longitude - this.longitude) * fraction;
        String label = (pointName == null || pointName.isBlank()) ? "En-route" : pointName;
        return new Location(label, newLat, newLon);
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (!(o instanceof Location other)) {
            return false;
        }
        return Double.compare(latitude, other.latitude) == 0
                && Double.compare(longitude, other.longitude) == 0;
    }

    @Override
    public int hashCode() {
        return Objects.hash(latitude, longitude);
    }

    @Override
    public String toString() {
        return String.format("%s (%.4f, %.4f)", name, latitude, longitude);
    }
}
