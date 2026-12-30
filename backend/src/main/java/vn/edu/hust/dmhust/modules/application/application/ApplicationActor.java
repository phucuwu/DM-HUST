package vn.edu.hust.dmhust.modules.application.application;

import java.util.UUID;
import org.springframework.stereotype.Component;
import vn.edu.hust.dmhust.modules.identity.contract.CurrentAccount;
import vn.edu.hust.dmhust.modules.identity.contract.IdentityQueries;
import vn.edu.hust.dmhust.modules.identity.contract.Operation;
import vn.edu.hust.dmhust.modules.identity.contract.Permissions;
import vn.edu.hust.dmhust.platform.error.DomainException;

/**
 * Who is calling an applications use case. Staff commands start with {@link #require(Operation)};
 * student operations start with {@link #requireStudent()}. Both run before any validation or lookup
 * (contracts/http-api.md, common rules).
 */
@Component
public class ApplicationActor {

  private final Permissions permissions;
  private final IdentityQueries identity;

  public ApplicationActor(Permissions permissions, IdentityQueries identity) {
    this.permissions = permissions;
    this.identity = identity;
  }

  /** The caller's account id, once they hold {@code operation} (009-01). */
  // TRACE: US-S2-F13-009 AC-S2-F13-009-01 BR-AUTH-04 BR-AUTH-49
  // TRACE: US-S2-F13-009 AC-S2-F13-009-02
  public UUID require(Operation operation) {
    permissions.require(operation);
    UUID id = current().accountId();
    if (id == null) {
      throw DomainException.forbidden("FORBIDDEN", "The caller is not a DMS account.");
    }
    return id;
  }

  /** The caller's account id, if the account is classified Student; staff are refused (009-02). */
  // TRACE: US-S2-F13-009 AC-S2-F13-009-02 BR-AUTH-04
  public UUID requireStudent() {
    CurrentAccount account = current();
    if (!account.isStudent() || account.accountId() == null) {
      throw DomainException.forbidden("FORBIDDEN", "Only a Student account can do this.");
    }
    return account.accountId();
  }

  private CurrentAccount current() {
    return identity
        .current()
        .orElseThrow(
            () -> DomainException.unauthenticated("AUTH_REQUIRED", "Authentication is required."));
  }
}
