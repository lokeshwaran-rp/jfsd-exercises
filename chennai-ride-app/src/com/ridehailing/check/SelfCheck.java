package com.ridehailing.check;

import com.ridehailing.exception.ActiveRideExistsException;
import com.ridehailing.exception.CaptainBusyException;
import com.ridehailing.exception.InsufficientWalletBalanceException;
import com.ridehailing.exception.InvalidBookingException;
import com.ridehailing.exception.InvalidOtpException;
import com.ridehailing.exception.InvalidRideStatusException;
import com.ridehailing.exception.OutOfServiceAreaException;
import com.ridehailing.model.common.ChennaiPlaces;
import com.ridehailing.model.common.Location;
import com.ridehailing.model.common.Money;
import com.ridehailing.model.payment.CashPayment;
import com.ridehailing.model.payment.PaymentMethod;
import com.ridehailing.model.payment.PaymentStatus;
import com.ridehailing.model.payment.WalletPayment;
import com.ridehailing.model.ride.CancellationReason;
import com.ridehailing.model.ride.FareEstimate;
import com.ridehailing.model.ride.FareReceipt;
import com.ridehailing.model.ride.OutstandingFee;
import com.ridehailing.model.ride.Ride;
import com.ridehailing.model.ride.RideRequest;
import com.ridehailing.model.ride.RideStatus;
import com.ridehailing.model.user.Captain;
import com.ridehailing.model.user.Customer;
import com.ridehailing.model.vehicle.Auto;
import com.ridehailing.model.vehicle.Bike;
import com.ridehailing.model.vehicle.CabEconomy;
import com.ridehailing.model.vehicle.VehicleType;
import com.ridehailing.notification.NotificationLog;
import com.ridehailing.notification.Notifier;
import com.ridehailing.notification.PushNotifier;
import com.ridehailing.notification.RideEvent;
import com.ridehailing.notification.SmsNotifier;
import com.ridehailing.notification.WhatsAppNotifier;
import com.ridehailing.service.CaptainService;
import com.ridehailing.service.EarningsService;
import com.ridehailing.service.FareService;
import com.ridehailing.service.MatchingService;
import com.ridehailing.service.PaymentService;
import com.ridehailing.service.RatingService;
import com.ridehailing.service.RideService;
import com.ridehailing.time.SimulatedClock;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Random;

/**
 * SelfCheck test runner verifying 25+ core requirements, worked examples, and edge cases.
 */
public class SelfCheck {

    private int total;
    private int passed;

    private void check(String name, boolean condition) {
        total++;
        if (condition) {
            passed++;
            System.out.println("PASS | " + String.format("%02d", total) + " | " + name);
        } else {
            System.out.println("FAIL | " + String.format("%02d", total) + " | " + name);
        }
    }

    public static void main(String[] args) throws Exception {
        new SelfCheck().runAll();
    }

