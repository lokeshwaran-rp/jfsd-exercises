package com.ridehailing.service;

import com.ridehailing.exception.ActiveRideExistsException;
import com.ridehailing.exception.CaptainBusyException;
import com.ridehailing.exception.InsufficientWalletBalanceException;
import com.ridehailing.exception.InvalidBookingException;
import com.ridehailing.exception.InvalidOtpException;
import com.ridehailing.exception.InvalidRideStatusException;
import com.ridehailing.exception.NoCaptainAvailableException;
import com.ridehailing.exception.OutOfServiceAreaException;
import com.ridehailing.exception.PaymentPendingException;
import com.ridehailing.exception.RideHailingException;
import com.ridehailing.model.common.Location;
import com.ridehailing.model.common.Money;
import com.ridehailing.model.common.ServiceArea;
import com.ridehailing.model.payment.Payable;
import com.ridehailing.model.payment.PaymentMethod;
import com.ridehailing.model.payment.PaymentStatus;
import com.ridehailing.model.ride.CancellationReason;
import com.ridehailing.model.ride.FareEstimate;
import com.ridehailing.model.ride.FareReceipt;
import com.ridehailing.model.ride.OutstandingFee;
import com.ridehailing.model.ride.Ride;
import com.ridehailing.model.ride.RideRequest;
import com.ridehailing.model.ride.RideStatus;
import com.ridehailing.model.user.Captain;
import com.ridehailing.model.user.Customer;
import com.ridehailing.model.user.User;
import com.ridehailing.model.vehicle.VehicleType;
import com.ridehailing.notification.Notifier;
import com.ridehailing.notification.RideEvent;
import com.ridehailing.time.SimulatedClock;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;

/**
 * Central orchestrator for booking, dispatching, trip lifecycle, cancellations, payments, and notifications.
 */
public class RideService {

    public static final double MIN_TRIP_KM = 0.5;
    public static final double MAX_TRIP_KM = 60.0;
    public static final double MAX_CUSTOMER_TO_PICKUP_KM = 1.0;
    public static final long FREE_CANCEL_MINUTES = 2;
    public static final long NO_SHOW_WAIT_MINUTES = 5;

    private final SimulatedClock clock;
    private final Random random;
    private final CaptainService captainService;
    private final FareService fareService;
    private final MatchingService matchingService;
    private final PaymentService paymentService;
    private final EarningsService earningsService;
    private final List<Notifier> notifiers;
    private final List<Ride> rides = new ArrayList<>();

    public RideService(SimulatedClock clock,
                       Random random,
                       CaptainService captainService,
                       FareService fareService,
                       MatchingService matchingService,
                       PaymentService paymentService,
                       EarningsService earningsService,
                       List<Notifier> notifiers) {
        this.clock = clock;
        this.random = random;
        this.captainService = captainService;
        this.fareService = fareService;
        this.matchingService = matchingService;
        this.paymentService = paymentService;
        this.earningsService = earningsService;
        this.notifiers = List.copyOf(notifiers);
    }

    public List<Ride> getAllRides() {
        return Collections.unmodifiableList(rides);
    }

    // Overloaded bookRide methods (Cash default -> PaymentMethod -> PaymentMethod + Coupon)

    public Ride bookRide(Customer customer, Location pickup, Location drop,
                         VehicleType vehicleType, int passengers) throws RideHailingException {
        return bookRide(customer, pickup, drop, vehicleType, passengers, PaymentMethod.CASH);
    }

    public Ride bookRide(Customer customer, Location pickup, Location drop,
                         VehicleType vehicleType, int passengers, PaymentMethod paymentMethod)
            throws RideHailingException {
        return bookRide(customer, pickup, drop, vehicleType, passengers, paymentMethod, null);
    }

