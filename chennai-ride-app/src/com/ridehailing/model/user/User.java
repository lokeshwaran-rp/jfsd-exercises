package com.ridehailing.model.user;

import com.ridehailing.model.common.Location;
import java.util.Objects;
import java.util.regex.Pattern;

/**
 * Abstract base user demonstrating encapsulation, abstract getRole(), protected final moveTo(), and final id equality.
 */
public abstract class User {

    private static final Pattern PHONE_PATTERN = Pattern.compile("^\\+91 \\d{5} \\d{5}$");

    private final String id;
    private String name;
    private String phone;
    private Location location;
    private int ratingCount;
    private int ratingTotal;

    protected User(String id, String name, String phone, Location location, int ratingCount, int ratingTotal) {
        if (id == null || id.isBlank()) {
            throw new IllegalArgumentException("User id cannot be blank");
        }
        if (name == null || name.isBlank()) {
            throw new IllegalArgumentException("User name cannot be blank");
        }
        if (phone == null || !PHONE_PATTERN.matcher(phone.trim()).matches()) {
            throw new IllegalArgumentException("Phone must match '+91 XXXXX XXXXX' format: " + phone);
        }
        if (ratingCount < 0 || ratingTotal < 0) {
            throw new IllegalArgumentException("Ratings cannot be negative");
        }
        this.id = id;
        this.name = name.trim();
        this.phone = phone.trim();
        this.location = location;
        this.ratingCount = ratingCount;
        this.ratingTotal = ratingTotal;
    }

    public abstract String getRole();

    public String getId() {
        return id;
    }

    public String getName() {
        return name;
    }

    public String getPhone() {
        return phone;
    }

    public Location getLocation() {
        return location;
    }

    public int getRatingCount() {
        return ratingCount;
    }

    public int getRatingTotal() {
        return ratingTotal;
    }

    protected final void moveTo(Location newLocation) {
        if (newLocation == null) {
            throw new IllegalArgumentException("Location cannot be null");
        }
        this.location = newLocation;
    }

    public void receiveRating(int stars) {
        if (stars < 1 || stars > 5) {
            throw new IllegalArgumentException("Rating must be between 1 and 5 stars: " + stars);
        }
        this.ratingTotal += stars;
        this.ratingCount++;
    }

    public double getAverageRating() {
        if (ratingCount == 0) {
            return 0.0;
        }
        return Math.round(((double) ratingTotal / ratingCount) * 100.0) / 100.0;
    }

    @Override
    public final boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (!(o instanceof User other)) {
            return false;
        }
        return id.equals(other.id);
    }

    @Override
    public final int hashCode() {
        return Objects.hash(id);
    }

    @Override
    public String toString() {
        return String.format("%s (%s, %s, rating=%.2f)", id, name, getRole(), getAverageRating());
    }
}
