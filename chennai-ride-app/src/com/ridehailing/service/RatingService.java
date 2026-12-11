package com.ridehailing.service;

import com.ridehailing.exception.InvalidRideStatusException;
import com.ridehailing.model.ride.Ride;
import com.ridehailing.model.user.Captain;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * Handles ride ratings, captain leaderboard sorting via explicit Comparator, and flagged-captain alerts.
 */
public class RatingService {

    public void rateCaptain(Ride ride, int stars) throws InvalidRideStatusException {
        ride.markCaptainRated();
        ride.getCaptain().receiveRating(stars);
    }

    public void rateCustomer(Ride ride, int stars) throws InvalidRideStatusException {
        ride.markCustomerRated();
        ride.getRequest().getCustomer().receiveRating(stars);
    }

    public List<Captain> leaderboard(List<Captain> captains) {
        List<Captain> sorted = new ArrayList<>(captains);
        Comparator<Captain> byRatingThenCount = Comparator
                .comparingDouble(Captain::getAverageRating).reversed()
                .thenComparing(Comparator.comparingInt(Captain::getRatingCount).reversed())
                .thenComparing(Captain::getId);
        sorted.sort(byRatingThenCount);
        return sorted;
    }

    public List<Captain> flaggedCaptains(List<Captain> captains) {
        List<Captain> flagged = new ArrayList<>();
        for (Captain captain : captains) {
            if (captain.isFlagged()) {
                flagged.add(captain);
            }
        }
        return flagged;
    }
}