    public void runAll() throws Exception {
        System.out.println("============================================================");
        System.out.println("CHENNAI RIDE APP — SELF CHECK SUITE");
        System.out.println("============================================================");

        // 1. Money.of("10.005") -> 10.01
        check("Money.of(\"10.005\") -> Rs 10.01",
                Money.of("10.005").equals(Money.of("10.01")));

        // 2. Money.of(10).minus(Money.of(20)) -> IllegalArgumentException
        boolean negThrows = false;
        try {
            Money.of(10).minus(Money.of(20));
        } catch (IllegalArgumentException e) {
            negThrows = true;
        }
        check("Money.of(10).minus(Money.of(20)) -> IllegalArgumentException", negThrows);

        // 3. Invalid TN plate -> IllegalArgumentException
        boolean badPlateThrows = false;
        try {
            new Bike("KA-01-AB-1234", "Splendor");
        } catch (IllegalArgumentException e) {
            badPlateThrows = true;
        }
        check("new Bike(\"KA-01-AB-1234\", \"Splendor\") -> IllegalArgumentException", badPlateThrows);

        // 4. Bike, 1 km, 3 min -> minimum fare Rs 25.00
        Bike bike = new Bike("TN-01-AB-1234", "Splendor");
        check("Bike, 1 km, 3 min -> minimum fare Rs 25.00",
                bike.calculateBaseFare(1.0, 3L).equals(Money.of(25)));

        // 5. Worked Example 1 -> Total Rs 238.88
        FareService fareService = new FareService();
        CabEconomy cabEco = new CabEconomy("TN-09-AB-5678", "Dzire");
        FareReceipt ex1 = fareService.buildReceipt(cabEco, 10.0, 25L, 0L, 1.0, false, null, Money.ZERO);
        check("Worked Example 1 -> Subtotal Rs 227.50, GST Rs 11.38, Total Rs 238.88",
                ex1.getSubtotal().equals(Money.of("227.50"))
                        && ex1.getGst().equals(Money.of("11.38"))
                        && ex1.getTotal().equals(Money.of("238.88")));

        // 6. Worked Example 2 -> Total Rs 178.00
        Auto auto = new Auto("TN-02-CD-9012", "Bajaj RE");
        FareReceipt ex2 = fareService.buildReceipt(auto, 8.0, 20L, 6L, 1.2, true, "FIRSTRIDE", Money.of(25));
        check("Worked Example 2 -> Trip Rs 194.52, Subtotal Rs 169.52, GST Rs 8.48, Total Rs 178.00",
                ex2.getTripFare().equals(Money.of("194.52"))
                        && ex2.getSubtotal().equals(Money.of("169.52"))
                        && ex2.getGst().equals(Money.of("8.48"))
                        && ex2.getTotal().equals(Money.of("178.00")));

        // 7. Surge: peak, hotspot, 4 open requests, 2 free captains -> 1.8
        double s7 = fareService.calculateSurge(
                ChennaiPlaces.CHENNAI_AIRPORT, LocalDateTime.of(2026, 12, 11, 9, 10), 4, 2);
        check("Surge: peak, hotspot, 4 open requests, 2 free captains -> 1.8",
                Double.compare(s7, 1.8) == 0);

        // 8. Surge with 0 free captains at 3 PM -> 1.5
        double s8 = fareService.calculateSurge(
                ChennaiPlaces.EGMORE, LocalDateTime.of(2026, 12, 11, 15, 0), 0, 0);
        check("Surge with 0 free captains at 3 PM -> 1.5",
                Double.compare(s8, 1.5) == 0);

        // Shared fixture for stateful checks
        SimulatedClock clock = new SimulatedClock(LocalDateTime.of(2026, 12, 11, 10, 0));
        Random rng = new Random(7L);
        CaptainService captainService = new CaptainService();
        EarningsService earningsService = new EarningsService();
        RatingService ratingService = new RatingService();
        NotificationLog notifLog = new NotificationLog(clock);
        RideService rideService = new RideService(clock, rng, captainService, fareService,
                new MatchingService(), new PaymentService(), earningsService,
                List.of(new PushNotifier(notifLog), new SmsNotifier(notifLog), new WhatsAppNotifier(notifLog)));

        Captain capEco = captainService.register("Test Cab", "+91 90000 10001", cabEco);
        captainService.verifyAndGoOnline(capEco, ChennaiPlaces.EGMORE, clock.now());

        Captain capAuto = captainService.register("Test Auto", "+91 90000 10002", auto);
        captainService.verifyAndGoOnline(capAuto, ChennaiPlaces.EGMORE, clock.now());

        Customer cust1 = new Customer("Cust One", "+91 98400 00001", ChennaiPlaces.EGMORE, "c1@upi", Money.of(500));
        Customer cust2 = new Customer("Cust Two", "+91 98400 00002", ChennaiPlaces.EGMORE, "c2@upi", Money.of(50));

        // 9. Booking with an active ride -> ActiveRideExistsException
        Ride r1 = rideService.bookRide(cust1, ChennaiPlaces.EGMORE, ChennaiPlaces.GUINDY, VehicleType.CAB_ECONOMY, 1);
        boolean activeExistsThrows = false;
        try {
            rideService.bookRide(cust1, ChennaiPlaces.EGMORE, ChennaiPlaces.GUINDY, VehicleType.AUTO, 1);
        } catch (ActiveRideExistsException e) {
            activeExistsThrows = true;
        }
        check("Booking with an active ride -> ActiveRideExistsException", activeExistsThrows);

        // 10. 4 passengers on an Auto -> InvalidBookingException
        boolean tooManyPax = false;
        try {
            rideService.bookRide(cust2, ChennaiPlaces.EGMORE, ChennaiPlaces.GUINDY, VehicleType.AUTO, 4);
        } catch (InvalidBookingException e) {
            tooManyPax = true;
        }
        check("4 passengers on an Auto -> InvalidBookingException", tooManyPax);

        // 11. Calling start() while CAPTAIN_ASSIGNED -> InvalidRideStatusException
        rideService.dispatch(r1);
        boolean startBeforeArriveThrows = false;
        try {
            r1.start(r1.revealOtpTo(cust1), clock.now(), 20);
        } catch (InvalidRideStatusException e) {
            startBeforeArriveThrows = true;
        }
        check("Calling start() while CAPTAIN_ASSIGNED -> InvalidRideStatusException", startBeforeArriveThrows);

        // 12. Cancelling an IN_PROGRESS ride -> InvalidRideStatusException
        clock.advanceTo(r1.getCaptainEta());
        rideService.captainArrives(r1);
        rideService.startRide(r1, r1.revealOtpTo(cust1));
        boolean cancelInProgressThrows = false;
        try {
            rideService.cancelByCustomer(r1);
        } catch (InvalidRideStatusException e) {
            cancelInProgressThrows = true;
        }
        check("Cancelling an IN_PROGRESS ride -> InvalidRideStatusException", cancelInProgressThrows);

        // 14 & 19 while r1 is IN_PROGRESS (before finishing r1)
        // 19. Captain on a ride calls goOffline() -> CaptainBusyException
        boolean offlineBusyThrows = false;
        try {
            capEco.goOffline();
        } catch (CaptainBusyException e) {
            offlineBusyThrows = true;
        }
        check("Captain on a ride calls goOffline() -> CaptainBusyException", offlineBusyThrows);

        // 14. Changing destination twice -> second call throws InvalidRideStatusException
        clock.advanceMinutes(5);
        rideService.changeDestination(r1, ChennaiPlaces.T_NAGAR);
        boolean secondChangeThrows = false;
        try {
            rideService.changeDestination(r1, ChennaiPlaces.TAMBARAM);
        } catch (InvalidRideStatusException e) {
            secondChangeThrows = true;
        }
        check("Changing destination twice -> second call throws", secondChangeThrows);

        // Finish r1 and check 17: Paying COMPLETED ride again -> InvalidRideStatusException
        clock.advanceTo(r1.getExpectedDropTime());
        rideService.reachDestination(r1);
        rideService.completeAndPay(r1, new WalletPayment(cust1));
        boolean payTwiceThrows = false;
        try {
            rideService.completeAndPay(r1, new CashPayment(capEco));
        } catch (InvalidRideStatusException e) {
            payTwiceThrows = true;
        }
        check("Paying a COMPLETED ride again -> InvalidRideStatusException", payTwiceThrows);

        // 13. Third wrong OTP -> Ride CANCELLED with OTP_FAILED, fee Rs 0
        cust2.updateLocation(ChennaiPlaces.EGMORE);
        Ride rOtpFail = rideService.bookRide(cust2, ChennaiPlaces.EGMORE, ChennaiPlaces.GUINDY, VehicleType.AUTO, 1);
        rideService.dispatch(rOtpFail);
        clock.advanceTo(rOtpFail.getCaptainEta());
        rideService.captainArrives(rOtpFail);
        for (int i = 0; i < 3; i++) {
            try {
                rideService.startRide(rOtpFail, "0000");
            } catch (InvalidOtpException expected) {
                // expected
            }
        }
        check("Third wrong OTP -> CANCELLED with OTP_FAILED, fee Rs 0",
                rOtpFail.getStatus() == RideStatus.CANCELLED
                        && rOtpFail.getCancellationReason() == CancellationReason.OTP_FAILED
                        && rOtpFail.getCancellationFee().isZero());

        // 15. Customer cancels within 2 min -> Fee Rs 0
        Ride rFreeCancel = rideService.bookRide(cust2, ChennaiPlaces.EGMORE, ChennaiPlaces.GUINDY, VehicleType.AUTO, 1);
        rideService.dispatch(rFreeCancel);
        clock.advanceMinutes(1);
        Money cancelFee = rideService.cancelByCustomer(rFreeCancel);
        check("Customer cancels within 2 min -> Fee Rs 0", cancelFee.isZero());

        // 20. Rating a cancelled ride -> InvalidRideStatusException
        boolean rateCancelledThrows = false;
        try {
            ratingService.rateCaptain(rFreeCancel, 5);
        } catch (InvalidRideStatusException e) {
            rateCancelledThrows = true;
        }
        check("Rating a cancelled ride -> InvalidRideStatusException", rateCancelledThrows);

        // 16. Wallet Rs 50, fare Rs 238.88 -> InsufficientWalletBalanceException, balance still Rs 50
        boolean lowWalletThrows = false;
        try {
            new WalletPayment(cust2).pay(Money.of("238.88"));
        } catch (InsufficientWalletBalanceException e) {
            lowWalletThrows = e.getBalance().equals(Money.of(50))
                    && e.getRequired().equals(Money.of("238.88"));
        }
        check("Wallet Rs 50, fare Rs 238.88 -> InsufficientWalletBalanceException, balance still Rs 50",
                lowWalletThrows && cust2.getWalletBalance().equals(Money.of(50)));

        // 18. Captain with Rs 540 dues on a cash ride -> Not eligible
        Captain highDuesCap = new Captain("High Dues", "+91 90000 10099",
                new Auto("TN-09-ZZ-9999", "Bajaj"), 60.0, 0, 0, Money.of(540));
        highDuesCap.verifyKyc();
        highDuesCap.goOnline(ChennaiPlaces.EGMORE, clock.now());
        RideRequest cashReq = new RideRequest(cust2, ChennaiPlaces.EGMORE, ChennaiPlaces.GUINDY,
                VehicleType.AUTO, 1, PaymentMethod.CASH, null, clock.now());
        String highDuesReason = new MatchingService().ineligibilityReason(highDuesCap, cashReq, null, clock.now());
        check("Captain with Rs 540 dues on a cash ride -> Not eligible",
                highDuesReason != null && highDuesReason.contains("blocked for cash rides"));

        // 21. SmsNotifier.handles(RIDE_STARTED) -> false
        check("SmsNotifier.handles(RIDE_STARTED) -> false",
                !new SmsNotifier(notifLog).handles(RideEvent.RIDE_STARTED));

        // 22. Another customer asks for the OTP -> IllegalArgumentException
        boolean otherOtpThrows = false;
        try {
            r1.revealOtpTo(cust2);
        } catch (IllegalArgumentException e) {
            otherOtpThrows = true;
        }
        check("Another customer asks for the OTP -> IllegalArgumentException", otherOtpThrows);

        // 23. getRideHistory().add(...) -> UnsupportedOperationException
        boolean historyImmutableThrows = false;
        try {
            cust1.getRideHistory().add(rFreeCancel);
        } catch (UnsupportedOperationException e) {
            historyImmutableThrows = true;
        }
        check("getRideHistory().add(...) -> UnsupportedOperationException", historyImmutableThrows);

        // 24. Two Money.of(20) objects equals is true
        check("Two Money.of(20) objects equals is true", Money.of(20).equals(Money.of("20.00")));

        // 25. End of day EarningsService.isBalanced() is true
        check("End of the day EarningsService.isBalanced() is true", earningsService.isBalanced());

        // Bonus check 26: Worked Example 3 cash split matches to the paisa
        EarningsService splitCheck = new EarningsService();
        Captain noShowCap = new Captain("NoShow Cap", "+91 90000 88881", new Auto("TN-01-XX-1111", "RE"));
        Captain rideCap = new Captain("Ride Cap", "+91 90000 88882", new Auto("TN-01-XX-1112", "RE"));
        rideCap.verifyKyc();
        rideCap.goOnline(ChennaiPlaces.EGMORE, clock.now());
        FareEstimate ex2Est = fareService.estimate(VehicleType.AUTO, ChennaiPlaces.EGMORE, ChennaiPlaces.GUINDY, clock.now(), 1.2);
        Ride ex2Ride = new Ride(new RideRequest(cust1, ChennaiPlaces.EGMORE, ChennaiPlaces.GUINDY,
                VehicleType.AUTO, 1, PaymentMethod.CASH, "FIRSTRIDE", clock.now()), 1.2, ex2Est, rng);
        rideCap.acceptRide(ex2Ride.getId(), clock.now());
        ex2Ride.assignCaptain(rideCap, clock.now(), clock.now().plusMinutes(2));
        clock.advanceMinutes(2);
        rideCap.reachPickup(ChennaiPlaces.EGMORE);
        ex2Ride.markArrived(clock.now());
        ex2Ride.start(ex2Ride.revealOtpTo(cust1), clock.now(), 20);
        clock.advanceTo(ex2Ride.getExpectedDropTime());
        ex2Ride.reachDestination(clock.now());
        ex2Ride.complete(ex2, PaymentMethod.CASH, clock.now());
        splitCheck.recordPayment(ex2Ride, List.of(new OutstandingFee(Money.of(25), noShowCap, "No-show", "RIDE-0")), PaymentMethod.CASH);
        check("Worked Example 3 cash split (115.62, 20.00, commission 33.90, dues 62.38, balanced)",
                splitCheck.ledgerFor(rideCap).getNetEarnings().equals(Money.of("115.62"))
                        && splitCheck.ledgerFor(noShowCap).getNetEarnings().equals(Money.of("20.00"))
                        && splitCheck.getTotalPlatformCommission().equals(Money.of("33.90"))
                        && rideCap.getDuesOwed().equals(Money.of("62.38"))
                        && splitCheck.isBalanced());

        // Bonus check 27: Location equality compares coordinates only
        check("Location equality ignores name label",
                new Location("Point A", 13.0732, 80.2609).equals(new Location("Point B", 13.0732, 80.2609)));

        // Bonus check 28: OutOfServiceAreaException outside Chennai Metro
        boolean outsideThrows = false;
        try {
            rideService.bookRide(cust1, ChennaiPlaces.EGMORE, ChennaiPlaces.OUTSIDE_MAHABALIPURAM,
                    VehicleType.CAB_ECONOMY, 1);
        } catch (OutOfServiceAreaException e) {
            outsideThrows = true;
        }
        check("Drop outside Chennai Metro -> OutOfServiceAreaException", outsideThrows);

        System.out.println("------------------------------------------------------------");
        System.out.println(String.format("SELFCHECK RESULT: %d / %d PASSED (%d FAILED)",
                passed, total, total - passed));
        if (passed != total) {
            System.exit(1);
        }
    }
}
