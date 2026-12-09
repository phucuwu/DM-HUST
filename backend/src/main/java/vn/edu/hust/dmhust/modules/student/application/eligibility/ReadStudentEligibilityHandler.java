package vn.edu.hust.dmhust.modules.student.application.eligibility;

import java.util.Collection;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import vn.edu.hust.dmhust.modules.identity.contract.AccountStatusQuery;
import vn.edu.hust.dmhust.modules.identity.contract.AccountStatusQuery.AccountStatus;
import vn.edu.hust.dmhust.modules.identity.contract.Classification;
import vn.edu.hust.dmhust.modules.student.application.port.read.StudentProfileReadRepository;
import vn.edu.hust.dmhust.modules.student.contract.StudentEligibility;
import vn.edu.hust.dmhust.modules.student.domain.ProfileRow;
import vn.edu.hust.dmhust.modules.student.domain.ProfileStatus;

/**
 * Contract C-01 of S2-F12 ({@code
 * specs/012-s2-account-administration/contracts/student-eligibility.md}): the three facts that gate
 * 2.04 applications and 2.05 allocation. The account status comes from identity through {@link
 * AccountStatusQuery}; the profile from this module.
 *
 * <p>The locked reads follow the global lock order of constitution §V 2.3.0: every {@code
 * user_account} row first, then every {@code student} row, each tier in one statement in ascending
 * id order. They never lock per id in a loop.
 */
@Service
public class ReadStudentEligibilityHandler implements StudentEligibility {

  /** The most ids one call accepts (contract C-01, section 3.3). */
  static final int MAX_IDS = 1000;

  private final AccountStatusQuery accounts;
  private final StudentProfileReadRepository profiles;

  public ReadStudentEligibilityHandler(
      AccountStatusQuery accounts, StudentProfileReadRepository profiles) {
    this.accounts = accounts;
    this.profiles = profiles;
  }

  // TRACE: US-S2-F12-009 AC-S2-F12-009-02
  @Override
  @Transactional(readOnly = true)
  public Facts read(UUID accountId) {
    Objects.requireNonNull(accountId, "accountId");
    Optional<AccountStatus> status = accounts.find(accountId);
    Optional<ProfileRow> profile = isStudent(status) ? profiles.find(accountId) : Optional.empty();
    return facts(accountId, status, profile);
  }

  // TRACE: US-S2-F12-009 AC-S2-F12-009-02
  @Override
  @Transactional(readOnly = true)
  public Map<UUID, Facts> readAll(Collection<UUID> accountIds) {
    Set<UUID> ids = distinct(accountIds);
    if (ids.isEmpty()) {
      return new LinkedHashMap<>();
    }
    Map<UUID, AccountStatus> statuses = accounts.findAll(ids);
    Set<UUID> students = students(ids, statuses);
    Map<UUID, ProfileRow> found =
        students.isEmpty() ? Map.of() : byAccount(profiles.findAll(students));
    return assemble(ids, statuses, found);
  }

  // TRACE: US-S2-F12-009 AC-S2-F12-009-03
  @Override
  @Transactional(propagation = Propagation.MANDATORY)
  public Facts readLocked(UUID accountId) {
    Objects.requireNonNull(accountId, "accountId");
    // user_account FOR SHARE, then student FOR SHARE: never the student tier first.
    Optional<AccountStatus> status = accounts.lockForShare(accountId);
    Optional<ProfileRow> profile =
        isStudent(status) ? profiles.findForShare(accountId) : Optional.empty();
    return facts(accountId, status, profile);
  }

  // TRACE: US-S2-F12-009 AC-S2-F12-009-03
  @Override
  @Transactional(propagation = Propagation.MANDATORY)
  public Map<UUID, Facts> readAllLocked(Collection<UUID> accountIds) {
    Set<UUID> ids = distinct(accountIds);
    if (ids.isEmpty()) {
      return new LinkedHashMap<>();
    }
    // Every account row, in one statement, before any student row (constitution §V 2.3.0).
    Map<UUID, AccountStatus> statuses = accounts.lockAllForShare(ids);
    Set<UUID> students = students(ids, statuses);
    Map<UUID, ProfileRow> found =
        students.isEmpty() ? Map.of() : byAccount(profiles.findAllForShare(students));
    return assemble(ids, statuses, found);
  }

  /** The distinct ids, after the null and size checks of contract C-01, section 3.4. */
  private static Set<UUID> distinct(Collection<UUID> accountIds) {
    Objects.requireNonNull(accountIds, "accountIds");
    Set<UUID> ids = new LinkedHashSet<>();
    for (UUID id : accountIds) {
      ids.add(Objects.requireNonNull(id, "accountIds element"));
    }
    if (ids.size() > MAX_IDS) {
      throw new IllegalArgumentException(
          "At most " + MAX_IDS + " account ids per call, got " + ids.size());
    }
    return ids;
  }

  private static Set<UUID> students(Set<UUID> ids, Map<UUID, AccountStatus> statuses) {
    Set<UUID> students = new LinkedHashSet<>();
    for (UUID id : ids) {
      if (isStudent(Optional.ofNullable(statuses.get(id)))) {
        students.add(id);
      }
    }
    return students;
  }

  private static Map<UUID, ProfileRow> byAccount(Collection<ProfileRow> rows) {
    Map<UUID, ProfileRow> byAccount = new HashMap<>();
    for (ProfileRow row : rows) {
      byAccount.put(row.accountId(), row);
    }
    return byAccount;
  }

  private static Map<UUID, Facts> assemble(
      Set<UUID> ids, Map<UUID, AccountStatus> statuses, Map<UUID, ProfileRow> profiles) {
    Map<UUID, Facts> facts = new LinkedHashMap<>();
    for (UUID id : ids) {
      facts.put(
          id,
          facts(id, Optional.ofNullable(statuses.get(id)), Optional.ofNullable(profiles.get(id))));
    }
    return facts;
  }

  private static boolean isStudent(Optional<AccountStatus> status) {
    return status.filter(s -> s.classification() == Classification.STUDENT).isPresent();
  }

  /**
   * The mapping of contract C-01, section 3.1. An unknown id and a Staff account give the same
   * answer, so it never says which.
   */
  private static Facts facts(
      UUID accountId, Optional<AccountStatus> status, Optional<ProfileRow> profile) {
    if (!isStudent(status)) {
      return new Facts(accountId, Subject.NOT_A_STUDENT, false, false, Optional.empty());
    }
    boolean active = status.get().active();
    boolean approved = profile.filter(p -> p.status() == ProfileStatus.APPROVED).isPresent();
    Optional<Enrollment> enrollment =
        profile.map(p -> p.fields().enrollmentStatus()).map(Enrollment::valueOf);
    return new Facts(accountId, Subject.STUDENT, active, approved, enrollment);
  }
}
