package vn.edu.hust.dmhust.modules.application.application.application;

import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.edu.hust.dmhust.modules.application.application.ApplicationActor;
import vn.edu.hust.dmhust.modules.application.application.port.read.ApplicationReadRepository;
import vn.edu.hust.dmhust.modules.application.application.port.read.OwnApplicationRow;
import vn.edu.hust.dmhust.modules.application.domain.ApplicationError;

/** A student's reads of their own applications (US-S2-F13-003). */
@Service
@Transactional(readOnly = true)
public class ReadApplicationHandler {

  private final ApplicationReadRepository repository;
  private final ApplicationActor actor;

  public ReadApplicationHandler(ApplicationReadRepository repository, ApplicationActor actor) {
    this.repository = repository;
    this.actor = actor;
  }

  // TRACE: US-S2-F13-003 AC-S2-F13-003-01
  // TRACE: US-S2-F13-009 AC-S2-F13-009-02 BR-AUTH-04
  public Page<OwnApplicationRow> ownApplications(Pageable page) {
    UUID student = actor.requireStudent();
    var slice = repository.ownApplications(student, page.getOffset(), page.getPageSize());
    return new PageImpl<>(slice.items(), page, slice.total());
  }

  /** The same 404 for a foreign id as for a missing one (003-02). */
  // TRACE: US-S2-F13-003 AC-S2-F13-003-01 AC-S2-F13-003-02
  // TRACE: US-S2-F13-009 AC-S2-F13-009-02 BR-AUTH-04
  public OwnApplicationRow ownApplication(UUID id) {
    UUID student = actor.requireStudent();
    return repository.ownApplication(student, id).orElseThrow(ApplicationError::notFound);
  }
}
