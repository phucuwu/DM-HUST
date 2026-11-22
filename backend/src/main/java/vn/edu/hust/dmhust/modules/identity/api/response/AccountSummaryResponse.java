package vn.edu.hust.dmhust.modules.identity.api.response;

import io.swagger.v3.oas.annotations.media.Schema;
import java.util.UUID;
import vn.edu.hust.dmhust.modules.identity.application.auth.command.RegisterStudentHandler;
import vn.edu.hust.dmhust.modules.identity.domain.Classification;

/** {@code AccountSummary} of contracts/identity-api.yaml: never a hash, token or status field. */
@Schema(name = "AccountSummary")
public record AccountSummaryResponse(UUID accountId, String email, Classification classification) {

  public static AccountSummaryResponse of(RegisterStudentHandler.Registered registered) {
    return new AccountSummaryResponse(
        registered.accountId(), registered.email(), registered.classification());
  }
}
