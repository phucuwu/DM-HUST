package vn.edu.hust.dmhust.modules.accommodation.infrastructure.persistence.adapter;

import java.util.Objects;
import org.springframework.jdbc.core.JdbcOperations;
import org.springframework.stereotype.Repository;
import vn.edu.hust.dmhust.modules.accommodation.domain.ResidencyEvent;
import vn.edu.hust.dmhust.modules.accommodation.domain.RoomAssignment;
import vn.edu.hust.dmhust.modules.accommodation.domain.repository.write.AssignmentOutcomeWriteRepository;
import vn.edu.hust.dmhust.modules.accommodation.infrastructure.persistence.entity.AssignmentOutcomeEntity;
import vn.edu.hust.dmhust.modules.accommodation.infrastructure.persistence.jpa.AssignmentOutcomeJpaRepository;

@Repository
public class AssignmentOutcomeWriteRepositoryAdapter implements AssignmentOutcomeWriteRepository {

  /**
   * Creates, locks and increments the single counter row in one statement (DM-16): no migration
   * seeds it, and the row stays locked until commit.
   */
  private static final String NEXT =
      "INSERT INTO assignment_outcome_sequence (id, last_sequence) VALUES (1, 1)"
          + " ON CONFLICT (id) DO UPDATE"
          + " SET last_sequence = assignment_outcome_sequence.last_sequence + 1"
          + " RETURNING last_sequence";

  private final JdbcOperations jdbc;
  private final AssignmentOutcomeJpaRepository jpa;

  public AssignmentOutcomeWriteRepositoryAdapter(
      JdbcOperations jdbc, AssignmentOutcomeJpaRepository jpa) {
    this.jdbc = jdbc;
    this.jpa = jpa;
  }

  // TRACE: US-S2-F14-001 AC-S2-F14-001-01
  @Override
  public void create(ResidencyEvent event, RoomAssignment assignment) {
    long sequence = Objects.requireNonNull(jdbc.queryForObject(NEXT, Long.class), "sequence");
    jpa.saveAndFlush(new AssignmentOutcomeEntity(sequence, event, assignment));
  }
}