    public Ride bookRide(Customer customer, Location pickup, Location drop,
                         VehicleType vehicleType, int passengers, PaymentMethod paymentMethod, String couponCode)
            throws RideHailingException {
        LocalDateTime now = clock.now();

        ServiceArea.ensureInside(pickup, drop);

        for (Ride existing : customer.getRideHistory()) {
            if (existing.getStatus() == RideStatus.PAYMENT_PENDING) {
                throw new PaymentPendingException("Customer " + customer.getId()
                        + " has unpaid ride " + existing.getId() + " in PAYMENT_PENDING");
            }
            if (existing.getStatus().isActive()) {
                throw new ActiveRideExistsException("Customer " + customer.getId()
                        + " already has active ride " + existing.getId() + " (" + existing.getStatus() + ")");
            }
        }

        double distanceKm = pickup.distanceTo(drop);
        if (distanceKm < MIN_TRIP_KM || distanceKm > MAX_TRIP_KM) {
            throw new InvalidBookingException(String.format(
                    "Trip distance %.2f km must be between %.1f km and %.1f km", distanceKm, MIN_TRIP_KM, MAX_TRIP_KM));
        }

        if (!vehicleType.canCarry(passengers)) {
            throw new InvalidBookingException(passengers + " passengers exceed "
                    + vehicleType.getDisplayName() + " capacity (" + vehicleType.getSeats() + ")");
        }

        if (customer.getLocation() == null || !customer.getLocation().isWithinKm(pickup, MAX_CUSTOMER_TO_PICKUP_KM)) {
            double far = customer.getLocation() == null ? 999.0 : customer.getLocation().distanceTo(pickup);
            throw new InvalidBookingException(String.format(
                    "Pickup %s is %.2f km from customer's current location (max %.1f km)",
                    pickup.getName(), far, MAX_CUSTOMER_TO_PICKUP_KM));
        }

        if (couponCode != null && !couponCode.isBlank()) {
            if (!fareService.isValidCoupon(couponCode)) {
                throw new InvalidBookingException("Unknown coupon code: " + couponCode);
            }
            if (customer.hasUsedCoupon(couponCode)) {
                throw new InvalidBookingException("Coupon " + couponCode.toUpperCase() + " already used by " + customer.getId());
            }
        }

        RideRequest request = new RideRequest(customer, pickup, drop, vehicleType, passengers, paymentMethod, couponCode, now);
        double surge = fareService.computeSurgeForRide(pickup, vehicleType, now, rides, captainService.getAll());
        FareEstimate estimate = fareService.estimate(vehicleType, pickup, drop, now, surge);

        Ride ride = new Ride(request, surge, estimate, random);
        rides.add(ride);
        customer.addRideToHistory(ride);
        notifyUser(customer, RideEvent.RIDE_REQUESTED, "Booked " + ride.getId() + " (est. " + estimate.getTotalEstimate() + ")");
        return ride;
    }

    public List<String> dispatch(Ride ride)
            throws NoCaptainAvailableException, InvalidRideStatusException, CaptainBusyException {
        try {
            List<String> offerLog = matchingService.dispatch(ride, captainService.getAll(), clock.now());
            Captain captain = ride.getCaptain();
            notifyUser(ride.getRequest().getCustomer(), RideEvent.CAPTAIN_ASSIGNED,
                    "Captain " + captain.getName() + " assigned (" + captain.getVehicle().getRegistrationNumber() + ")");
            notifyUser(captain, RideEvent.CAPTAIN_ASSIGNED,
                    "Assigned ride " + ride.getId() + " at " + ride.getRequest().getPickup().getName());
            return offerLog;
        } catch (NoCaptainAvailableException ex) {
            notifyUser(ride.getRequest().getCustomer(), RideEvent.RIDE_CANCELLED, ex.getMessage());
            throw ex;
        }
    }

    public void captainArrives(Ride ride) throws InvalidRideStatusException {
        LocalDateTime now = clock.now();
        if (now.isBefore(ride.getCaptainEta())) {
            throw new InvalidRideStatusException("Captain cannot arrive before ETA " + ride.getCaptainEta());
        }
        ride.getCaptain().reachPickup(ride.getRequest().getPickup());
        ride.markArrived(now);
        notifyUser(ride.getRequest().getCustomer(), RideEvent.CAPTAIN_ARRIVED,
                "Captain " + ride.getCaptain().getName() + " arrived at " + ride.getRequest().getPickup().getName());
    }

