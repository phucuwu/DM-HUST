package vn.edu.hust.dmhust.modules.accommodation.infrastructure.persistence.adapter;

import java.time.LocalDate;
import java.util.UUID;
import org.springframework.stereotype.Repository;
import vn.edu.hust.dmhust.modules.accommodation.domain.repository.read.RoomAssignmentReadRepository;
import vn.edu.hust.dmhust.modules.accommodation.infrastructure.persistence.read.RoomAssignmentJpaReadRepository;

@Repository
public class RoomAssignmentReadRepositoryAdapter implements RoomAssignmentReadRepository {

  private final RoomAssignmentJpaReadRepository jpa;

  public RoomAssignmentReadRepositoryAdapter(RoomAssignmentJpaReadRepository jpa) {
    this.jpa = jpa;
  }

  @Override
  public boolean blocksInactive(UUID roomId, LocalDate today) {
    return jpa.blocksInactive(roomId, today);
  }
}
