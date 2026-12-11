package com.ridehailing.exception;

/**
 * Checked base exception for all recoverable business-rule outcomes in the ride-hailing engine.
 */
public class RideHailingException extends Exception {

    public RideHailingException(String message) {
        super(message);
    }

    public RideHailingException(String message, Throwable cause) {
        super(message, cause);
    }
}
