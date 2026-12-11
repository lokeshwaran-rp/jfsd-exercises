package com.ridehailing.app;

import com.ridehailing.exception.CaptainNotEligibleException;
import com.ridehailing.model.common.ChennaiPlaces;
import com.ridehailing.model.common.Money;
import com.ridehailing.model.user.Captain;
import com.ridehailing.model.user.Customer;
import com.ridehailing.model.vehicle.Auto;
import com.ridehailing.model.vehicle.Bike;
import com.ridehailing.model.vehicle.CabEconomy;
import com.ridehailing.model.vehicle.CabPremium;
import com.ridehailing.service.CaptainService;
import com.ridehailing.service.CustomerService;
import com.ridehailing.time.SimulatedClock;

/**
 * Seeds customers and captains (2+ per vehicle type across Chennai) deterministically.
 */
public final class ChennaiWorld {

    private ChennaiWorld() {
    }

    public static void seed(CustomerService customerService, CaptainService captainService, SimulatedClock clock)
            throws CaptainNotEligibleException {

        // Customers (all with wallets / UPI)
        customerService.register("Arun Krishnan", "+91 98401 11111", ChennaiPlaces.EGMORE, "arun@okhdfcbank", Money.of(1500));
        customerService.register("Divya Bharathi", "+91 98402 22222", ChennaiPlaces.T_NAGAR, "divya@okicici", Money.of(800));
        customerService.register("Karthik Subramanian", "+91 98403 33333", ChennaiPlaces.CHENNAI_CENTRAL, "karthik@oksbi", Money.of(100));
        customerService.register("Meenakshi Sundaram", "+91 98404 44444", ChennaiPlaces.VELACHERY, "meena@okaxis", Money.of(600));
        customerService.register("Praveen Kumar", "+91 98405 55555", ChennaiPlaces.GUINDY, "praveen@ybl", Money.of(500));

        // 2 Bike captains
        Captain c1 = captainService.register("Senthil Bike", "+91 90001 10001",
                new Bike("TN-01-AB-1001", "Honda Shine", "Black"));
        captainService.verifyAndGoOnline(c1, ChennaiPlaces.T_NAGAR, clock.now());

        // Bike captain with past rating 14/4 = 3.5 so a low 5th rating flags him
        Captain c2 = captainService.register("Mani Bike", "+91 90001 10002",
                new Bike("TN-09-CD-1002", "TVS Apache", "Red"), 40.0, 4, 14, Money.ZERO);
        captainService.verifyAndGoOnline(c2, ChennaiPlaces.GUINDY, clock.now());

        // 2 Auto captains
        // Auto captain near crossing Rs 500 cash dues (opens at Rs 460 -> crosses Rs 500 after a cash ride)
        Captain c3 = captainService.register("Murugan Auto", "+91 90002 20001",
                new Auto("TN-02-EF-2001", "Bajaj RE", "Yellow"), 60.0, 0, 0, Money.of(460));
        captainService.verifyAndGoOnline(c3, ChennaiPlaces.CHENNAI_CENTRAL, clock.now());

        Captain c4 = captainService.register("Velu Auto", "+91 90002 20002",
                new Auto("TN-10-GH-2002", "Piaggio Ape", "Yellow"));
        captainService.verifyAndGoOnline(c4, ChennaiPlaces.VELACHERY, clock.now());

        // 3 CabEconomy captains: one short-trip only near Egmore, one regular nearby, one KYC_PENDING
        Captain c5 = captainService.register("Ramesh CabEco Short", "+91 90003 30001",
                new CabEconomy("TN-07-JK-3001", "Maruti Dzire"), 8.0);
        captainService.verifyAndGoOnline(c5, ChennaiPlaces.EGMORE, clock.now());

        Captain c6 = captainService.register("Suresh CabEco", "+91 90003 30002",
                new CabEconomy("TN-09-LM-3002", "Hyundai Aura", "Silver"));
        captainService.verifyAndGoOnline(c6, ChennaiPlaces.CHENNAI_CENTRAL, clock.now());

        // Remains KYC_PENDING (never eligible for offers)
        captainService.register("Bala CabEco KYC", "+91 90003 30003",
                new CabEconomy("TN-01-NP-3003", "Tata Tigor"));

        // 2 CabPremium captains
        Captain c8 = captainService.register("Vikram CabPrem", "+91 90004 40001",
                new CabPremium("TN-11-QR-4001", "Toyota Innova Crysta", "Pearl White"));
        captainService.verifyAndGoOnline(c8, ChennaiPlaces.GUINDY, clock.now());

        Captain c9 = captainService.register("Ajith CabPrem", "+91 90004 40002",
                new CabPremium("TN-22-ST-4002", "Kia Carens", "Blue"));
        captainService.verifyAndGoOnline(c9, ChennaiPlaces.T_NAGAR, clock.now());
    }
}
