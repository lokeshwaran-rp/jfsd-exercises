package com.ridehailing.model.common;

import com.ridehailing.exception.OutOfServiceAreaException;
import java.time.LocalDateTime;
import java.time.LocalTime;

/**
 * Defines Chennai Metro bounds, hotspots, congested zones, peak hours, and night hours.
 */
public final class ServiceArea {

    private static final double MIN_LAT = 12.80;
    private static final double MAX_LAT = 13.20;
    private static final double MIN_LON = 80.00;
    private static final double MAX_LON = 80.32;

    private static final double HOTSPOT_RADIUS_KM = 1.5;
    private static final double CONGESTED_RADIUS_KM = 3.0;

    private ServiceArea() {
    }

    public static boolean isInside(Location loc) {
        if (loc == null) {
            return false;
        }
        return loc.getLatitude() >= MIN_LAT && loc.getLatitude() <= MAX_LAT
                && loc.getLongitude() >= MIN_LON && loc.getLongitude() <= MAX_LON;
    }

    public static void ensureInside(Location pickup, Location drop) throws OutOfServiceAreaException {
        if (!isInside(pickup)) {
            throw new OutOfServiceAreaException("Pickup outside Chennai Metro service area: " + pickup);
        }
        if (!isInside(drop)) {
            throw new OutOfServiceAreaException("Drop outside Chennai Metro service area: " + drop);
        }
    }

    public static boolean isHotspot(Location loc) {
        if (loc == null) {
            return false;
        }
        return loc.isWithinKm(ChennaiPlaces.CHENNAI_CENTRAL, HOTSPOT_RADIUS_KM)
                || loc.isWithinKm(ChennaiPlaces.KOYAMBEDU, HOTSPOT_RADIUS_KM)
                || loc.isWithinKm(ChennaiPlaces.CHENNAI_AIRPORT, HOTSPOT_RADIUS_KM);
    }

    public static boolean isCongestedZone(Location loc) {
        if (loc == null) {
            return false;
        }
        return loc.isWithinKm(ChennaiPlaces.T_NAGAR, CONGESTED_RADIUS_KM)
                || loc.isWithinKm(ChennaiPlaces.KOYAMBEDU, CONGESTED_RADIUS_KM)
                || loc.isWithinKm(ChennaiPlaces.PERUNGUDI, CONGESTED_RADIUS_KM)
                || loc.isWithinKm(ChennaiPlaces.SHOLINGANALLUR, CONGESTED_RADIUS_KM);
    }

    public static boolean isPeakHour(LocalDateTime dateTime) {
        if (dateTime == null) {
            return false;
        }
        LocalTime t = dateTime.toLocalTime();
        boolean morningPeak = !t.isBefore(LocalTime.of(8, 0)) && t.isBefore(LocalTime.of(11, 0));
        boolean eveningPeak = !t.isBefore(LocalTime.of(17, 0)) && t.isBefore(LocalTime.of(21, 0));
        return morningPeak || eveningPeak;
    }

    public static boolean isNightHour(LocalDateTime dateTime) {
        if (dateTime == null) {
            return false;
        }
        int hour = dateTime.getHour();
        return hour >= 23 || hour < 5;
    }
}
