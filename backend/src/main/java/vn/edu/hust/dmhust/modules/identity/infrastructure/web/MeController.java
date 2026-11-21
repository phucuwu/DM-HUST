package vn.edu.hust.dmhust.modules.identity.infrastructure.web;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import vn.edu.hust.dmhust.modules.identity.api.CurrentAccount;
import vn.edu.hust.dmhust.modules.identity.api.IdentityQueries;
import vn.edu.hust.dmhust.modules.identity.application.DescribeAccount;
import vn.edu.hust.dmhust.platform.web.ApiResponse;

/** The {@code me} operations of contracts/identity-api.yaml: the caller's own account. */
@RestController
@RequestMapping("/api/me")
public class MeController {

  private final IdentityQueries identity;
  private final DescribeAccount describe;

  public MeController(IdentityQueries identity, DescribeAccount describe) {
    this.identity = identity;
    this.describe = describe;
  }

  /** Operation {@code getMe}. */
  // TRACE: US-S1-F02-011 AC-S1-F02-011-01 AC-S1-F02-011-06
  @GetMapping
  public ApiResponse<MeResponse> getMe() {
    CurrentAccount account =
        identity
            .current()
            .orElseThrow(() -> new IdentityException(IdentityErrorCode.AUTH_REQUIRED));
    return ApiResponse.ok(MeResponse.of(describe.describe(account.accountId())));
  }
}
