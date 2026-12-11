package com.ridehailing.time;

import java.time.LocalDateTime;

/**
 * Simulated clock driven deterministically so every run produces identical timestamps and output.
 */
public final class SimulatedClock {

    private LocalDateTime currentTime;

    public SimulatedClock(LocalDateTime initialTime) {
        if (initialTime == null) {
            throw new IllegalArgumentException("Initial time cannot be null");
        }
        this.currentTime = initialTime;
    }

    public LocalDateTime now() {
        return currentTime;
    }

    public LocalDateTime advanceMinutes(long minutes) {
        if (minutes < 0) {
            throw new IllegalArgumentException("Cannot move simulated clock backwards by " + minutes + " minutes");
        }
        this.currentTime = this.currentTime.plusMinutes(minutes);
        return this.currentTime;
    }

    public LocalDateTime advanceTo(LocalDateTime target) {
        if (target == null) {
            throw new IllegalArgumentException("Target time cannot be null");
        }
        if (target.isBefore(this.currentTime)) {
            throw new IllegalArgumentException("Target time " + target + " is before current time " + this.currentTime);
        }
        this.currentTime = target;
        return this.currentTime;
    }
}
