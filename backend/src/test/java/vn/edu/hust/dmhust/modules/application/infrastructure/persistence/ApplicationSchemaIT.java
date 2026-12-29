package vn.edu.hust.dmhust.modules.application.infrastructure.persistence;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.sql.Timestamp;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;
import vn.edu.hust.dmhust.modules.housing.support.HousingFixtures;
import vn.edu.hust.dmhust.support.PostgresIT;

/**
 * T005: the database rules of the {@code application} changesets (specs/013-s2-applications
 * data-model.md, G6 14-approval-record-s2-f13.md AR-2). Rows here are fixtures: no operation writes
 * them yet. The context starting at all proves Liquibase ran and {@code ddl-auto: validate} passed
 * for {@code IntakeEntity}.
 */
class ApplicationSchemaIT extends PostgresIT {

  private static final Instant AT = Instant.parse("2026-07-01T00:00:00Z");
  private static final LocalDate START = LocalDate.of(2026, 9, 1);
  private static final LocalDate END = LocalDate.of(2027, 1, 31);

  @Autowired JdbcTemplate jdbc;

  private static void refused(Runnable write, String constraint) {
    assertThatThrownBy(write::run)
        .isInstanceOf(DataIntegrityViolationException.class)
        .hasMessageContaining(constraint);
  }

  /** Any account will do for the actor columns. */
  private UUID actor(HousingFixtures fixtures) {
    return fixtures.student();
  }

  private UUID intake(UUID by) {
    UUID id = UUID.randomUUID();
    jdbc.update(
        "INSERT INTO intake (id, name, opens_at, closes_at, stay_start, stay_end,"
            + " allocation_closes_at, created_at, created_by)"
            + " VALUES (?, 'Fixture intake', ?, ?, ?, ?, ?, now(), ?)",
        id,
        Timestamp.from(AT),
        Timestamp.from(AT.plusSeconds(14 * 86_400)),
        START,
        END,
        Timestamp.from(AT.plusSeconds(45 * 86_400)),
        by);
    return id;
  }

  private UUID application(UUID intake, UUID student, String status) {
    UUID id = UUID.randomUUID();
    jdbc.update(
        "INSERT INTO accommodation_application (id, reference, intake_id, student_account_id,"
            + " status, stay_start, stay_end, claims_disability, claims_hardship,"
            + " declaration_accepted, submitted_at, application_time, revision)"
            + " VALUES (?, ?, ?, ?, ?, ?, ?, false, false, true, now(), now(), 1)",
        id,
        "APP-T-" + id.toString().substring(0, 8),
        intake,
        student,
        status,
        START,
        END);
    return id;
  }

  private UUID rejection(UUID application, UUID by) {
    UUID id = UUID.randomUUID();
    jdbc.update(
        "INSERT INTO application_review (id, application_id, application_revision, decision,"
            + " reason, disability_point, hardship_point, decided_by, decided_at,"
            + " appeal_open_until) VALUES (?, ?, 1, 'REJECTED', 'Fixture', 0, 0, ?, now(),"
            + " now() + interval '8 days')",
        id,
        application,
        by);
    return id;
  }

  private void appeal(UUID review, UUID application) {
    jdbc.update(
        "INSERT INTO application_appeal (id, rejection_review_id, application_id, reason,"
            + " filed_at, status) VALUES (?, ?, ?, 'Please reconsider', now(), 'PENDING')",
        UUID.randomUUID(),
        review,
        application);
  }

  @Test
  void aStudentHasOneActiveApplicationPerIntake_untilItIsWithdrawn() {
    HousingFixtures fixtures = new HousingFixtures(jdbc);
    UUID intake = intake(actor(fixtures));
    UUID student = fixtures.student();
    UUID first = application(intake, student, "SUBMITTED");

    refused(() -> application(intake, student, "UNDER_REVIEW"), "uq_application_active_per_intake");

    jdbc.update("UPDATE accommodation_application SET status = 'WITHDRAWN' WHERE id = ?", first);
    application(intake, student, "SUBMITTED");
    application(intake, student, "REJECTED");
  }

