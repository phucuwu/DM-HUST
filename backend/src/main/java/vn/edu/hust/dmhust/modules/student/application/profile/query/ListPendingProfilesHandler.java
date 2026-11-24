package vn.edu.hust.dmhust.modules.student.application.profile.query;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import vn.edu.hust.dmhust.modules.identity.contract.AccountDirectory;
import vn.edu.hust.dmhust.modules.student.application.profile.command.ReviewProfileHandler;
import vn.edu.hust.dmhust.modules.student.application.profile.result.ProfileResult;
import vn.edu.hust.dmhust.modules.student.domain.repository.read.ProfileRow;
import vn.edu.hust.dmhust.modules.student.domain.repository.read.StudentProfileReadRepository;

/** The Housing Manager's review queue: PENDING profiles, oldest submission first (BQ-29b). */
// TRACE: US-S1-F02-013 AC-S1-F02-013-07 AC-S1-F02-013-11
@Service
public class ListPendingProfilesHandler {

  private final ReviewProfileHandler review;
  private final AccountDirectory directory;
  private final StudentProfileReadRepository statements;

  public ListPendingProfilesHandler(
      ReviewProfileHandler review,
      AccountDirectory directory,
      StudentProfileReadRepository statements) {
    this.review = review;
    this.directory = directory;
    this.statements = statements;
  }

  public Page<ProfileResult> list(int page, int size) {
    review.reviewer();
    List<ProfileRow> rows = statements.pending(page, size);
    Map<UUID, String> emails =
        directory.emailsOf(rows.stream().map(ProfileRow::accountId).toList());
    List<ProfileResult> views =
        rows.stream().map(row -> ProfileResult.of(row, emails.get(row.accountId()))).toList();
    return new PageImpl<>(views, PageRequest.of(page, size), statements.countPending());
  }
}