    public void startRide(Ride ride, String enteredOtp) throws InvalidRideStatusException, InvalidOtpException {
        LocalDateTime now = clock.now();
        VehicleType type = ride.getRequest().getVehicleType();
        double km = ride.getRequest().getPickup().distanceTo(ride.getRequest().getDrop());
        boolean peak = ServiceArea.isPeakHour(now);
        boolean congested = ServiceArea.isCongestedZone(ride.getRequest().getPickup())
                || ServiceArea.isCongestedZone(ride.getRequest().getDrop());
        long estMin = ride.getCaptain().getVehicle().travelMinutes(km, peak, congested);

        try {
            ride.start(enteredOtp, now, estMin);
            ride.getRequest().getCustomer().updateLocation(ride.getRequest().getPickup());
            notifyUser(ride.getRequest().getCustomer(), RideEvent.RIDE_STARTED, "Ride " + ride.getId() + " started");
            notifyUser(ride.getCaptain(), RideEvent.RIDE_STARTED, "Trip " + ride.getId() + " started");
        } catch (InvalidOtpException ex) {
            if (ride.getStatus() == RideStatus.CANCELLED) {
                notifyUser(ride.getRequest().getCustomer(), RideEvent.RIDE_CANCELLED,
                        "Ride " + ride.getId() + " cancelled after 3 wrong OTPs (fee ₹0.00)");
            }
            throw ex;
        }
    }

    public Location changeDestination(Ride ride, Location newDrop) throws RideHailingException {
        if (!ServiceArea.isInside(newDrop)) {
            throw new OutOfServiceAreaException("New drop outside Chennai Metro: " + newDrop);
        }
        LocalDateTime now = clock.now();
        double remKm = ride.getRequest().getPickup().distanceTo(newDrop); // conservative until interpolated
        boolean peak = ServiceArea.isPeakHour(now);
        boolean congested = ServiceArea.isCongestedZone(newDrop);
        long remMin = Math.max(2L, ride.getCaptain().getVehicle().travelMinutes(remKm * 0.6, peak, congested));
        Location mid = ride.changeDestination(newDrop, now, remMin);
        notifyUser(ride.getRequest().getCustomer(), RideEvent.DESTINATION_CHANGED,
                "Destination updated to " + newDrop.getName() + " from " + mid.getName());
        return mid;
    }

    public Location endEarly(Ride ride) throws InvalidRideStatusException {
        LocalDateTime now = clock.now();
        Location stopPoint = ride.endEarly(now);
        ride.getCaptain().finishRide(stopPoint, now);
        ride.getRequest().getCustomer().updateLocation(stopPoint);
        return stopPoint;
    }

    public void reachDestination(Ride ride) throws InvalidRideStatusException {
        LocalDateTime now = clock.now();
        ride.reachDestination(now);
        ride.getCaptain().finishRide(ride.getCurrentTargetDrop(), now);
        ride.getRequest().getCustomer().updateLocation(ride.getCurrentTargetDrop());
    }

    public PaymentStatus completeAndPay(Ride ride, Payable payable) throws RideHailingException {
        LocalDateTime now = clock.now();
        if (ride.getStatus() != RideStatus.IN_PROGRESS && ride.getStatus() != RideStatus.PAYMENT_PENDING) {
            throw new InvalidRideStatusException("Ride " + ride.getId() + " cannot be paid in status " + ride.getStatus());
        }

        Customer customer = ride.getRequest().getCustomer();
        List<OutstandingFee> outstanding = new ArrayList<>(customer.getOutstandingFees());
        boolean useCoupon = ride.getRequest().getCouponCode() != null
                && !customer.hasUsedCoupon(ride.getRequest().getCouponCode());
        FareReceipt receipt = ride.getReceipt() != null
                ? ride.getReceipt()
                : fareService.buildReceiptForRide(ride, outstanding, useCoupon);

        try {
            PaymentStatus paymentStatus = paymentService.collect(payable, receipt.getTotal());
            if (paymentStatus == PaymentStatus.SUCCESS) {
                ride.complete(receipt, payable.method(), now);
                customer.clearOutstandingFees();
                if (!receipt.getCouponDiscount().isZero() && receipt.getCouponCode() != null) {
                    customer.markCouponUsed(receipt.getCouponCode());
                }
                earningsService.recordPayment(ride, outstanding, payable.method());
                notifyUser(customer, RideEvent.RIDE_COMPLETED, "Ride completed; paid " + receipt.getTotal());
                notifyUser(customer, RideEvent.PAYMENT_SUCCESS, payable.resultMessage());
                notifyUser(ride.getCaptain(), RideEvent.PAYMENT_SUCCESS, "Collected " + receipt.getTotal() + " for " + ride.getId());
                return paymentStatus;
            } else {
                ride.markPaymentPending(receipt, now);
                notifyUser(customer, RideEvent.PAYMENT_FAILED, payable.resultMessage());
                return PaymentStatus.FAILED;
            }
        } catch (InsufficientWalletBalanceException ex) {
            ride.markPaymentPending(receipt, now);
            notifyUser(customer, RideEvent.PAYMENT_FAILED, ex.getMessage());
            throw ex;
        }
    }

