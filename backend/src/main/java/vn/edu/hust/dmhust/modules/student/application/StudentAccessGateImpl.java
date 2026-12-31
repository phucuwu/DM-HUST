package vn.edu.hust.dmhust.modules.student.application;

import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Service;
import vn.edu.hust.dmhust.modules.identity.contract.StudentAccessGate;
import vn.edu.hust.dmhust.modules.student.application.port.read.StudentProfileReadRepository;
import vn.edu.hust.dmhust.modules.student.domain.ProfileInput;
import vn.edu.hust.dmhust.modules.student.domain.ProfileRow;

/**
 * The student module's answer to identity's pre-approval gate (research B6): the profile state,
 * read on every request, so an approval takes effect on the student's next request without a new
 * sign-in. No row means NOT_SUBMITTED.
 */
// TRACE: US-S1-F02-013 AC-S1-F02-013-01 AC-S1-F02-013-05
@Service
public class StudentAccessGateImpl implements StudentAccessGate {

  private final StudentProfileReadRepository statements;

  public StudentAccessGateImpl(StudentProfileReadRepository statements) {
    this.statements = statements;
  }

  @Override
  public ProfileGateState stateFor(UUID accountId) {
    return statements
        .statusOf(accountId)
        .map(status -> ProfileGateState.valueOf(status.name()))
        .orElse(ProfileGateState.NOT_SUBMITTED);
  }

  @Override
  public Optional<String> fullNameOf(UUID accountId) {
    return statements.find(accountId).map(ProfileRow::fields).map(ProfileInput::fullName);
  }
}
