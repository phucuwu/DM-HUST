package vn.edu.hust.dmhust.system;

import org.junit.jupiter.api.MethodOrderer;
import org.junit.jupiter.api.Order;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestMethodOrder;
import vn.edu.hust.dmhust.system.JourneySupport.Route;

/**
 * Journey J2, departure and clearance (US-S3-F22-001; task T014). J2.1 starts from an issued,
 * unpaid invoice, so it needs the S2-F15 billing-batch routes (OPEN-7); J2.2 and J2.3 need the
 * S2-F16 claim and receipt routes (OPEN-2). On this commit none of them is mapped: each case is
 * checked against the request mappings first and BLOCKED with the missing routes named, before any
 * checkout is recorded, because the catalogue's step order puts the invoice before the departure.
 * When the routes arrive, each test fails until the step is implemented, so it can never pass
 * empty.
 */
@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
class DepartureClearanceJourneyIT extends SystemIT {

  static final Route CHECKOUT = new Route("POST", "/api/room-assignments/{assignmentId}/checkout");

  static final Route CLEARANCE = new Route("GET", "/api/clearances/{clearanceId}");

  @Test
  @Order(1)
  @Tag("AC-S3-F22-001-02")
  void j21AnIssuedInvoiceThenACheckoutReleasesTheBed() {
    // TC-S3-F22-001-11
    journey()
        .requireRoutes(
            JourneySupport.TC_11,
            RegistrationToPaymentJourneyIT.concat(
                RegistrationToPaymentJourneyIT.BILLING, new Route[] {CHECKOUT}));
    // The routes exist but the step is not written yet: logged BLOCKED, never PASS, and CI
    // stays green for the producers' own merges (T014).
    journey()
        .requirePresent(
            JourneySupport.TC_11,
            false,
            "journey step not written yet (T014): J2.1 starts from an issued invoice, which J1.6"
                + " (TC-S3-F22-001-06) cannot issue in the production configuration: the case"
                + " stays incomplete with ELECTRICITY and WATER ROOM_UTILITY_SOURCES gaps while"
                + " the Finance meter, reading and tariff routes are off by default");
  }

  @Test
  @Order(2)
  @Tag("AC-S3-F22-001-02")
  void j22ClearanceStaysNotClearedWithPositiveDebtAndAPendingClaim() {
    // TC-S3-F22-001-12
    journey()
        .requireRoutes(
            JourneySupport.TC_12,
            RegistrationToPaymentJourneyIT.concat(
                RegistrationToPaymentJourneyIT.CLAIM, new Route[] {CLEARANCE}));
    // The routes exist but the step is not written yet: logged BLOCKED, never PASS, and CI
    // stays green for the producers' own merges (T014).
    journey()
        .requirePresent(
            JourneySupport.TC_12,
            false,
            "journey step not written yet (T014): The S2-F16 claim routes exist now: implement J2.2 (task T014)");
  }

  @Test
  @Order(3)
  @Tag("AC-S3-F22-001-02")
  void j23ClearanceIsClearedAfterTheConfirmedReceipt() {
    // TC-S3-F22-001-13
    journey()
        .requireRoutes(
            JourneySupport.TC_13,
            RegistrationToPaymentJourneyIT.concat(
                RegistrationToPaymentJourneyIT.RECEIPT, new Route[] {CLEARANCE}));
    // The routes exist but the step is not written yet: logged BLOCKED, never PASS, and CI
    // stays green for the producers' own merges (T014).
    journey()
        .requirePresent(
            JourneySupport.TC_13,
            false,
            "journey step not written yet (T014): The S2-F16 receipt route exists now: implement J2.3 (task T014)");
  }
}