    public Money cancelByCustomer(Ride ride) throws InvalidRideStatusException {
        LocalDateTime now = clock.now();
        if (!ride.getStatus().canBeCancelled()) {
            throw new InvalidRideStatusException("Cannot cancel ride in status " + ride.getStatus());
        }
        Money fee = Money.ZERO;
        Captain assignedCaptain = ride.getCaptain();
        if (ride.getStatus() == RideStatus.CAPTAIN_ARRIVED) {
            fee = ride.getRequest().getVehicleType().getLateCancelFee();
        } else if (ride.getStatus() == RideStatus.CAPTAIN_ASSIGNED && ride.getCaptainAssignedAt() != null) {
            long minsSinceAssign = Duration.between(ride.getCaptainAssignedAt(), now).toMinutes();
            if (minsSinceAssign > FREE_CANCEL_MINUTES) {
                fee = ride.getRequest().getVehicleType().getLateCancelFee();
            }
        }

        ride.cancel(CancellationReason.CUSTOMER_CHANGED_PLANS, CancellationReason.Party.CUSTOMER, fee, now);
        if (assignedCaptain != null) {
            if (!fee.isZero()) {
                ride.getRequest().getCustomer().addOutstandingFee(
                        new OutstandingFee(fee, assignedCaptain, "Late cancellation fee", ride.getId()));
            }
            assignedCaptain.finishRide(assignedCaptain.getLocation(), now);
        }
        notifyUser(ride.getRequest().getCustomer(), RideEvent.RIDE_CANCELLED,
                "Ride " + ride.getId() + " cancelled (fee " + fee + ")");
        if (assignedCaptain != null) {
            notifyUser(assignedCaptain, RideEvent.RIDE_CANCELLED,
                    "Customer cancelled " + ride.getId() + " (compensation " + fee + ")");
        }
        return fee;
    }

    public Money cancelNoShow(Ride ride) throws InvalidRideStatusException {
        LocalDateTime now = clock.now();
        if (ride.getStatus() != RideStatus.CAPTAIN_ARRIVED) {
            throw new InvalidRideStatusException("No-show requires CAPTAIN_ARRIVED status, was " + ride.getStatus());
        }
        long waited = Duration.between(ride.getCaptainArrivedAt(), now).toMinutes();
        if (waited < NO_SHOW_WAIT_MINUTES) {
            throw new InvalidRideStatusException("Captain must wait at least 5 minutes before marking no-show (waited " + waited + " min)");
        }
        Money fee = ride.getRequest().getVehicleType().getNoShowFee();
        Captain captain = ride.getCaptain();
        ride.cancel(CancellationReason.CUSTOMER_NO_SHOW, CancellationReason.Party.CAPTAIN, fee, now);
        ride.getRequest().getCustomer().addOutstandingFee(
                new OutstandingFee(fee, captain, "Customer no-show fee", ride.getId()));
        captain.finishRide(captain.getLocation(), now);
        notifyUser(ride.getRequest().getCustomer(), RideEvent.RIDE_CANCELLED,
                "Ride " + ride.getId() + " marked no-show (fee " + fee + " carried forward)");
        notifyUser(captain, RideEvent.RIDE_CANCELLED, "No-show recorded for " + ride.getId() + " (" + fee + ")");
        return fee;
    }

    public void cancelByCaptainAndRedistribute(Ride ride)
            throws InvalidRideStatusException, NoCaptainAvailableException, CaptainBusyException {
        LocalDateTime now = clock.now();
        Captain previous = ride.getCaptain();
        ride.reopenForMatching(previous, now);
        if (previous != null) {
            notifyUser(previous, RideEvent.RIDE_CANCELLED, "You cancelled " + ride.getId() + " (no penalty)");
        }
        dispatch(ride);
    }

    private void notifyUser(User recipient, RideEvent event, String message) {
        for (Notifier notifier : notifiers) {
            if (notifier.handles(event)) {
                notifier.notify(recipient, event, message);
            }
        }
    }
}
