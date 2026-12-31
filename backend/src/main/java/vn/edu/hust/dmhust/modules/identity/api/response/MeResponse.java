package vn.edu.hust.dmhust.modules.identity.api.response;

import com.fasterxml.jackson.annotation.JsonInclude;
import io.swagger.v3.oas.annotations.media.Schema;
import java.util.List;
import java.util.UUID;
import vn.edu.hust.dmhust.modules.identity.application.account.AccountViewResult;
import vn.edu.hust.dmhust.modules.identity.domain.Classification;

/** {@code Me} of contracts/identity-api.yaml. No token, hash or internal security field. */
@Schema(name = "Me")
@JsonInclude(JsonInclude.Include.ALWAYS)
public record MeResponse(
    UUID accountId,
    String email,
    Classification classification,
    String fullName,
    List<String> roles,
    boolean mustChangePassword,
    String profileStatus) {

  /** Keeps its own unmodifiable copy of {@code roles} (S3-F19 RF-06). */
  // TRACE: US-S3-F19-003 AC-S3-F19-003-06
  public MeResponse {
    roles = List.copyOf(roles);
  }

  public static MeResponse of(AccountViewResult view) {
    return new MeResponse(
        view.accountId(),
        view.email(),
        view.classification(),
        view.fullName(),
        view.roles(),
        view.mustChangePassword(),
        view.profileStatus());
  }
}
