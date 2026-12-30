package vn.edu.hust.dmhust.modules.accommodation.infrastructure.student;

import java.time.LocalDate;
import java.util.Optional;
import java.util.UUID;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;
import vn.edu.hust.dmhust.modules.accommodation.application.roomassignment.ReadRoomAssignmentHandler;
import vn.edu.hust.dmhust.modules.student.contract.CurrentRoomProvider;

/**
 * Accommodation tells the student home which room the student holds (contract C-07).
 *
 * <p>{@code application.yml} turns it on with {@code dms.accommodation.current-room.enabled}
 * (S2-F14 OPEN-11): {@code GET /api/me/home} then answers {@code ASSIGNED} for these students.
 */
@Component
@ConditionalOnProperty(name = "dms.accommodation.current-room.enabled", havingValue = "true")
public class CurrentRoomProviderAdapter implements CurrentRoomProvider {

  private final ReadRoomAssignmentHandler assignments;

  public CurrentRoomProviderAdapter(ReadRoomAssignmentHandler assignments) {
    this.assignments = assignments;
  }

  // TRACE: US-S2-F14-008 AC-S2-F14-008-03 BR-RM-40
  @Override
  public Optional<CurrentRoom> forAccount(UUID accountId, LocalDate today) {
    return assignments
        .currentRoom(accountId, today)
        .map(room -> new CurrentRoom(room.buildingCode(), room.roomNumber()));
  }
}
