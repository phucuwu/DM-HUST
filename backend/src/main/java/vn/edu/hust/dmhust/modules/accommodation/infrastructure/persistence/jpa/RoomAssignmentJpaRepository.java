package vn.edu.hust.dmhust.modules.accommodation.infrastructure.persistence.jpa;

import java.time.LocalDate;
import java.util.UUID;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;
import org.springframework.data.repository.query.Param;
import vn.edu.hust.dmhust.modules.accommodation.infrastructure.persistence.entity.RoomAssignmentEntity;

/** Reads of {@code room_assignment}. It has no save or delete method: Sprint 1 never writes. */
public interface RoomAssignmentJpaRepository extends Repository<RoomAssignmentEntity, UUID> {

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
   * reservation days, from {@code start_date} through {@code expected_end_date}, share a day with
   * {@code [start, end]}. An unknown expected end overlaps every later day.
   */
  @Query(
      "select count(a) > 0 from RoomAssignmentEntity a where a.studentAccountId = :student"
          + " and a.status in (vn.edu.hust.dmhust.modules.accommodation.domain.AssignmentStatus"
          + ".ALLOCATED, vn.edu.hust.dmhust.modules.accommodation.domain.AssignmentStatus"
          + ".CHECKED_IN) and a.startDate <= :end"
          + " and (a.expectedEndDate is null or a.expectedEndDate >= :start)")
  boolean overlapsStay(
      @Param("student") UUID studentAccountId,
      @Param("start") LocalDate start,
      @Param("end") LocalDate endInclusive);
}
