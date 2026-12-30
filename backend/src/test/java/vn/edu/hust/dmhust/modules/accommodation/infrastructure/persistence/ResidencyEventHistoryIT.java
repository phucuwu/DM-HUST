package vn.edu.hust.dmhust.modules.accommodation.infrastructure.persistence;

import static org.assertj.core.api.Assertions.assertThat;

import jakarta.persistence.EntityManager;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.transaction.annotation.Transactional;
import vn.edu.hust.dmhust.modules.accommodation.application.port.read.ResidencyEventReadRepository;
import vn.edu.hust.dmhust.modules.accommodation.domain.ResidencyEvent;
import vn.edu.hust.dmhust.modules.accommodation.infrastructure.persistence.entity.ResidencyEventEntity;
import vn.edu.hust.dmhust.modules.accommodation.infrastructure.persistence.jpa.ResidencyEventJpaRepository;
import vn.edu.hust.dmhust.modules.accommodation.support.AccommodationIT;

/**
 * Regression test for {@link ResidencyEventJpaRepository#historyOf(UUID)} after rewriting the OR
 * subqueries to UNION (with {@code ix_residency_event_target}).
 */
class ResidencyEventHistoryIT extends AccommodationIT {

  private static final String LEGACY_JPQL =
      "select e from ResidencyEventEntity e where e.assignmentId = :assignment"
          + " or e.targetEventId in (select m.id from ResidencyEventEntity m"
          + " where m.assignmentId = :assignment)"
          + " or e.targetEventId in (select m.linkedEventId from ResidencyEventEntity m"
          + " where m.assignmentId = :assignment)"
          + " order by e.recordedAt, e.stayRevision nulls first, e.id";

  @Autowired ResidencyEventJpaRepository jpa;
  @Autowired ResidencyEventReadRepository readRepository;
  @Autowired EntityManager entityManager;