  @Test
  void theReferenceSequenceIssuesAscendingNumbers() {
    Long first = jdbc.queryForObject("SELECT nextval('application_reference_seq')", Long.class);
    Long second = jdbc.queryForObject("SELECT nextval('application_reference_seq')", Long.class);
    assertThat(second).isGreaterThan(first);
  }

  @Test
  void onlyKnownStatusesAndOrderedStayDatesAreAccepted() {
    HousingFixtures fixtures = new HousingFixtures(jdbc);
    UUID intake = intake(actor(fixtures));
    refused(() -> application(intake, fixtures.student(), "RESERVED"), "ck_application_status");
    refused(
        () ->
            jdbc.update(
                "INSERT INTO accommodation_application (id, reference, intake_id,"
                    + " student_account_id, status, stay_start, stay_end, claims_disability,"
                    + " claims_hardship, declaration_accepted, submitted_at, application_time,"
                    + " revision) VALUES (?, 'APP-T-STAY', ?, ?, 'SUBMITTED', ?, ?, false, false,"
                    + " true, now(), now(), 1)",
                UUID.randomUUID(),
                intake,
                fixtures.student(),
                END,
                START),
        "ck_application_stay");
  }

  @Test
  void onlyAnApprovedApplicationCanBeAllocated() {
    HousingFixtures fixtures = new HousingFixtures(jdbc);
    UUID application = application(intake(actor(fixtures)), fixtures.student(), "SUBMITTED");
    refused(
        () ->
            jdbc.update(
                "UPDATE accommodation_application SET allocated_at = now() WHERE id = ?",
                application),
        "ck_application_allocated");
  }

  @Test
  @Tag("AC-S2-F13-008-01")
  void aRejectionTakesOneAppeal() {
    HousingFixtures fixtures = new HousingFixtures(jdbc);
    UUID by = actor(fixtures);
    UUID application = application(intake(by), fixtures.student(), "REJECTED");
    UUID review = rejection(application, by);
    appeal(review, application);

    refused(() -> appeal(review, application), "uq_application_appeal_rejection");
  }

  @Test
  @Tag("AC-S2-F13-008-01")
  void aRejectionCarriesItsReasonAndAppealDeadline() {
    HousingFixtures fixtures = new HousingFixtures(jdbc);
    UUID by = actor(fixtures);
    UUID application = application(intake(by), fixtures.student(), "REJECTED");
    refused(
        () ->
            jdbc.update(
                "INSERT INTO application_review (id, application_id, application_revision,"
                    + " decision, disability_point, hardship_point, decided_by, decided_at)"
                    + " VALUES (?, ?, 1, 'REJECTED', 0, 0, ?, now())",
                UUID.randomUUID(),
                application,
                by),
        "ck_application_review_rejection");
  }

  @Test
  void onlyTheAutomaticRejectionHasNoReviewer() {
    HousingFixtures fixtures = new HousingFixtures(jdbc);
    UUID by = actor(fixtures);
    UUID application = application(intake(by), fixtures.student(), "REJECTED");
    String review =
        "INSERT INTO application_review (id, application_id, application_revision, decision,"
            + " reason, disability_point, hardship_point, decided_by, decided_at,"
            + " appeal_open_until) VALUES (?, ?, 1, ?, ?, 0, 0, NULL, now(), ?)";
    refused(
        () -> jdbc.update(review, UUID.randomUUID(), application, "APPROVED", null, null),
        "ck_application_review_decided_by");
    jdbc.update(
        review,
        UUID.randomUUID(),
        application,
        "REJECTED",
        "Quá hạn xét duyệt",
        Timestamp.from(AT.plusSeconds(8 * 86_400)));
  }

  @Test
  void priorityPointsAreZeroOrOneEach() {
    HousingFixtures fixtures = new HousingFixtures(jdbc);
    UUID by = actor(fixtures);
    UUID application = application(intake(by), fixtures.student(), "SUBMITTED");
    refused(
        () ->
            jdbc.update(
                "INSERT INTO application_review (id, application_id, application_revision,"
                    + " decision, disability_point, hardship_point, decided_by, decided_at)"
                    + " VALUES (?, ?, 1, 'APPROVED', 2, 0, ?, now())",
                UUID.randomUUID(),
                application,
                by),
        "ck_application_review_points");
  }

