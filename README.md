## ChargeSpot- Smart EV Charging Station Locator and Booking System
## 1. Project Overview
ChargeSpot is an Android application that helps electric vehicle (EV) drivers find charging stations,
manage their vehicles, reserve chargers, charge and pay for their sessions. Administrators use the same application to
manage stations and chargers, supervise user accounts, and follow platform usage through a dashboard, reports and charger utilization rates.
The application aims to make EV charging easier and more convenient.

## 2. Main Features

**Driver**
* **Account:** Create an account and log in or out using email and password (Firebase Authentication).
* **Profile:** View the profile and edit it, with validation of the updated data.
* **Vehicle Management:** Add and manage vehicle information.
* **Find Charging Stations:** Find nearby stations using GPS and filter them by selected criteria.
* **Charger Availability:** View charger status before booking.
* **Reservations:** Reserve a charger with date, start time, and end time selected.
* **Modify and Cancel Reservations:** View upcoming reservations, change the date and time, or cancel and release the charger slot.
* **Check-in:** Check in within the allowed time window, which starts the charging session and sets the charger to occupied.
* **Charging Session:** See the energy used and the charging cost.
* **Payment Methods:** Add and validate a card, save it, and use it when paying (simulated, no real payment gateway).
* **Charging History:** View previous sessions with date, station, energy and cost, along with the payment records.

**Administrator**
* **Station and Charger Management:** Add, edit and delete stations and chargers, and update charger status.
* **User Management:** Suspend and reactivate driver accounts.
* **Admin Dashboard:** Active stations, today's sessions and today's revenue, plus backup and recovery of system data..
* **Flagged Chargers:** View flagged and out-of-service chargers, and fix or remove them.
* **Historical Records:** View past station and charger changes, with date filtering.
* **Usage and Revenue Reports:** Daily, weekly and monthly reports of sessions, energy and revenue.
* **Charger Utilization:** Utilization rate for each charger, with the most and least used chargers.
* **Reservation Trends:** Booking and cancellation patterns.
* **Charger Port Registration:** Add a charger port to a station with connector type, AC/DC type and price per kWh, with validation.
* **Automatic Status Updates:** Simulated IoT sensor readings update charger availability automatically.
### How to run

**Option 1: install the APK**
1. Release Link- https://github.com/layanalmarri83-boop/ChargeSpot/releases/tag/v1.0.0 for APK file
2. Open it and allow installation from this source if asked.
3. Open ChargeSpot and log in with a test account.

**Option 2: run from source**
1. Clone the repository: `git clone https://github.com/layanalmarri83-boop/ChargeSpot
2. Open it in Android Studio and wait for the Gradle sync.
3. Add the Firebase file `google-services.json` to the `app/` folder (not included in the repository for security; provided by the team).
4. Run the app on an emulator or a phone.

  **Test accounts**

| Role | Email | Password |
|------|-------|----------|
| Driver | [testdriver@chargespot.com] | [testdriver@1234] |
| Admin | [admin@chargespot.com] | [admin@1234] |


**Course:** CS 1350 Software Engineering.

**Students** Layan Almarri, Jouri Alotaibi, Aroub Albarrak, Norah Alsuhibani, Salma Almutiri. Roaa Rahmoun 
