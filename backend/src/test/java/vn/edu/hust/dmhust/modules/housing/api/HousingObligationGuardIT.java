package vn.edu.hust.dmhust.modules.housing.api;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import vn.edu.hust.dmhust.modules.housing.application.HousingObligations;
import vn.edu.hust.dmhust.modules.housing.contract.GeneratedObligationProbe.ChangeKind;
import vn.edu.hust.dmhust.modules.housing.contract.GeneratedObligationProbe.HousingChange;
import vn.edu.hust.dmhust.modules.housing.support.FinanceObligationFixtures;
import vn.edu.hust.dmhust.modules.housing.support.HousingFixtures;
import vn.edu.hust.dmhust.modules.housing.support.HousingPrincipals;
import vn.edu.hust.dmhust.modules.housing.support.HousingWebIT;
import vn.edu.hust.dmhust.platform.error.DomainException;

/**
 * Housing calls Finance's generated-obligation guard (record 29 G-1, G-3, G-5, G-7) on real
 * PostgreSQL. The capacity revision is the housing change that exists today; rent-rate and
 * room-type changes call the same {@link HousingObligations} and are checked through it.
 *
 * <p>Fixture: room R of type T since 2026-01-01 moved to type U on 2026-11-05, so T is no longer
 * referenced (AC-S1-F04-004-01 still allows its capacity revision) but November lines of R may
 * still be attributed to T.
 */
class HousingObligationGuardIT extends HousingWebIT {

  private static final ZoneId VN = ZoneId.of("Asia/Ho_Chi_Minh");
  private static final LocalDate OPENED = LocalDate.of(2026, 1, 1);
  private static final LocalDate OCT = LocalDate.of(2026, 10, 1);
  private static final LocalDate NOV = LocalDate.of(2026, 11, 1);
  private static final LocalDate DEC = LocalDate.of(2026, 12, 1);
  private static final LocalDate JAN = LocalDate.of(2027, 1, 1);

  @Autowired PlatformTransactionManager transactions;
  @Autowired HousingObligations obligations;

  private FinanceObligationFixtures finance;
  private HousingFixtures.Type retired;
  private UUID room;
  private UUID student;

  @BeforeEach
  void retiredType() {
    finance = new FinanceObligationFixtures(jdbc, transactions);
    retired = fixtures.roomType(4, OPENED);
    HousingFixtures.Type current = fixtures.roomType(2, OPENED);
    room = fixtures.room(fixtures.building(5), "1", retired, OPENED);
    fixtures.association(room, current, LocalDate.of(2026, 11, 5));
    student = fixtures.student();
  }

  private Response revise(UUID type, int capacity) {
    return post(
        "/api/room-types/" + type + "/capacity-versions", "{\"bedCapacity\":" + capacity + "}");
  }

  private String versions(UUID type) {
    return String.join(
        ",",
        jdbc.queryForList(
            "SELECT version_number || ':' || bed_capacity FROM room_type_capacity_version"
                + " WHERE room_type_id = ? ORDER BY version_number",
            String.class,
            type));
  }

  private static Instant start(LocalDate day) {
    return day.atStartOfDay(VN).toInstant();
  }

  @Test
  @Tag("AC-S2-F15-004-05")
  @Tag("BR-RT-16")
  @Tag("BR-RM-55")
  void anUnpaidInvoiceThisMonthRefusesTheCapacityRevisionWithMonthsOnly() {
    UUID invoice = finance.issue(student, NOV, room, retired.id());
    var before = finance.counts();

    Response refused = revise(retired.id(), 6);

    assertThat(refused.status()).isEqualTo(409);
    assertThat(refused.body().get("success").asBoolean()).isFalse();
    assertThat(refused.errorCode()).isEqualTo("GENERATED_OBLIGATIONS_EXIST");
    assertThat(refused.body().get("error").get("message").asText()).contains("only after 2026-11");
    assertThat(refused.detailFields()).containsExactly("billingMonth");
    assertThat(refused.detailCodes()).containsExactly("BILLED_MONTH");
    assertThat(refused.body().get("error").get("details").get(0).get("message").asText())
        .isEqualTo("2026-11");
    // Data minimisation: no invoice, result or student id reaches the Housing Manager.
    assertThat(refused.body().toString())
        .doesNotContain(invoice.toString())
        .doesNotContain(student.toString());
    // Housing rolled back and Finance is untouched.
    assertThat(versions(retired.id())).isEqualTo("1:4");
    assertThat(audit("ROOM_TYPE_CAPACITY_REVISED", retired.id())).isZero();
    assertThat(finance.counts()).isEqualTo(before);
  }

  @Test
  @Tag("AC-S2-F15-004-05")
  @Tag("BR-RT-15")
  @Tag("BR-RT-16")
  @Tag("BR-RT-32")
  void aPaidInvoiceInALaterMonthAfterAGapStillRefuses() {
    UUID january = finance.issue(student, JAN, room, retired.id()); // December unbilled
    finance.pay(student, january);

    Response refused = revise(retired.id(), 6);

    assertThat(refused.status()).isEqualTo(409);
    assertThat(refused.errorCode()).isEqualTo("GENERATED_OBLIGATIONS_EXIST");
    assertThat(refused.body().get("error").get("details").get(0).get("message").asText())
        .isEqualTo("2027-01");
    assertThat(versions(retired.id())).isEqualTo("1:4");
  }

  @Test
  @Tag("AC-S2-F15-004-05")
  @Tag("BR-RT-16")
  void aNoChargeMonthThatTheChangeTouchesRefuses() {
    finance.noCharge(student, NOV, room, retired.id());

    Response refused = revise(retired.id(), 6);

    assertThat(refused.status()).isEqualTo(409);
    assertThat(refused.errorCode()).isEqualTo("GENERATED_OBLIGATIONS_EXIST");
    assertThat(versions(retired.id())).isEqualTo("1:4");
  }

