package com.ridehailing.service;

import com.ridehailing.exception.CaptainNotEligibleException;
import com.ridehailing.model.common.Location;
import com.ridehailing.model.common.Money;
import com.ridehailing.model.user.Captain;
import com.ridehailing.model.vehicle.Vehicle;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public class CaptainService {

    private final List<Captain> captains = new ArrayList<>();

    public Captain register(String name, String phone, Vehicle vehicle) {
        Captain captain = new Captain(name, phone, vehicle);
        captains.add(captain);
        return captain;
    }

    public Captain register(String name, String phone, Vehicle vehicle, double maxPreferredTripKm) {
        Captain captain = new Captain(name, phone, vehicle, maxPreferredTripKm);
        captains.add(captain);
        return captain;
    }

    public Captain register(String name, String phone, Vehicle vehicle, double maxPreferredTripKm,
                            int pastRatingCount, int pastRatingTotal, Money openingDues) {
        Captain captain = new Captain(name, phone, vehicle, maxPreferredTripKm,
                pastRatingCount, pastRatingTotal, openingDues);
        captains.add(captain);
        return captain;
    }

    public void verifyAndGoOnline(Captain captain, Location location, LocalDateTime at)
            throws CaptainNotEligibleException {
        captain.verifyKyc();
        captain.goOnline(location, at);
    }

    public List<Captain> getAll() {
        return Collections.unmodifiableList(captains);
    }

    public Captain findById(String id) {
        return captains.stream()
                .filter(c -> c.getId().equals(id))
                .findFirst()
                .orElseThrow(() -> new IllegalArgumentException("Unknown captain id: " + id));
    }
}
