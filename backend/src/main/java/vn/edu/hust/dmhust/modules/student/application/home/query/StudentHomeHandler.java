package vn.edu.hust.dmhust.modules.student.application.home.query;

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
import vn.edu.hust.dmhust.modules.student.application.port.read.StudentProfileReadRepository;
import vn.edu.hust.dmhust.modules.student.contract.CurrentRoomProvider;
import vn.edu.hust.dmhust.modules.student.domain.ProfileRow;
import vn.edu.hust.dmhust.platform.audit.AuditQuery;
import vn.edu.hust.dmhust.platform.time.BusinessCalendar;

/**
 * The student's own home (US-S1-F03-006, 010): the own profile summary, the room state, and the
 * notice of administrator changes. Everything is read for the signed-in account only; no parameter
 * can name another student (BR-AUTH-04). The room state is UNASSIGNED while no {@link
 * CurrentRoomProvider} reports an assignment covering today (business calendar). The notice shows
 * the latest administrator change (a direct correction or an approved correction request) made
 * after the student last opened the history (data-model.md "Notice").
 */
// TRACE: US-S1-F03-006 AC-S1-F03-006-01 AC-S1-F03-006-02 BR-AUTH-04
// TRACE: US-S1-F03-010 AC-S1-F03-010-01 AC-S1-F03-010-03
@Service
public class StudentHomeHandler {

  static final Set<String> ADMINISTRATOR_CHANGES =
      Set.of(ProfileAudit.CORRECTED, ProfileAudit.CORRECTION_REQUEST_APPROVED);

  /** {@code StudentHomeHandler} of the contract. */
  public record Home(Summary profile, Room room, Notice adminChangeNotice) {}

  public record Summary(String studentId, String fullName, String profileStatus) {}

  public record Room(String state) {}

  public record Notice(Instant changedAt) {}

  private final IdentityQueries identity;
  private final StudentProfileReadRepository statements;
  private final ObjectProvider<CurrentRoomProvider> rooms;
  private final BusinessCalendar calendar;
  private final AuditQuery auditQuery;

  public StudentHomeHandler(
      IdentityQueries identity,
      StudentProfileReadRepository statements,
      ObjectProvider<CurrentRoomProvider> rooms,
      BusinessCalendar calendar,
      AuditQuery auditQuery) {
    this.identity = identity;
    this.statements = statements;
    this.rooms = rooms;
    this.calendar = calendar;
    this.auditQuery = auditQuery;
  }

  // TRACE: US-S1-F03-006 AC-S1-F03-006-01 AC-S1-F03-006-02 BR-AUTH-04
  @Transactional(readOnly = true)
  public Home home() {
    CurrentAccount account = identity.current().orElseThrow(ProfileErrors::notSignedIn);
    if (!account.isStudent()) {
      throw ProfileErrors.forbidden("Only a Student account has a home");
    }
    UUID id = account.accountId();
    Optional<ProfileRow> profile = statements.find(id);
    Summary summary =
        profile
            .map(p -> new Summary(p.fields().studentId(), p.fields().fullName(), p.status().name()))
            .orElse(new Summary(null, null, "NOT_SUBMITTED"));
    CurrentRoomProvider provider = rooms.getIfAvailable();
    boolean assigned = provider != null && provider.forAccount(id, calendar.today()).isPresent();
    return new Home(summary, new Room(assigned ? "ASSIGNED" : "UNASSIGNED"), notice(id));
  }

  // TRACE: US-S1-F03-010 AC-S1-F03-010-01 AC-S1-F03-010-03
  private Notice notice(UUID id) {
    Optional<Instant> latest =
        auditQuery.latest(ProfileAudit.TARGET, id.toString(), ADMINISTRATOR_CHANGES);
    Optional<Instant> viewed = statements.historyLastViewedAt(id);
    return latest
        .filter(changed -> viewed.isEmpty() || changed.isAfter(viewed.get()))
        .map(Notice::new)
        .orElse(null);
  }
}