  @Test
  @Tag("AC-S2-F13-006-05")
  void aCalculationKeepsItsEntriesInOrder() {
    UUID id = UUID.randomUUID();
    String entries =
        "[{\"reference\": \"APP-2026-000002\", \"score\": 2},"
            + " {\"reference\": \"APP-2026-000001\", \"score\": 1}]";
    jdbc.update(
        "INSERT INTO queue_calculation (id, calculated_at, trigger, policy, entries)"
            + " VALUES (?, now(), 'INITIAL_RANKING', 'S2-APP-V1', ?::jsonb)",
        id,
        entries);

    assertThat(
            jdbc.queryForList(
                "SELECT e->>'reference' FROM queue_calculation,"
                    + " jsonb_array_elements(entries) WITH ORDINALITY AS t(e, n)"
                    + " WHERE id = ? ORDER BY n",
                String.class,
                id))
        .containsExactly("APP-2026-000002", "APP-2026-000001");
    refused(
        () ->
            jdbc.update(
                "INSERT INTO queue_calculation (id, calculated_at, trigger, policy, entries)"
                    + " VALUES (?, now(), 'MANUAL', 'S2-APP-V1', '[]'::jsonb)",
                UUID.randomUUID()),
        "ck_queue_calculation_trigger");
  }

  @Test
  @Tag("AC-S2-F13-006-02")
  void anIntakeHasOneFirstRankingAndAnyNumberOfRecalculations() {
    UUID intake = intake(actor(new HousingFixtures(jdbc)));
    calculation(intake, "INITIAL_RANKING");
    refused(() -> calculation(intake, "INITIAL_RANKING"), "uq_queue_calculation_initial_ranking");
    calculation(intake, "REVIEW_DECISION");
    calculation(intake, "REVIEW_DECISION");
    refused(() -> calculation(UUID.randomUUID(), "APPEAL_UPHELD"), "fk_queue_calculation_intake");
  }

  private void calculation(UUID intake, String trigger) {
    jdbc.update(
        "INSERT INTO queue_calculation (id, calculated_at, trigger, intake_id, policy, entries)"
            + " VALUES (?, now(), ?, ?, 'S2-APP-V1', '[]'::jsonb)",
        UUID.randomUUID(),
        trigger,
        intake);
  }

  @Test
  void theReviewDeadlineLiesBetweenClosingAndAllocationClosing() {
    UUID intake = intake(actor(new HousingFixtures(jdbc)));
    String set = "UPDATE intake SET review_deadline = ? WHERE id = ?";
    refused(
        () -> jdbc.update(set, Timestamp.from(AT.plusSeconds(14 * 86_400)), intake),
        "ck_intake_review_deadline");
    refused(
        () -> jdbc.update(set, Timestamp.from(AT.plusSeconds(45 * 86_400)), intake),
        "ck_intake_review_deadline");
    jdbc.update(set, Timestamp.from(AT.plusSeconds(22 * 86_400)), intake);
  }

  @Test
  void onlyAPublishedIntakeIsCancelled_andOnlyBeforeItOpens() {
    UUID by = actor(new HousingFixtures(jdbc));
    UUID intake = intake(by);
    String cancel = "UPDATE intake SET cancelled_at = ?, cancelled_by = ? WHERE id = ?";
    Timestamp before = Timestamp.from(AT.minusSeconds(86_400));
    refused(() -> jdbc.update(cancel, before, by, intake), "ck_intake_cancellation");

    jdbc.update(
        "UPDATE intake SET published_at = ?, published_by = ? WHERE id = ?",
        Timestamp.from(AT.minusSeconds(10 * 86_400)),
        by,
        intake);
    refused(() -> jdbc.update(cancel, Timestamp.from(AT), by, intake), "ck_intake_cancellation");
    refused(
        () -> jdbc.update("UPDATE intake SET cancelled_at = ? WHERE id = ?", before, intake),
        "ck_intake_cancellation");
    jdbc.update(cancel, before, by, intake);
  }
}
