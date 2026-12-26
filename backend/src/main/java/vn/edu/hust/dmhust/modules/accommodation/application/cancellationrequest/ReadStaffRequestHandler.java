package vn.edu.hust.dmhust.modules.accommodation.application.cancellationrequest;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;
import vn.edu.hust.dmhust.modules.accommodation.application.authorization.AccommodationActor;
import vn.edu.hust.dmhust.modules.accommodation.application.authorization.StaffScope;
import vn.edu.hust.dmhust.modules.accommodation.application.port.read.StaffRequestReadRepository;
import vn.edu.hust.dmhust.modules.accommodation.application.port.read.StaffRequestRow;
import vn.edu.hust.dmhust.modules.accommodation.domain.CancellationRequestStatus;
import vn.edu.hust.dmhust.modules.identity.contract.Operation;

/** T-9 of http-api.md: the cancellation requests in the caller's buildings. */
@Service
public class ReadStaffRequestHandler {

  private final AccommodationActor actor;
  private final StaffScope scope;
  private final StaffRequestReadRepository requests;
  private final StaffRequestViews views;

  public ReadStaffRequestHandler(
      AccommodationActor actor,
      StaffScope scope,
      StaffRequestReadRepository requests,
      StaffRequestViews views) {
    this.actor = actor;
    this.scope = scope;
    this.requests = requests;
    this.views = views;
  }

  /** One page, oldest submission first unless sorted otherwise; a null status does not filter. */
  // TRACE: US-S2-F14-004 AC-S2-F14-004-04
  // TRACE: US-S2-F14-009 AC-S2-F14-009-01 AC-S2-F14-009-02 BR-AUTH-04
  @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
  public Page<StaffRequestResult> list(CancellationRequestStatus status, Pageable page) {
    Page<StaffRequestRow> rows =
        requests.page(
            scope.rooms(actor.require(Operation.ASSIGNMENT_CANCELLATION_DECIDE), null),
            status,
            page);
    return new PageImpl<>(views.of(rows.getContent()), page, rows.getTotalElements());
  }
}
