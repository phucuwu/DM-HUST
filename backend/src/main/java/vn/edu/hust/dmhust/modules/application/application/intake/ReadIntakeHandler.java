package vn.edu.hust.dmhust.modules.application.application.intake;

import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.edu.hust.dmhust.modules.application.application.ApplicationActor;
import vn.edu.hust.dmhust.modules.application.application.port.read.IntakeReadRepository;
import vn.edu.hust.dmhust.modules.application.application.port.read.IntakeRow;
import vn.edu.hust.dmhust.modules.application.application.port.read.ReadSlice;
import vn.edu.hust.dmhust.modules.application.domain.ApplicationError;
import vn.edu.hust.dmhust.modules.identity.contract.Operation;

/** Intake reads: the staff list and detail, and the students' published list (001-04). */
@Service
@Transactional(readOnly = true)
public class ReadIntakeHandler {

  private final IntakeReadRepository repository;
  private final ApplicationActor actor;

  public ReadIntakeHandler(IntakeReadRepository repository, ApplicationActor actor) {
    this.repository = repository;
    this.actor = actor;
  }

  // TRACE: US-S2-F13-001 AC-S2-F13-001-01
  public Page<IntakeResult> intakes(Boolean published, Pageable page) {
    actor.require(Operation.ACCOMMODATION_INTAKE_MANAGE);
    return page(repository.intakes(published, page.getOffset(), page.getPageSize()), page);
  }

  public IntakeResult intake(UUID id) {
    actor.require(Operation.ACCOMMODATION_INTAKE_MANAGE);
    return repository.intake(id).map(IntakeResult::from).orElseThrow(ApplicationError::notFound);
  }

  /** Published, not cancelled intakes; drafts and cancelled intakes never reach students. */
  // TRACE: US-S2-F13-001 AC-S2-F13-001-04 AC-S2-F13-001-07
  // TRACE: US-S2-F13-009 AC-S2-F13-009-02 BR-AUTH-04
  public Page<IntakeResult> publishedIntakes(Pageable page) {
    actor.requireStudent();
    return page(repository.publishedIntakes(page.getOffset(), page.getPageSize()), page);
  }

  private static Page<IntakeResult> page(ReadSlice<IntakeRow> slice, Pageable page) {
    return new PageImpl<>(
        slice.items().stream().map(IntakeResult::from).toList(), page, slice.total());
  }
}
