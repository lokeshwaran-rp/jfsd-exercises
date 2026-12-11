package com.ridehailing.notification;

import com.ridehailing.model.user.User;
import com.ridehailing.time.SimulatedClock;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * In-memory audit log of every dispatched notification, queryable per user.
 */
public class NotificationLog {

    public static final class Entry {
        private final LocalDateTime timestamp;
        private final String channel;
        private final String recipientId;
        private final RideEvent event;
        private final String message;

        public Entry(LocalDateTime timestamp, String channel, String recipientId, RideEvent event, String message) {
            this.timestamp = timestamp;
            this.channel = channel;
            this.recipientId = recipientId;
            this.event = event;
            this.message = message;
        }

        public LocalDateTime getTimestamp() {
            return timestamp;
        }

        public String getChannel() {
            return channel;
        }

        public String getRecipientId() {
            return recipientId;
        }

        public RideEvent getEvent() {
            return event;
        }

        public String getMessage() {
            return message;
        }

        @Override
        public String toString() {
            return String.format("[%s] %-8s -> %-8s | %-16s | %s",
                    timestamp, channel, recipientId, event, message);
        }
    }

    private final SimulatedClock clock;
    private final List<Entry> entries = new ArrayList<>();

    public NotificationLog(SimulatedClock clock) {
        this.clock = clock;
    }

    public void record(String channel, User recipient, RideEvent event, String message) {
        if (recipient == null) {
            return;
        }
        entries.add(new Entry(clock.now(), channel, recipient.getId(), event, message));
    }

    public List<Entry> getAll() {
        return Collections.unmodifiableList(entries);
    }

    public List<Entry> forUser(User user) {
        List<Entry> result = new ArrayList<>();
        for (Entry entry : entries) {
            if (entry.getRecipientId().equals(user.getId())) {
                result.add(entry);
            }
        }
        return Collections.unmodifiableList(result);
    }
}