  @Test
  @Tag("AC-S2-F15-004-05")
  @Tag("BR-RT-16")
  void aNoChargeMonthWithoutRetainedRoomsBlocksOnlyRoomsTheStudentUsed() {
    // The student has no residency this month, so the empty calculation rests on no room.
    finance.noChargeWithoutRooms(fixtures.student(), NOV);

    Response revised = revise(retired.id(), 6);

    assertThat(revised.status()).isEqualTo(201);
    assertThat(versions(retired.id())).isEqualTo("1:4,2:6");
  }

  @Test
  @Tag("AC-S2-F15-004-05")
  @Tag("BR-RT-32")
  void aChangeAfterTheLatestBilledMonthIsAllowed() {
    UUID october = finance.issue(student, OCT, room, retired.id());
    finance.pay(student, october);

    Response revised = revise(retired.id(), 6);

    assertThat(revised.status()).isEqualTo(201);
    assertThat(versions(retired.id())).isEqualTo("1:4,2:6");
    assertThat(audit("ROOM_TYPE_CAPACITY_REVISED", retired.id())).isEqualTo(1);
  }

  @Test
  @Tag("AC-S2-F15-004-05")
  void permissionAndCsrfAreCheckedBeforeFinanceIsAsked() throws Exception {
    finance.issue(student, NOV, room, retired.id());
    for (HousingPrincipals.Principal caller : HousingPrincipals.NOT_HOUSING_MANAGERS) {
      Response denied =
          call(
              HttpMethod.POST,
              "/api/room-types/" + retired.id() + "/capacity-versions",
              "{\"bedCapacity\":6}",
              caller.auth());
      assertThat(denied.status()).as(caller.label()).isEqualTo(403);
    }
    int withoutCsrf =
        mvc.perform(
                MockMvcRequestBuilders.post(
                        "/api/room-types/" + retired.id() + "/capacity-versions")
                    .with(HousingPrincipals.housingManager())
                    .contentType(MediaType.APPLICATION_JSON)
                    .content("{\"bedCapacity\":6}"))
            .andReturn()
            .getResponse()
            .getStatus();
    assertThat(withoutCsrf).isEqualTo(403);
    assertThat(versions(retired.id())).isEqualTo("1:4");
  }

  @Test
  @Tag("AC-S2-F15-004-05")
  @Tag("BR-RT-15")
  @Tag("BR-RT-32")
  @Tag("BR-RM-55")
  void rentRateAndRoomTypeChangesAreRefusedThroughTheSameCall() {
    finance.issue(student, NOV, room, retired.id());
    var tx = new TransactionTemplate(transactions);

    // A rent schedule of the type from December, bounded before January: November is untouched.
    tx.executeWithoutResult(s ->
        obligations.requireNoneGenerated(
            new HousingChange(
                Set.of(),
                Set.of(retired.id()),
                start(DEC),
                Optional.of(start(JAN)),
                ChangeKind.RENT_RATE)));
    // The same schedule one second earlier touches November.
    assertThatThrownBy(() ->
            tx.executeWithoutResult(s ->
                obligations.requireNoneGenerated(
                    new HousingChange(
                        Set.of(),
                        Set.of(retired.id()),
                        start(DEC).minusSeconds(1),
                        Optional.empty(),
                        ChangeKind.RENT_RATE))))
        .isInstanceOfSatisfying(
            DomainException.class,
            e -> {
              assertThat(e.code()).isEqualTo("GENERATED_OBLIGATIONS_EXIST");
              assertThat(e.details()).extracting(d -> d.message()).containsExactly("2026-11");
            });
    // A room's type change, scoped by room.
    assertThatThrownBy(() ->
            tx.executeWithoutResult(s ->
                obligations.requireNoneGenerated(
                    new HousingChange(
                        Set.of(room),
                        Set.of(),
                        start(LocalDate.of(2026, 11, 25)),
                        Optional.empty(),
                        ChangeKind.ROOM_TYPE))))
        .isInstanceOf(DomainException.class);
  }

  @Test
  @Tag("AC-S2-F15-004-05")
  @Tag("BR-RT-16")
  void aRefusedHousingWriteRollsBackAndLeavesFinanceUntouched() {
    finance.issue(student, NOV, room, retired.id());
    var before = finance.counts();
    long rents =
        count("SELECT count(*) FROM room_type_rent_price WHERE room_type_id = ?", retired.id());
    var tx = new TransactionTemplate(transactions);

    assertThatThrownBy(() ->
            tx.executeWithoutResult(s -> {
              jdbc.queryForList("SELECT id FROM room_type WHERE id = ? FOR UPDATE", retired.id());
              jdbc.update(
                  "INSERT INTO room_type_rent_price (id, room_type_id, monthly_rent,"
                      + " effective_from, created_at) VALUES (?, ?, 1500000, ?, now())",
                  UUID.randomUUID(),
                  retired.id(),
                  NOV.plusDays(25));
              obligations.requireNoneGenerated(
                  new HousingChange(
                      Set.of(),
                      Set.of(retired.id()),
                      start(NOV.plusDays(25)),
                      Optional.empty(),
                      ChangeKind.RENT_RATE));
            }))
        .isInstanceOf(DomainException.class);

    assertThat(
            count("SELECT count(*) FROM room_type_rent_price WHERE room_type_id = ?", retired.id()))
        .isEqualTo(rents);
    assertThat(finance.counts()).isEqualTo(before);
  }
}
