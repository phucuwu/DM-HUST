package vn.edu.hust.dmhust.modules.application.application.review;

import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.edu.hust.dmhust.modules.application.application.ApplicationActor;
import vn.edu.hust.dmhust.modules.application.application.port.read.StaffApplicationReadRepository;
import vn.edu.hust.dmhust.modules.application.application.port.read.StaffApplicationRows.Appeal;
import vn.edu.hust.dmhust.modules.application.application.port.read.StaffApplicationRows.Detail;
import vn.edu.hust.dmhust.modules.application.application.port.read.StaffApplicationRows.Summary;
import vn.edu.hust.dmhust.modules.application.domain.ApplicationError;
import vn.edu.hust.dmhust.modules.identity.contract.Operation;

/** Staff reads of applications and appeals (US-S2-F13-005, 008). */
@Service
@Transactional(readOnly = true)
public class ReadStaffApplicationHandler {

  private final StaffApplicationReadRepository repository;
  private final ApplicationActor actor;

  public ReadStaffApplicationHandler(
      StaffApplicationReadRepository repository, ApplicationActor actor) {
    this.repository = repository;
    this.actor = actor;
  }

  // TRACE: US-S2-F13-009 AC-S2-F13-009-02
  public Page<Summary> applications(UUID intakeId, String status, Pageable page) {
    actor.require(Operation.ACCOMMODATION_APPLICATION_REVIEW);
    var slice = repository.applications(intakeId, status, page.getOffset(), page.getPageSize());
    return new PageImpl<>(slice.items(), page, slice.total());
  }

  // TRACE: US-S2-F13-009 AC-S2-F13-009-02
  public Detail application(UUID id) {
    actor.require(Operation.ACCOMMODATION_APPLICATION_REVIEW);
    return repository.application(id).orElseThrow(ApplicationError::notFound);
  }

  // TRACE: US-S2-F13-008 AC-S2-F13-008-04
  // TRACE: US-S2-F13-009 AC-S2-F13-009-02
  public Page<Appeal> appeals(String status, Pageable page) {
    actor.require(Operation.ACCOMMODATION_APPEAL_REVIEW);
    var slice = repository.appeals(status, page.getOffset(), page.getPageSize());
    return new PageImpl<>(slice.items(), page, slice.total());
  }
}
