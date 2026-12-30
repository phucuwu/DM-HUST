package vn.edu.hust.dmhust.modules.accommodation.application.clearance;

import java.util.List;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;
import vn.edu.hust.dmhust.modules.accommodation.application.authorization.AccommodationActor;
import vn.edu.hust.dmhust.modules.accommodation.application.authorization.StaffScope;
import vn.edu.hust.dmhust.modules.accommodation.application.port.read.ClearanceReadRepository;
import vn.edu.hust.dmhust.modules.accommodation.application.port.read.ClearanceReviewItemRow;
import vn.edu.hust.dmhust.modules.accommodation.application.port.read.ClearanceRow;
import vn.edu.hust.dmhust.modules.accommodation.domain.Clearance;
import vn.edu.hust.dmhust.modules.identity.contract.Operation;
import vn.edu.hust.dmhust.platform.error.DomainException;

/**
 * T-17 and T-18 of http-api.md: the clearances and open review items of the stays that ended in the
 * caller's buildings. Reading never evaluates a clearance.
 */
@Service
@Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
public class ReadClearanceHandler {

  private final AccommodationActor actor;
  private final StaffScope scope;
  private final ClearanceReadRepository clearances;
  private final ClearanceViews views;

  public ReadClearanceHandler(
      AccommodationActor actor,
      StaffScope scope,
      ClearanceReadRepository clearances,
      ClearanceViews views) {
    this.actor = actor;
    this.scope = scope;
    this.clearances = clearances;
    this.views = views;
  }

  /** One page, the oldest departure first unless sorted otherwise. */
  // TRACE: US-S2-F14-006 AC-S2-F14-006-05 BR-AUTH-04
  // TRACE: US-S2-F14-009 AC-S2-F14-009-01 AC-S2-F14-009-02 BR-AUTH-04
  public Page<ClearanceResult> list(Clearance.Status status, Pageable page) {
    UUID staff = actor.require(Operation.CLEARANCE_READ);
    Page<ClearanceRow> rows = clearances.page(scope.rooms(staff, null), status, page);
    return new PageImpl<>(views.ofClearances(rows.getContent()), page, rows.getTotalElements());
  }

  /** The clearance, or NOT_FOUND when it is missing or outside the caller's buildings. */
  // TRACE: US-S2-F14-006 AC-S2-F14-006-05 BR-AUTH-04
  public ClearanceResult read(UUID clearanceId) {
    UUID staff = actor.require(Operation.CLEARANCE_READ);
    ClearanceRow row = clearances.find(clearanceId).orElseThrow(DomainException::notFound);
    scope.room(staff, row.roomId());
    return views.ofClearances(List.of(row)).getFirst();
  }

  /** One page of the open items, the oldest first unless sorted otherwise. */
  // TRACE: US-S2-F14-006 AC-S2-F14-006-07 AC-S2-F14-006-08
  // TRACE: US-S2-F14-009 AC-S2-F14-009-01 AC-S2-F14-009-02 BR-AUTH-04
  public Page<ClearanceReviewItemResult> openItems(Pageable page) {
    UUID staff = actor.require(Operation.CLEARANCE_READ);
    Page<ClearanceReviewItemRow> rows = clearances.openItems(scope.rooms(staff, null), page);
    return new PageImpl<>(views.ofItems(rows.getContent()), page, rows.getTotalElements());
  }
}
