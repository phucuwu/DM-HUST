package vn.edu.hust.dmhust.modules.student.application.labels;

import java.util.Collection;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.edu.hust.dmhust.modules.identity.contract.AccountStatusQuery;
import vn.edu.hust.dmhust.modules.identity.contract.AccountStatusQuery.AccountStatus;
import vn.edu.hust.dmhust.modules.identity.contract.Classification;
import vn.edu.hust.dmhust.modules.student.application.port.read.StudentProfileReadRepository;
import vn.edu.hust.dmhust.modules.student.contract.StudentLabels;
import vn.edu.hust.dmhust.modules.student.domain.ProfileRow;
import vn.edu.hust.dmhust.modules.student.domain.ProfileStatus;

/**
 * Contract C-04 of S2-F12: the Student ID and full name of student accounts, and nothing else. The
 * account classification comes from identity through {@link AccountStatusQuery}; profiles are read
 * only for Student accounts.
 */
@Service
public class ReadStudentLabelsHandler implements StudentLabels {

  /** The most ids one call accepts, as for contract C-01. */
  static final int MAX_IDS = 1000;

  private static final Set<ProfileStatus> LABELLED =
      Set.of(ProfileStatus.PENDING, ProfileStatus.APPROVED);

  private final AccountStatusQuery accounts;
  private final StudentProfileReadRepository profiles;

  public ReadStudentLabelsHandler(
      AccountStatusQuery accounts, StudentProfileReadRepository profiles) {
    this.accounts = accounts;
    this.profiles = profiles;
  }

  // TRACE: US-S2-F12-009 AC-S2-F12-009-04
  @Override
  @Transactional(readOnly = true)
  public Map<UUID, Label> of(Collection<UUID> accountIds) {
    Set<UUID> ids = distinct(accountIds);
    Map<UUID, Label> labels = new LinkedHashMap<>();
    if (ids.isEmpty()) {
      return labels;
    }
    Map<UUID, AccountStatus> statuses = accounts.findAll(ids);
    Set<UUID> students = new LinkedHashSet<>();
    for (UUID id : ids) {
      AccountStatus status = statuses.get(id);
      if (status != null && status.classification() == Classification.STUDENT) {
        students.add(id);
      }
    }
    Map<UUID, ProfileRow> found = new HashMap<>();
    if (!students.isEmpty()) {
      for (ProfileRow row : profiles.findAll(students)) {
        found.put(row.accountId(), row);
      }
    }
    for (UUID id : ids) {
      ProfileRow row = students.contains(id) ? found.get(id) : null;
      labels.put(
          id,
          row != null && LABELLED.contains(row.status())
              ? new Label.Known(id, row.fields().studentId(), row.fields().fullName())
              : new Label.Unknown(id));
    }
    return labels;
  }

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
}
