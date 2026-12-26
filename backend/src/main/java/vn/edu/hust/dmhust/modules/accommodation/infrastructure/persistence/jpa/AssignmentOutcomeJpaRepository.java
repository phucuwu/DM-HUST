package vn.edu.hust.dmhust.modules.accommodation.infrastructure.persistence.jpa;

import org.springframework.data.repository.Repository;
import vn.edu.hust.dmhust.modules.accommodation.infrastructure.persistence.entity.AssignmentOutcomeEntity;

/** Inserts of {@code assignment_outcome}. The table is append-only. */
public interface AssignmentOutcomeJpaRepository extends Repository<AssignmentOutcomeEntity, Long> {

  AssignmentOutcomeEntity saveAndFlush(AssignmentOutcomeEntity entity);
}
