package vn.edu.hust.dmhust.modules.student.application.home;

import java.time.Instant;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.edu.hust.dmhust.modules.identity.contract.CurrentAccount;
import vn.edu.hust.dmhust.modules.identity.contract.IdentityQueries;
import vn.edu.hust.dmhust.modules.student.application.ProfileAudit;
import vn.edu.hust.dmhust.modules.student.application.error.ProfileErrors;
import vn.edu.hust.dmhust.modules.student.application.port.read.HomeProfileRow;
import vn.edu.hust.dmhust.modules.student.application.port.read.StudentProfileReadRepository;
import vn.edu.hust.dmhust.modules.student.contract.CurrentRoomProvider;
import vn.edu.hust.dmhust.platform.audit.AuditQuery;
import vn.edu.hust.dmhust.platform.time.BusinessCalendar;

/**
 * The student's own home (US-S1-F03-006, 010): the own profile summary, the room state, and the
 * notice of administrator changes. Everything is read for the signed-in account only; no parameter
 * can name another student (BR-AUTH-04).
 */
// TRACE: US-S1-F03-006 AC-S1-F03-006-01 AC-S1-F03-006-02 BR-AUTH-04
// TRACE: US-S1-F03-010 AC-S1-F03-010-01 AC-S1-F03-010-03
@Service
public class ReadHomeHandler {

  static final Set<String> ADMINISTRATOR_CHANGES =
      Set.of(ProfileAudit.CORRECTED, ProfileAudit.CORRECTION_REQUEST_APPROVED);

  private final IdentityQueries identity;
  private final StudentProfileReadRepository profiles;
  private final ObjectProvider<CurrentRoomProvider> rooms;
  private final BusinessCalendar calendar;
  private final AuditQuery auditQuery;

  public ReadHomeHandler(
      IdentityQueries identity,
      StudentProfileReadRepository profiles,
      ObjectProvider<CurrentRoomProvider> rooms,
      BusinessCalendar calendar,
      AuditQuery auditQuery) {
    this.identity = identity;
    this.profiles = profiles;
    this.rooms = rooms;
    this.calendar = calendar;
    this.auditQuery = auditQuery;
  }

  // TRACE: US-S1-F03-006 AC-S1-F03-006-01 AC-S1-F03-006-02 BR-AUTH-04
  @Transactional(readOnly = true)
  public HomeResult home() {
    CurrentAccount account = identity.current().orElseThrow(ProfileErrors::notSignedIn);
    if (!account.isStudent()) {
      throw ProfileErrors.forbidden("Only a Student account has a home");
    }
    UUID id = account.accountId();
    Optional<HomeProfileRow> profile = profiles.findHomeProfile(id);
    HomeProfileSummaryResult summary =
        profile
            .map(p ->
                new HomeProfileSummaryResult(p.studentId(), p.fullName(), p.profileStatus().name()))
            .orElse(new HomeProfileSummaryResult(null, null, "NOT_SUBMITTED"));
    CurrentRoomProvider provider = rooms.getIfAvailable();
    boolean assigned = provider != null && provider.forAccount(id, calendar.today()).isPresent();
    return new HomeResult(
        summary,
        new HomeRoomResult(assigned ? "ASSIGNED" : "UNASSIGNED"),
        notice(id, profile.map(HomeProfileRow::historyLastViewedAt)));
  }

  // TRACE: US-S1-F03-010 AC-S1-F03-010-01 AC-S1-F03-010-03
  private HomeNoticeResult notice(UUID id, Optional<Instant> viewed) {
    Optional<Instant> latest =
        auditQuery.latest(ProfileAudit.TARGET, id.toString(), ADMINISTRATOR_CHANGES);
    return latest
        .filter(changed -> viewed.isEmpty() || changed.isAfter(viewed.get()))
        .map(HomeNoticeResult::new)
        .orElse(null);
  }
}
