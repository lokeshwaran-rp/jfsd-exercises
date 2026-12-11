# Chennai Ride App — Core Java OOPs Engine

A pure Core Java 17 (zero external libraries, zero frameworks, zero database) ride-hailing engine set across **Chennai Metro**, built to demonstrate every major Object-Oriented Programming (OOP) concept cleanly and deterministically.

---

## 1. How to Compile & Run

### Option A — One-command build scripts

**Windows (`PowerShell` or `cmd`):**
```cmd
build.bat
```

**macOS / Linux:**
```bash
chmod +x build.sh
./build.sh
```

### Option B — Manual `javac` & `java`

```bash
# Clean and compile with Java 17 target
javac --release 17 -encoding UTF-8 -d out $(find src -name '*.java')

# Run the automated 28-check verification suite
java -Dfile.encoding=UTF-8 -Dstdout.encoding=UTF-8 -cp out com.ridehailing.check.SelfCheck

# Run the deterministic simulated working day (12 scenarios)
java -Dfile.encoding=UTF-8 -Dstdout.encoding=UTF-8 -cp out com.ridehailing.app.ChennaiRideApp

# Bonus: launch the interactive text menu
java -Dfile.encoding=UTF-8 -Dstdout.encoding=UTF-8 -cp out com.ridehailing.app.ChennaiRideApp --interactive
```

---

## 2. Architecture & Class Diagram (Mermaid)

```mermaid
classDiagram
    class User {
        <<abstract>>
        -String id
        -String name
        -String phone
        -Location location
        +getRoleLabel()* String
    }
    class Customer {
        -Money walletBalance
        -List~Ride~ rideHistory
        -List~OutstandingFee~ outstandingFees
        +getRideHistory() List~Ride~
        +deductWallet(Money)
    }
    class Captain {
        -Vehicle vehicle
        -CaptainStatus status
        -Money duesOwed
        +verifyKyc()
        +goOnline(Location, LocalDateTime)
        +isBlockedForCash() boolean
    }
    User <|-- Customer
    User <|-- Captain

    class Vehicle {
        <<abstract>>
        -String plateNumber
        -VehicleType type
        +calculateBaseFare(double, long)* Money
        +speedKmh()* int
        +commissionPercent()* int
    }
    class Bike
    class Auto
    class Cab {
        <<abstract>>
    }
    class CabEconomy
    class CabPremium
    Vehicle <|-- Bike
    Vehicle <|-- Auto
    Vehicle <|-- Cab
    Cab <|-- CabEconomy
    Cab <|-- CabPremium
    Captain *-- Vehicle

    class Payable {
        <<interface>>
        +method() PaymentMethod
        +pay(Money) boolean
    }
    Payable <|.. WalletPayment
    Payable <|.. UpiPayment
    Payable <|.. CashPayment

    class Notifier {
        <<interface>>
        +handles(RideEvent) boolean
        +notify(RideEvent, Ride, String)
    }
    Notifier <|.. PushNotifier
    Notifier <|.. SmsNotifier
    Notifier <|.. WhatsAppNotifier

    class Ride {
        -RideRequest request
        -RideStatus status
        -FareEstimate estimate
        -FareReceipt receipt
        +assignCaptain(...)
        +start(String, LocalDateTime, int)
        +complete(...)
    }
    Ride *-- RideRequest
    Ride *-- FareEstimate
    Ride o-- FareReceipt
    Ride o-- Captain
    Ride o-- Customer
```

---

## 3. OOPs Concept Mapping (Rubric Table)