  @Test
  @Tag("AC-S2-F14-007-01")
  @Transactional
  void unionMatchesLegacyOrQueryAcrossLinkedMovesCorrectionsReversalsAndTies() {
    UUID student = fixtures.student();
    UUID otherStudent = fixtures.student();
    UUID actor = fixtures.student();
    UUID source = fixtures.allocated(student);
    UUID target =
        fixtures.assignment(
            fixtures.room(),
            student,
            "ALLOCATED",
            java.time.LocalDate.of(2027, 7, 1),
            java.time.LocalDate.of(2027, 12, 31));
    UUID unrelated = fixtures.allocated(otherStudent);
    UUID stay = UUID.randomUUID();
    Instant t0 = Instant.parse("2027-02-01T00:00:00Z");
    Instant t1 = Instant.parse("2027-03-01T10:00:00Z");
    Instant t2 = Instant.parse("2027-03-01T11:00:00Z");
    Instant t3 = Instant.parse("2027-03-01T12:00:00Z");

    jdbc.update(
        "INSERT INTO residency_stay (id, student_account_id, status, opened_at, created_at,"
            + " updated_at) VALUES (?, ?, 'OPEN', ?, now(), now())",
        stay,
        student,
        java.sql.Timestamp.from(t0));

    UUID allocated = UUID.fromString("00000000-0000-0000-0000-000000000001");
    UUID checkedIn = UUID.fromString("00000000-0000-0000-0000-000000000002");
    UUID out = UUID.fromString("00000000-0000-0000-0000-000000000003");
    UUID in = UUID.fromString("00000000-0000-0000-0000-000000000004");
    UUID fixOwnTieNullRev = UUID.fromString("00000000-0000-0000-0000-000000000010");
    UUID fixOwnTieRev3 = UUID.fromString("00000000-0000-0000-0000-000000000011");
    UUID fixLinkedTieNullRev = UUID.fromString("00000000-0000-0000-0000-000000000012");
    UUID fixLinkedTieRev4 = UUID.fromString("00000000-0000-0000-0000-000000000013");
    UUID fixOwnTieRev4Second = UUID.fromString("00000000-0000-0000-0000-000000000014");
    UUID revOut = UUID.fromString("00000000-0000-0000-0000-000000000020");
    UUID revIn = UUID.fromString("00000000-0000-0000-0000-000000000021");
    UUID crossTargetOwn = UUID.fromString("00000000-0000-0000-0000-000000000030");
    UUID crossTargetLinked = UUID.fromString("00000000-0000-0000-0000-000000000031");
    UUID noiseEvent = UUID.fromString("00000000-0000-0000-0000-000000000099");

    // Base events and linked transfer pair (inserted together before commit checks deferrable FK).
    jpa.saveAndFlush(
        new ResidencyEventEntity(
            new ResidencyEvent(
                allocated,
                source,
                null,
                null,
                ResidencyEvent.Type.ALLOCATED,
                t0,
                t0,
                actor,
                null,
                null,
                null,
                null,
                null)));
    jpa.saveAndFlush(
        new ResidencyEventEntity(
            new ResidencyEvent(
                checkedIn,
                source,
                stay,
                1L,
                ResidencyEvent.Type.CHECKED_IN,
                t0.plusSeconds(60),
                t0.plusSeconds(60),
                actor,
                null,
                null,
                null,
                null,
                null)));
    jpa.saveAndFlush(
        new ResidencyEventEntity(
            new ResidencyEvent(
                out,
                source,
                stay,
                2L,
                ResidencyEvent.Type.TRANSFERRED_OUT,
                t1,
                t1,
                actor,
                null,
                null,
                in,
                null,
                null)));
    jpa.saveAndFlush(
        new ResidencyEventEntity(
            new ResidencyEvent(
                in,
                target,
                stay,
                2L,
                ResidencyEvent.Type.TRANSFERRED_IN,
                t1,
                t1,
                actor,
                null,
                null,
                out,
                null,
                null)));

    // Multiple CORRECTED events with identical recorded_at, NULL and non-NULL stay_revision,
    // targeting both m.id and m.linked_event_id.
    Map<String, String> oldVal = Map.of("effectiveAt", t1.toString());
    Map<String, String> newVal = Map.of("effectiveAt", t1.minusSeconds(300).toString());
    saveAmended(
        fixOwnTieNullRev,
        source,
        null,
        null,
        ResidencyEvent.Type.CORRECTED,
        t1,
        t2,
        actor,
        "Fix own null rev",
        checkedIn,
        oldVal,
        newVal);
    saveAmended(
        fixOwnTieRev3,
        source,
        stay,
        3L,
        ResidencyEvent.Type.CORRECTED,
        t1,
        t2,
        actor,
        "Fix own rev 3",
        checkedIn,
        oldVal,
        newVal);
    saveAmended(
        fixLinkedTieNullRev,
        target,
        null,
        null,
        ResidencyEvent.Type.CORRECTED,
        t1,
        t2,
        actor,
        "Fix linked null rev",
        in,
        oldVal,
        newVal);
    saveAmended(
        fixLinkedTieRev4,
        target,
        stay,
        4L,
        ResidencyEvent.Type.CORRECTED,
        t1,
        t2,
        actor,
        "Fix linked rev 4",
        in,
        oldVal,
        newVal);
    saveAmended(
        fixOwnTieRev4Second,
        source,
        stay,
        4L,
        ResidencyEvent.Type.CORRECTED,
        t1,
        t2,
        actor,
        "Fix own rev 4 tie",
        out,
        oldVal,
        newVal);

    // Reversals targeting both sides of the move.
    saveAmended(
        revOut,
        source,
        stay,
        5L,
        ResidencyEvent.Type.REVERSED,
        t1,
        t3,
        actor,
        "Undo out",
        out,
        Map.of("status", "CHECKED_IN"),
        Map.of("status", "REVERSED"));
    saveAmended(
        revIn,
        target,
        stay,
        5L,
        ResidencyEvent.Type.REVERSED,
        t1,
        t3,
        actor,
        "Undo in",
        in,
        Map.of("status", "CHECKED_IN"),
        Map.of("status", "REVERSED"));

    // Cross-assignment amendments targeting source's own event and linked event.
    saveAmended(
        crossTargetOwn,
        unrelated,
        null,
        null,
        ResidencyEvent.Type.CORRECTED,
        t1,
        t3.plusSeconds(10),
        actor,
        "Cross own",
        checkedIn,
        oldVal,
        newVal);
    saveAmended(
        crossTargetLinked,
        unrelated,
        null,
        null,
        ResidencyEvent.Type.CORRECTED,
        t1,
        t3.plusSeconds(20),
        actor,
        "Cross linked",
        in,
        oldVal,
        newVal);

    // Unrelated event that must never appear in source or target history.
    jpa.saveAndFlush(
        new ResidencyEventEntity(
            new ResidencyEvent(
                noiseEvent,
                unrelated,
                null,
                null,
                ResidencyEvent.Type.ALLOCATED,
                t0,
                t0,
                actor,
                null,
                null,
                null,
                null,
                null)));

    entityManager.clear();

    for (UUID assignment : List.of(source, target, UUID.randomUUID())) {
      List<ResidencyEvent> legacy =
          entityManager
              .createQuery(LEGACY_JPQL, ResidencyEventEntity.class)
              .setParameter("assignment", assignment)
              .getResultList()
              .stream()
              .map(ResidencyEventEntity::toDomain)
              .toList();
      List<ResidencyEvent> actual = readRepository.historyOf(assignment);

      assertThat(actual).as("parity for assignment %s", assignment).isEqualTo(legacy);
      assertThat(actual.stream().map(ResidencyEvent::id).toList()).doesNotHaveDuplicates();
    }

    List<UUID> sourceIds =
        readRepository.historyOf(source).stream().map(ResidencyEvent::id).toList();
    assertThat(sourceIds)
        .containsExactly(
            allocated,
            checkedIn,
            out,
            fixOwnTieNullRev,
            fixLinkedTieNullRev,
            fixOwnTieRev3,
            fixLinkedTieRev4,
            fixOwnTieRev4Second,
            revOut,
            revIn,
            crossTargetOwn,
            crossTargetLinked);
    assertThat(sourceIds).doesNotContain(in, noiseEvent);
    assertThat(readRepository.historyOf(UUID.randomUUID())).isEmpty();

    // Verify jsonb mapping round-tripped cleanly via native query.
    ResidencyEvent firstCorrection =
        readRepository.historyOf(source).stream()
            .filter(e -> e.id().equals(fixOwnTieNullRev))
            .findFirst()
            .orElseThrow();
    assertThat(firstCorrection.oldValues()).isEqualTo(oldVal);
    assertThat(firstCorrection.newValues()).isEqualTo(newVal);
  }

  private void saveAmended(
      UUID id,
      UUID assignmentId,
      UUID stayId,
      Long stayRevision,
      ResidencyEvent.Type type,
      Instant effectiveAt,
      Instant recordedAt,
      UUID actor,
      String reason,
      UUID targetEventId,
      Map<String, String> oldValues,
      Map<String, String> newValues) {
    jpa.saveAndFlush(
        new ResidencyEventEntity(
            new ResidencyEvent(
                id,
                assignmentId,
                stayId,
                stayRevision,
                type,
                effectiveAt,
                recordedAt,
                actor,
                reason,
                targetEventId,
                null,
                oldValues,
                newValues)));
  }
}
