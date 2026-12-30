package vn.edu.hust.dmhust.modules.accommodation.application.clearance;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Service;
import vn.edu.hust.dmhust.modules.accommodation.application.AccommodationAudit;
import vn.edu.hust.dmhust.modules.accommodation.application.authorization.AccommodationActor;
import vn.edu.hust.dmhust.modules.accommodation.application.authorization.StaffScope;
import vn.edu.hust.dmhust.modules.accommodation.application.port.read.ClearanceReadRepository;
import vn.edu.hust.dmhust.modules.accommodation.application.port.read.ClearanceReviewItemRow;
import vn.edu.hust.dmhust.modules.accommodation.application.residency.ResidencyLocks;
import vn.edu.hust.dmhust.modules.accommodation.domain.AccommodationError;
import vn.edu.hust.dmhust.modules.accommodation.domain.ClearanceReviewItem;
import vn.edu.hust.dmhust.modules.accommodation.domain.repository.write.ClearanceReviewItemWriteRepository;
import vn.edu.hust.dmhust.modules.housing.contract.RoomDirectoryQuery.RoomLabel;
import vn.edu.hust.dmhust.modules.identity.contract.Operation;
import vn.edu.hust.dmhust.platform.audit.AuditRecorder;
import vn.edu.hust.dmhust.platform.audit.AuditedOperations;
import vn.edu.hust.dmhust.platform.error.DomainException;

/**
 * T-19 of http-api.md: staff mark a review item as reviewed. The clearance keeps its state and
 * nothing in Finance changes.
 */
@Service
public class ManageClearanceReviewItemHandler {

  private final AccommodationActor actor;
  private final StaffScope scope;
  private final ClearanceReadRepository reads;
  private final ClearanceReviewItemWriteRepository items;
  private final ResidencyLocks locks;
  private final ClearanceViews views;
  private final AuditRecorder audit;
  private final AuditedOperations audited;

  public ManageClearanceReviewItemHandler(
      AccommodationActor actor,
      StaffScope scope,
      ClearanceReadRepository reads,
      ClearanceReviewItemWriteRepository items,
      ResidencyLocks locks,
      ClearanceViews views,
      AuditRecorder audit,
      AuditedOperations audited) {
    this.actor = actor;
    this.scope = scope;
    this.reads = reads;
    this.items = items;
    this.locks = locks;
    this.views = views;
    this.audit = audit;
    this.audited = audited;
  }

  // TRACE: US-S2-F14-006 AC-S2-F14-006-08
  // TRACE: US-S2-F14-009 AC-S2-F14-009-01 AC-S2-F14-009-02 AC-S2-F14-009-03 BR-AUTH-04 BR-AUTH-49
  public ClearanceReviewItemResult resolve(UUID reviewItemId, String note) {
    UUID staff = actor.require(Operation.CLEARANCE_REVIEW_RESOLVE);
    String valid = ClearanceReviewItem.validNote(note);
    ClearanceReviewItemRow seen =
        reads.findItem(reviewItemId).orElseThrow(DomainException::notFound);
    RoomLabel room = scope.room(staff, seen.roomId());
    return audited.run(
        () -> {
          ResidencyLocks.Locked locked =
              locks.acquire(staff, seen.studentAccountId(), room.buildingId());
          ClearanceReviewItem resolved =
              items
                  .lockById(reviewItemId)
                  .orElseThrow(DomainException::notFound)
                  .resolve(staff, valid, locked.now());
          items.update(resolved);
          audit.record(AccommodationAudit.reviewItemResolved(staff, resolved));
          return views.ofItems(List.of(reads.findItem(reviewItemId).orElseThrow())).getFirst();
        },
        failure ->
            AccommodationError.isAny(failure)
                ? Optional.of(
                    AccommodationAudit.refused(
                        staff,
                        AccommodationAudit.CLEARANCE_REVIEW_ITEM_RESOLVED,
                        AccommodationAudit.TARGET_CLEARANCE,
                        seen.item().clearanceId(),
                        Map.of("reviewItemId", reviewItemId.toString()),
                        ((DomainException) failure).code(),
                        locks.now()))
                : Optional.empty());
  }
}