| # | OOPs / Java Concept | Where Applied (Class + Method / Member) | Why This Design Matters |
|---|---|---|---|
| 1 | **Abstraction (Abstract Classes)** | `User` (`getRoleLabel()`), `Vehicle` (`calculateBaseFare`, `speedKmh`, `commissionPercent`), `Cab` | Separates shared state (`id`, `name`, `plateNumber`, `minimumFare`) from vehicle- or role-specific pricing and speed rules without duplicating code. |
| 2 | **Inheritance Hierarchy** | `Customer extends User`, `Captain extends User`; `Bike`, `Auto`, `Cab` extend `Vehicle`; `CabEconomy` & `CabPremium` extend `Cab` | 3-level hierarchy on `CabPremium -> Cab -> Vehicle` avoids duplicating per-km, per-min, and cancellation logic across vehicles. |
| 3 | **Interfaces & Polymorphism** | `Payable` (`pay`, `method`, `status`) implemented by `WalletPayment`, `UpiPayment`, `CashPayment`; `Notifier` (`handles`, `notify`) implemented by `PushNotifier`, `SmsNotifier`, `WhatsAppNotifier` | `RideService` processes payments and fans out ride lifecycle events through `Payable` and `Notifier` without `if/else` switching on concrete types. |
| 4 | **Encapsulation & Defensive Copying** | `Customer.getRideHistory()` & `Customer.getOutstandingFees()` return `Collections.unmodifiableList(...)`; `Ride.revealOtpTo(User)` checks `caller.equals(request.getCustomer())` | Prevents callers from mutating internal collections, faking OTPs, or bypassing wallet/ride state checks. |
| 5 | **Immutability & Value Objects** | `Money` (`final`, `private final BigDecimal amount`, `HALF_UP` rounding, non-negative check), `Location` (`equals`/`hashCode` compare coordinates only), `RideRequest`, `FareEstimate`, `FareReceipt`, `TimelineEntry` | Eliminates accidental aliasing bugs and floating-point paisa drift in financial calculations. |
| 6 | **State Machine Enforcement** | `RideStatus` transitions enforced inside `Ride` (`assignCaptain`, `markArrived`, `start`, `reachDestination`, `complete`, `cancel`, `changeDestination`) | Illegal transitions (e.g., starting before arriving, cancelling `IN_PROGRESS`, rating a `CANCELLED` ride) throw `InvalidRideStatusException`. |
| 7 | **Enums with Behaviour & Data** | `VehicleType` (capacity & display label), `RideStatus` (`isActive()`, `isTerminal()`), `CancellationReason`, `RideEvent`, `CaptainStatus`, `PaymentMethod` | Eliminates magic strings and keeps domain metadata right next to the constants. |
| 8 | **Custom Exception Hierarchy** | Checked `RideHailingException` + 10 typed subclasses (`InvalidBookingException`, `OutOfServiceAreaException`, `ActiveRideExistsException`, `PaymentPendingException`, `NoCaptainAvailableException`, `CaptainNotEligibleException`, `CaptainBusyException`, `InvalidRideStatusException`, `InvalidOtpException`, `InsufficientWalletBalanceException`) | Forces callers to handle expected business failures explicitly while failing fast with standard unchecked exceptions on programming errors. |
| 9 | **Determinism & Testability** | `SimulatedClock` (replaces `LocalDateTime.now()`), seeded `Random(42)` passed into OTP generation & UPI outage checks | Guarantees bit-for-bit identical output across runs (`output.txt`) and repeatable edge-case testing. |

---

## 4. Checked vs. Unchecked Exception Rationale

- **Checked (`RideHailingException` subclasses):** Represent *recoverable domain/business outcomes* that a caller (UI, controller, or retry loop) must explicitly handle — such as `NoCaptainAvailableException`, `InsufficientWalletBalanceException` (offer Cash/UPI fallback), `PaymentPendingException` (block new booking until settled), `InvalidOtpException` (show remaining attempts or cancel after 3 tries), `InvalidRideStatusException`, `OutOfServiceAreaException`, `InvalidBookingException`, `ActiveRideExistsException`, `CaptainBusyException`, and `CaptainNotEligibleException`.
- **Unchecked (`IllegalArgumentException`, `IllegalStateException`, `UnsupportedOperationException`):** Represent *developer/contract violations* or impossible states — such as negative `Money` (`Money.of(10).minus(Money.of(20))`), invalid Tamil Nadu registration plates (`KA-01-AB-1234`), unauthorized callers calling `ride.revealOtpTo(otherCustomer)`, or mutating unmodifiable lists (`customer.getRideHistory().add(...)`).

---

## 5. Verification & Sample Output

- `SelfCheck.java` runs **28 automated assertions** (all 25 baseline rubric checks + Worked Example 3 exact paisa split + `Location` coordinate equality + `OutOfServiceAreaException` outside Chennai Metro) and exits `0` only when **28 / 28 PASS**.
- `output.txt` captures the full UTF-8 run of both `SelfCheck` and the 12-scenario `ChennaiRideApp` simulated working day (`Books balanced : YES`).
- Bonus extensions included: `WhatsAppNotifier`, `ChennaiRideApp --interactive` console menu (`ConsoleMenu`), Worked Example 3 ledger verification in `SelfCheck`, and the Mermaid class diagram above.
