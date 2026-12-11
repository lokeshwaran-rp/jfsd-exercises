package com.ridehailing.model.ride;

import java.time.LocalDateTime;

public final class TimelineEntry {

    private final LocalDateTime timestamp;
    private final RideStatus status;
    private final String note;

    public TimelineEntry(LocalDateTime timestamp, RideStatus status, String note) {
        this.timestamp = timestamp;
        this.status = status;
        this.note = note;
    }

    public LocalDateTime getTimestamp() {
        return timestamp;
    }

    public RideStatus getStatus() {
        return status;
    }

    public String getNote() {
        return note;
    }

    @Override
    public String toString() {
        return timestamp + " | " + status + " | " + note;
    }
}
