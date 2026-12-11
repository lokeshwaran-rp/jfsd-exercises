package com.ridehailing.model.ride;

import com.ridehailing.model.common.Location;
import com.ridehailing.model.payment.PaymentMethod;
import com.ridehailing.model.user.Customer;
import com.ridehailing.model.vehicle.VehicleType;
import java.time.LocalDateTime;

public final class RideRequest {

    private final Customer customer;
    private final Location pickup;
    private final Location drop;
    private final VehicleType vehicleType;
    private final int passengers;
    private final PaymentMethod paymentMethod;
    private final String couponCode;
    private final LocalDateTime requestedTime;

    public RideRequest(Customer customer, Location pickup, Location drop, VehicleType vehicleType,
                       int passengers, PaymentMethod paymentMethod, String couponCode,
                       LocalDateTime requestedTime) {
        if (customer == null || pickup == null || drop == null || vehicleType == null
                || paymentMethod == null || requestedTime == null) {
            throw new IllegalArgumentException("RideRequest required fields cannot be null");
        }
        this.customer = customer;
        this.pickup = pickup;
        this.drop = drop;
        this.vehicleType = vehicleType;
        this.passengers = passengers;
        this.paymentMethod = paymentMethod;
        this.couponCode = (couponCode == null || couponCode.isBlank()) ? null : couponCode.trim().toUpperCase();
        this.requestedTime = requestedTime;
    }

    public Customer getCustomer() {
        return customer;
    }

    public Location getPickup() {
        return pickup;
    }

    public Location getDrop() {
        return drop;
    }

    public VehicleType getVehicleType() {
        return vehicleType;
    }

    public int getPassengers() {
        return passengers;
    }

    public PaymentMethod getPaymentMethod() {
        return paymentMethod;
    }

    public String getCouponCode() {
        return couponCode;
    }

    public LocalDateTime getRequestedTime() {
        return requestedTime;
    }
}
