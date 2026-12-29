package vn.edu.hust.dmhust.modules.accommodation.infrastructure.persistence.jpa;

import jakarta.persistence.LockModeType;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;
import org.springframework.data.repository.query.Param;
import vn.edu.hust.dmhust.modules.accommodation.infrastructure.persistence.entity.RoomAssignmentEntity;

/** {@code room_assignment}. It has no delete method: rows are never deleted. */
public interface RoomAssignmentJpaRepository extends Repository<RoomAssignmentEntity, UUID> {

  RoomAssignmentEntity saveAndFlush(RoomAssignmentEntity entity);

  Optional<RoomAssignmentEntity> findById(UUID id);

  @Lock(LockModeType.PESSIMISTIC_WRITE)
  @Query("select a from RoomAssignmentEntity a where a.id = :id")
  Optional<RoomAssignmentEntity> findForUpdate(@Param("id") UUID id);

  /**
   * The Inactive guard (research R5; ERD v1 §8 revision 3.1): a CHECKED_IN row, whatever its dates,
   * or an ALLOCATED row whose expected end is unknown or not before {@code today}.
   */
  @Query(
      "select count(a) > 0 from RoomAssignmentEntity a where a.roomId = :room and ("
          + " a.status = vn.edu.hust.dmhust.modules.accommodation.domain.AssignmentStatus.CHECKED_IN"
          + " or (a.status = vn.edu.hust.dmhust.modules.accommodation.domain.AssignmentStatus"
          + ".ALLOCATED and (a.expectedEndDate is null or a.expectedEndDate >= :today)))")
  boolean blocksInactive(@Param("room") UUID roomId, @Param("today") LocalDate today);

  /**
   * B's overlap question (contract r2 §6): an ALLOCATED or CHECKED_IN row of the student whose
   * reservation interval shares an instant with {@code [from, until)}.
   */
  @Query(
      "select count(a) > 0 from RoomAssignmentEntity a where a.studentAccountId = :student"
          + " and a.status in (vn.edu.hust.dmhust.modules.accommodation.domain.AssignmentStatus"
          + ".ALLOCATED, vn.edu.hust.dmhust.modules.accommodation.domain.AssignmentStatus"
          + ".CHECKED_IN) and a.effectiveStartAt < :until"
          + " and (a.reservedUntil is null or a.reservedUntil > :from)")
  boolean overlapsStay(
      @Param("student") UUID studentAccountId,
      @Param("from") Instant from,
      @Param("until") Instant until);
}
