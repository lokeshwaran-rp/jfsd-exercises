package com.ridehailing.app;

import com.ridehailing.exception.RideHailingException;
import com.ridehailing.model.common.ChennaiPlaces;
import com.ridehailing.model.common.Location;
import com.ridehailing.model.payment.CashPayment;
import com.ridehailing.model.payment.PaymentMethod;
import com.ridehailing.model.ride.FareEstimate;
import com.ridehailing.model.ride.Ride;
import com.ridehailing.model.user.Captain;
import com.ridehailing.model.user.Customer;
import com.ridehailing.model.vehicle.VehicleType;
import com.ridehailing.service.CaptainService;
import com.ridehailing.service.CustomerService;
import com.ridehailing.service.EarningsService;
import com.ridehailing.service.FareService;
import com.ridehailing.service.RatingService;
import com.ridehailing.service.RideService;
import com.ridehailing.time.SimulatedClock;
import java.util.List;
import java.util.Scanner;

/**
 * Bonus interactive console menu activated only with --interactive flag.
 */
public final class ConsoleMenu {

    private final SimulatedClock clock;
    private final CustomerService customerService;
    private final CaptainService captainService;
    private final FareService fareService;
    private final RideService rideService;
    private final EarningsService earningsService;
    private final RatingService ratingService;

    public ConsoleMenu(SimulatedClock clock, CustomerService customerService, CaptainService captainService,
                       FareService fareService, RideService rideService,
                       EarningsService earningsService, RatingService ratingService) {
        this.clock = clock;
        this.customerService = customerService;
        this.captainService = captainService;
        this.fareService = fareService;
        this.rideService = rideService;
        this.earningsService = earningsService;
        this.ratingService = ratingService;
    }

    public void run() {
        Scanner scanner = new Scanner(System.in);
        while (true) {
            System.out.println("\n=== CHENNAI RIDE APP INTERACTIVE MENU (Clock: " + clock.now() + ") ===");
            System.out.println("1. Customer App: View Fare Estimates & Quick Book (Egmore -> Guindy)");
            System.out.println("2. Captain App: List Captains & Status");
            System.out.println("3. Operations Dashboard: Earnings & Leaderboard");
            System.out.println("4. Clock Menu: Advance +15 minutes");
            System.out.println("0. Exit");
            System.out.print("Choice: ");
            if (!scanner.hasNextLine()) {
                break;
            }
            String choice = scanner.nextLine().trim();
            try {
                switch (choice) {
                    case "1" -> quickCustomerFlow();
                    case "2" -> captainService.getAll().forEach(c ->
                            System.out.println("  " + c.getId() + " " + c.getName() + " [" + c.getStatus() + ", dues=" + c.getDuesOwed() + "]"));
                    case "3" -> {
                        System.out.println(earningsService.formatEndOfDayReport(captainService.getAll()));
                        System.out.println("Leaderboard:");
                        ratingService.leaderboard(captainService.getAll()).forEach(c -> System.out.println("  " + c));
                    }
                    case "4" -> {
                        clock.advanceMinutes(15);
                        System.out.println("Clock now: " + clock.now());
                    }
                    case "0" -> {
                        return;
                    }
                    default -> System.out.println("Invalid option.");
                }
            } catch (Exception ex) {
                System.out.println("Handled error: " + ex.getMessage());
            }
        }
    }

    private void quickCustomerFlow() throws RideHailingException {
        Customer c = customerService.getAll().get(0);
        Location pickup = c.getLocation();
        Location drop = ChennaiPlaces.GUINDY;
        List<FareEstimate> estimates = fareService.estimateAll(pickup, drop, clock.now(),
                rideService.getAllRides(), captainService.getAll());
        estimates.forEach(e -> System.out.println("  " + e));
        Ride ride = rideService.bookRide(c, pickup, drop, VehicleType.CAB_ECONOMY, 1, PaymentMethod.CASH);
        rideService.dispatch(ride);
        clock.advanceTo(ride.getCaptainEta());
        rideService.captainArrives(ride);
        rideService.startRide(ride, ride.revealOtpTo(c));
        clock.advanceTo(ride.getExpectedDropTime());
        rideService.reachDestination(ride);
        rideService.completeAndPay(ride, new CashPayment(ride.getCaptain()));
        System.out.println("Completed ride " + ride.getId() + " total " + ride.getReceipt().getTotal());
    }
}
