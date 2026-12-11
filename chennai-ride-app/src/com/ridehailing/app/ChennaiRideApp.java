package com.ridehailing.app;

import com.ridehailing.exception.RideHailingException;
import com.ridehailing.model.common.ChennaiPlaces;
import com.ridehailing.model.common.Money;
import com.ridehailing.model.payment.CashPayment;
import com.ridehailing.model.payment.PaymentMethod;
import com.ridehailing.model.payment.UpiPayment;
import com.ridehailing.model.payment.WalletPayment;
import com.ridehailing.model.ride.FareEstimate;
import com.ridehailing.model.ride.Ride;
import com.ridehailing.model.user.Captain;
import com.ridehailing.model.user.Customer;
import com.ridehailing.model.vehicle.VehicleType;
import com.ridehailing.notification.NotificationLog;
import com.ridehailing.notification.Notifier;
import com.ridehailing.notification.PushNotifier;
import com.ridehailing.notification.SmsNotifier;
import com.ridehailing.notification.WhatsAppNotifier;
import com.ridehailing.service.CaptainService;
import com.ridehailing.service.CustomerService;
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
 * Entry point simulating one working day in Chennai across all 12 required scenarios.
 */
public class ChennaiRideApp {

    public static void main(String[] args) {
        SimulatedClock clock = new SimulatedClock(LocalDateTime.of(2026, 12, 11, 8, 30));
        Random seededRandom = new Random(42L);

        CustomerService customerService = new CustomerService();
        CaptainService captainService = new CaptainService();
        FareService fareService = new FareService();
        MatchingService matchingService = new MatchingService();
        PaymentService paymentService = new PaymentService();
        EarningsService earningsService = new EarningsService();
        RatingService ratingService = new RatingService();
        NotificationLog notificationLog = new NotificationLog(clock);

        List<Notifier> notifiers = List.of(
                new PushNotifier(notificationLog),
                new SmsNotifier(notificationLog),
                new WhatsAppNotifier(notificationLog)
        );

        RideService rideService = new RideService(
                clock, seededRandom, captainService, fareService,
                matchingService, paymentService, earningsService, notifiers);

        try {
            ChennaiWorld.seed(customerService, captainService, clock);
        } catch (RideHailingException ex) {
            System.out.println("Seed error: " + ex.getMessage());
            return;
        }

        if (args.length > 0 && "--interactive".equalsIgnoreCase(args[0])) {
            new ConsoleMenu(clock, customerService, captainService, fareService,
                    rideService, earningsService, ratingService).run();
            return;
        }

        List<Customer> customers = customerService.getAll();
        Customer arun = customers.get(0);    // Egmore
        Customer divya = customers.get(1);   // T. Nagar
        Customer karthik = customers.get(2); // Chennai Central
        Customer meena = customers.get(3);   // Velachery
        Customer praveen = customers.get(4); // Guindy

        Ride r2Happy = null;
        Ride r3Long = null;
        Ride r7ChangeDest = null;
        Ride r7EndEarly = null;
        Ride r8UpiOutage = null;
        Ride r9Cash = null;
        Ride r10Night = null;

        System.out.println("============================================================");
        System.out.println("CHENNAI RIDE APP — SIMULATED WORKING DAY (" + clock.now().toLocalDate() + ")");
        System.out.println("============================================================\n");

        // 1. Fare estimates for Egmore -> Tambaram at 9:10 AM
        clock.advanceTo(LocalDateTime.of(2026, 12, 11, 9, 10));
        System.out.println("--- 1. Fare Estimates: Egmore -> Tambaram at " + clock.now().toLocalTime() + " ---");
        List<FareEstimate> estimates = fareService.estimateAll(
                ChennaiPlaces.EGMORE, ChennaiPlaces.TAMBARAM, clock.now(),
                rideService.getAllRides(), captainService.getAll());
        for (FareEstimate est : estimates) {
            System.out.println("  " + est);
        }

        // 2. Happy path: Cab Economy Egmore -> Tambaram paid by Wallet
        System.out.println("\n--- 2. Happy Path: Cab Economy Egmore -> Tambaram (Wallet) ---");
        try {
            r2Happy = rideService.bookRide(arun, ChennaiPlaces.EGMORE, ChennaiPlaces.TAMBARAM,
                    VehicleType.CAB_ECONOMY, 2, PaymentMethod.WALLET);
            List<String> log = rideService.dispatch(r2Happy);
            log.forEach(System.out::println);

            clock.advanceTo(r2Happy.getCaptainEta());
            rideService.captainArrives(r2Happy);
            clock.advanceMinutes(2);
            rideService.startRide(r2Happy, r2Happy.revealOtpTo(arun));
            clock.advanceTo(r2Happy.getExpectedDropTime());
            rideService.reachDestination(r2Happy);
            rideService.completeAndPay(r2Happy, new WalletPayment(arun));

            System.out.print(r2Happy.timelineAsText());
            System.out.println("Receipt:\n" + r2Happy.getReceipt().formatText());
            // Captain repositions from Tambaram suburb back toward T. Nagar city hub
            r2Happy.getCaptain().goOffline();
            r2Happy.getCaptain().goOnline(ChennaiPlaces.T_NAGAR, clock.now());
        } catch (RideHailingException ex) {
            System.out.println("Handled business failure: " + ex.getMessage());
        }

        // 3. Rejections: long trip where nearest CabEconomy captain rejects (max 8 km), next accepts
        System.out.println("\n--- 3. Captain Rejection & Next Match ---");
        try {
            clock.advanceMinutes(10);
            arun.updateLocation(ChennaiPlaces.EGMORE);
            r3Long = rideService.bookRide(arun, ChennaiPlaces.EGMORE, ChennaiPlaces.CHENNAI_AIRPORT,
                    VehicleType.CAB_ECONOMY, 1, PaymentMethod.CASH);
            List<String> log = rideService.dispatch(r3Long);
            log.forEach(System.out::println);
            clock.advanceTo(r3Long.getCaptainEta());
            rideService.captainArrives(r3Long);
            clock.advanceMinutes(1);
            rideService.startRide(r3Long, r3Long.revealOtpTo(arun));
            clock.advanceTo(r3Long.getExpectedDropTime());
            rideService.reachDestination(r3Long);
            rideService.completeAndPay(r3Long, new CashPayment(r3Long.getCaptain()));
            System.out.println("Completed after rejection fallback: " + r3Long.getId()
                    + " total=" + r3Long.getReceipt().getTotal());
        } catch (RideHailingException ex) {
            System.out.println("Handled business failure: " + ex.getMessage());
        }

        // 4. Late cancellation: customer cancels 4 minutes after assignment; fee appears on next ride
        System.out.println("\n--- 4. Late Cancellation & Fee Carry-Forward ---");
        try {
            clock.advanceMinutes(5);
            divya.updateLocation(ChennaiPlaces.T_NAGAR);
            Ride lateCancelRide = rideService.bookRide(divya, ChennaiPlaces.T_NAGAR, ChennaiPlaces.EGMORE,
                    VehicleType.BIKE, 1, PaymentMethod.CASH);
            rideService.dispatch(lateCancelRide);
            clock.advanceMinutes(4);
            Money fee = rideService.cancelByCustomer(lateCancelRide);
            System.out.println("Divya cancelled " + lateCancelRide.getId() + " after 4 min -> fee=" + fee);

            clock.advanceMinutes(2);
            Ride divyaNext = rideService.bookRide(divya, ChennaiPlaces.T_NAGAR, ChennaiPlaces.EGMORE,
                    VehicleType.BIKE, 1, PaymentMethod.WALLET);
            rideService.dispatch(divyaNext);
            clock.advanceTo(divyaNext.getCaptainEta());
            rideService.captainArrives(divyaNext);
            clock.advanceMinutes(1);
            rideService.startRide(divyaNext, divyaNext.revealOtpTo(divya));
            clock.advanceTo(divyaNext.getExpectedDropTime());
            rideService.reachDestination(divyaNext);
            rideService.completeAndPay(divyaNext, new WalletPayment(divya));
            System.out.println("Divya next ride " + divyaNext.getId()
                    + " included previous fee=" + divyaNext.getReceipt().getPreviousFees()
                    + ", total=" + divyaNext.getReceipt().getTotal());
            ratingService.rateCaptain(divyaNext, 5);
            ratingService.rateCustomer(divyaNext, 5);
        } catch (RideHailingException ex) {
            System.out.println("Handled business failure: " + ex.getMessage());
        }

        // 5. No-show: captain waits 5 minutes and cancels; fee carried forward
        System.out.println("\n--- 5. Customer No-Show & Fee Carry-Forward ---");
        try {
            clock.advanceMinutes(5);
            Ride noShowRide = rideService.bookRide(karthik, ChennaiPlaces.CHENNAI_CENTRAL, ChennaiPlaces.EGMORE,
                    VehicleType.AUTO, 1, PaymentMethod.WALLET);
            rideService.dispatch(noShowRide);
            clock.advanceTo(noShowRide.getCaptainEta());
            rideService.captainArrives(noShowRide);
            clock.advanceMinutes(5);
            Money noShowFee = rideService.cancelNoShow(noShowRide);
            System.out.println("No-show recorded on " + noShowRide.getId() + " -> fee=" + noShowFee
                    + " (carried on Karthik: " + karthik.getTotalOutstandingFees() + ")");
        } catch (RideHailingException ex) {
            System.out.println("Handled business failure: " + ex.getMessage());
        }

        // 6. Wrong OTP twice then right one; then separate ride with 3 wrong OTPs (auto-cancelled)
        System.out.println("\n--- 6. OTP Retries & 3-Strike Auto-Cancel ---");
        try {
            clock.advanceMinutes(5);
            Ride otpRetryRide = rideService.bookRide(meena, ChennaiPlaces.VELACHERY, ChennaiPlaces.T_NAGAR,
                    VehicleType.AUTO, 2, PaymentMethod.CASH);
            rideService.dispatch(otpRetryRide);
            clock.advanceTo(otpRetryRide.getCaptainEta());
            rideService.captainArrives(otpRetryRide);
            for (int attempt = 1; attempt <= 2; attempt++) {
                try {
                    rideService.startRide(otpRetryRide, "0000");
                } catch (RideHailingException ex) {
                    System.out.println("Attempt " + attempt + " failed: " + ex.getMessage());
                }
            }
            rideService.startRide(otpRetryRide, otpRetryRide.revealOtpTo(meena));
            System.out.println("OTP succeeded on 3rd try for " + otpRetryRide.getId());
            clock.advanceTo(otpRetryRide.getExpectedDropTime());
            rideService.reachDestination(otpRetryRide);
            rideService.completeAndPay(otpRetryRide, new CashPayment(otpRetryRide.getCaptain()));
            ratingService.rateCaptain(otpRetryRide, 5);
            ratingService.rateCustomer(otpRetryRide, 5);

            clock.advanceMinutes(5);
            Ride otpFailRide = rideService.bookRide(praveen, ChennaiPlaces.GUINDY, ChennaiPlaces.T_NAGAR,
                    VehicleType.BIKE, 1, PaymentMethod.CASH);
            rideService.dispatch(otpFailRide);
            clock.advanceTo(otpFailRide.getCaptainEta());
            rideService.captainArrives(otpFailRide);
            for (int attempt = 1; attempt <= 3; attempt++) {
                try {
                    rideService.startRide(otpFailRide, "9999");
                } catch (RideHailingException ex) {
                    System.out.println("Separate ride attempt " + attempt + ": " + ex.getMessage());
                }
            }
            System.out.println("Ride " + otpFailRide.getId() + " final status=" + otpFailRide.getStatus()
                    + ", reason=" + otpFailRide.getCancellationReason() + ", fee=" + otpFailRide.getCancellationFee());
        } catch (RideHailingException ex) {
            System.out.println("Handled business failure: " + ex.getMessage());
        }

        // 7. Change destination mid-trip and end early on another ride
        System.out.println("\n--- 7. Change Destination Mid-Trip & End Early ---");
        try {
            clock.advanceMinutes(5);
            praveen.updateLocation(ChennaiPlaces.GUINDY);
            r7ChangeDest = rideService.bookRide(praveen, ChennaiPlaces.GUINDY, ChennaiPlaces.EGMORE,
                    VehicleType.CAB_PREMIUM, 2, PaymentMethod.WALLET);
            rideService.dispatch(r7ChangeDest);
            clock.advanceTo(r7ChangeDest.getCaptainEta());
            rideService.captainArrives(r7ChangeDest);
            rideService.startRide(r7ChangeDest, r7ChangeDest.revealOtpTo(praveen));
            clock.advanceMinutes(6);
            rideService.changeDestination(r7ChangeDest, ChennaiPlaces.KOYAMBEDU);
            clock.advanceTo(r7ChangeDest.getExpectedDropTime());
            rideService.reachDestination(r7ChangeDest);
            rideService.completeAndPay(r7ChangeDest, new WalletPayment(praveen));
            System.out.println("Destination changed ride " + r7ChangeDest.getId()
                    + " actualDistance=" + String.format("%.2f km", r7ChangeDest.actualDistanceKm())
                    + ", total=" + r7ChangeDest.getReceipt().getTotal());
            ratingService.rateCaptain(r7ChangeDest, 5);
            ratingService.rateCustomer(r7ChangeDest, 4);

            clock.advanceMinutes(5);
            divya.updateLocation(ChennaiPlaces.GUINDY);
            r7EndEarly = rideService.bookRide(divya, ChennaiPlaces.GUINDY, ChennaiPlaces.TAMBARAM,
                    VehicleType.BIKE, 1, PaymentMethod.CASH);
            rideService.dispatch(r7EndEarly);
            clock.advanceTo(r7EndEarly.getCaptainEta());
            rideService.captainArrives(r7EndEarly);
            rideService.startRide(r7EndEarly, r7EndEarly.revealOtpTo(divya));
            clock.advanceMinutes(5);
            rideService.endEarly(r7EndEarly);
            rideService.completeAndPay(r7EndEarly, new CashPayment(r7EndEarly.getCaptain()));
            System.out.println("Ended early ride " + r7EndEarly.getId()
                    + " actualDistance=" + String.format("%.2f km", r7EndEarly.actualDistanceKm())
                    + ", total=" + r7EndEarly.getReceipt().getTotal());
            // Give Mani Bike (flagged candidate: opened 4 ratings = 14) a 2-star 5th rating -> avg 16/5 = 3.2 < 4.0
            ratingService.rateCaptain(r7EndEarly, 2);
            ratingService.rateCustomer(r7EndEarly, 5);
        } catch (RideHailingException ex) {
            System.out.println("Handled business failure: " + ex.getMessage());
        }

        // 8. UPI failure during bank outage -> PAYMENT_PENDING -> booking refused -> retry with Cash succeeds
        System.out.println("\n--- 8. UPI Outage -> PAYMENT_PENDING -> Booking Refused -> Retry with Cash ---");
        try {
            LocalDateTime outageStart = clock.now();
            LocalDateTime outageEnd = outageStart.plusHours(1);
            r8UpiOutage = rideService.bookRide(karthik, ChennaiPlaces.CHENNAI_CENTRAL, ChennaiPlaces.EGMORE,
                    VehicleType.AUTO, 1, PaymentMethod.UPI);
            rideService.dispatch(r8UpiOutage);
            clock.advanceTo(r8UpiOutage.getCaptainEta());
            rideService.captainArrives(r8UpiOutage);
            rideService.startRide(r8UpiOutage, r8UpiOutage.revealOtpTo(karthik));
            clock.advanceTo(r8UpiOutage.getExpectedDropTime());
            rideService.reachDestination(r8UpiOutage);

            rideService.completeAndPay(r8UpiOutage,
                    new UpiPayment(karthik.getUpiId(), clock.now(), outageStart, outageEnd, seededRandom));
            System.out.println("After UPI outage: status=" + r8UpiOutage.getStatus()
                    + ", due=" + r8UpiOutage.getReceipt().getTotal());

            try {
                rideService.bookRide(karthik, ChennaiPlaces.EGMORE, ChennaiPlaces.T_NAGAR,
                        VehicleType.BIKE, 1, PaymentMethod.CASH);
            } catch (RideHailingException ex) {
                System.out.println("Blocked new booking as expected: " + ex.getMessage());
            }

            rideService.completeAndPay(r8UpiOutage, new CashPayment(r8UpiOutage.getCaptain()));
            System.out.println("Retry with Cash succeeded: status=" + r8UpiOutage.getStatus()
                    + ", captain dues=" + r8UpiOutage.getCaptain().getDuesOwed());
            ratingService.rateCaptain(r8UpiOutage, 4);
            ratingService.rateCustomer(r8UpiOutage, 5);
        } catch (RideHailingException ex) {
            System.out.println("Handled business failure: " + ex.getMessage());
        }

        // 9. Cash dues: captain who crossed Rs 500 dues is skipped for next cash ride
        System.out.println("\n--- 9. Captain Crosses Rs 500 Dues & Is Skipped on Next Cash Ride ---");
        try {
            clock.advanceMinutes(5);
            karthik.updateLocation(ChennaiPlaces.CHENNAI_CENTRAL);
            r9Cash = rideService.bookRide(karthik, ChennaiPlaces.CHENNAI_CENTRAL, ChennaiPlaces.KOYAMBEDU,
                    VehicleType.AUTO, 1, PaymentMethod.CASH);
            List<String> offerLog = rideService.dispatch(r9Cash);
            offerLog.forEach(System.out::println);
            clock.advanceTo(r9Cash.getCaptainEta());
            rideService.captainArrives(r9Cash);
            rideService.startRide(r9Cash, r9Cash.revealOtpTo(karthik));
            clock.advanceTo(r9Cash.getExpectedDropTime());
            rideService.reachDestination(r9Cash);
            rideService.completeAndPay(r9Cash, new CashPayment(r9Cash.getCaptain()));
            ratingService.rateCaptain(r9Cash, 4);
            ratingService.rateCustomer(r9Cash, 4);
        } catch (RideHailingException ex) {
            System.out.println("Handled business failure: " + ex.getMessage());
        }

        // 10. Night ride at 11:30 PM with FIRSTRIDE coupon
        System.out.println("\n--- 10. Night Ride at 11:30 PM with FIRSTRIDE Coupon ---");
        try {
            clock.advanceTo(LocalDateTime.of(2026, 12, 11, 23, 30));
            if (r3Long != null && r3Long.getCaptain() != null) {
                r3Long.getCaptain().goOffline();
                r3Long.getCaptain().goOnline(ChennaiPlaces.T_NAGAR, clock.now());
            }
            arun.updateLocation(ChennaiPlaces.EGMORE);
            r10Night = rideService.bookRide(arun, ChennaiPlaces.EGMORE, ChennaiPlaces.TAMBARAM,
                    VehicleType.CAB_ECONOMY, 1, PaymentMethod.UPI, FareService.COUPON_FIRSTRIDE);
            rideService.dispatch(r10Night);
            clock.advanceTo(r10Night.getCaptainEta());
            rideService.captainArrives(r10Night);
            rideService.startRide(r10Night, r10Night.revealOtpTo(arun));
            clock.advanceTo(r10Night.getExpectedDropTime());
            rideService.reachDestination(r10Night);
            rideService.completeAndPay(r10Night, new UpiPayment(arun.getUpiId(), clock.now(), seededRandom));
            System.out.println("Night Receipt:\n" + r10Night.getReceipt().formatText());
            ratingService.rateCaptain(r10Night, 5);
            ratingService.rateCustomer(r10Night, 5);
        } catch (RideHailingException ex) {
            System.out.println("Handled business failure: " + ex.getMessage());
        }

        // 11. Ratings for remaining completed rides, leaderboard and flagged captains
        System.out.println("\n--- 11. Ratings, Leaderboard & Flagged Captains ---");
        try {
            if (r2Happy != null && !r2Happy.isCaptainRated()) {
                ratingService.rateCaptain(r2Happy, 5);
                ratingService.rateCustomer(r2Happy, 5);
            }
            if (r3Long != null && !r3Long.isCaptainRated()) {
                ratingService.rateCaptain(r3Long, 4);
                ratingService.rateCustomer(r3Long, 5);
            }
        } catch (RideHailingException ex) {
            System.out.println("Handled rating error: " + ex.getMessage());
        }

        System.out.println("Captain Leaderboard:");
        for (Captain c : ratingService.leaderboard(captainService.getAll())) {
            System.out.printf("  %s %-20s | avg=%.2f (%d ratings) | status=%s%n",
                    c.getId(), c.getName(), c.getAverageRating(), c.getRatingCount(), c.getStatus());
        }
        System.out.println("Flagged Captains (< 4.0 avg with >= 5 ratings):");
        for (Captain flagged : ratingService.flaggedCaptains(captainService.getAll())) {
            System.out.println("  FLAGGED: " + flagged.getId() + " " + flagged.getName()
                    + " avg=" + flagged.getAverageRating() + " (" + flagged.getRatingCount() + " ratings)");
        }

        // 12. End-of-day report
        System.out.println("\n--- 12. End-of-Day Earnings Report ---");
        System.out.print(earningsService.formatEndOfDayReport(captainService.getAll()));
        System.out.println("Total notifications logged: " + notificationLog.getAll().size());
    }
}
