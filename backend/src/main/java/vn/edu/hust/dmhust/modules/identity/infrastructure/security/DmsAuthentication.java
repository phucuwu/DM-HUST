package vn.edu.hust.dmhust.modules.identity.infrastructure.security;

import java.util.List;
import org.springframework.security.authentication.AbstractAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import vn.edu.hust.dmhust.modules.identity.contract.CurrentAccount;

/**
 * The authentication of a request carrying a valid DMS session. Its authorities are the account's
 * roles as read from the database for this request ({@code ROLE_<code>}).
 */
// TRACE: US-S1-F02-005 AC-S1-F02-005-01
public final class DmsAuthentication extends AbstractAuthenticationToken {

  private final CurrentAccount account;

  public DmsAuthentication(CurrentAccount account) {
    super(
        account.roles().stream()
            .map(role -> new SimpleGrantedAuthority("ROLE_" + role.name()))
            .sorted((a, b) -> a.getAuthority().compareTo(b.getAuthority()))
            .toList());
    this.account = account;
    setAuthenticated(true);
  }

  public CurrentAccount account() {
    return account;
  }

  @Override
  public Object getCredentials() {
    return "";
  }

  @Override
  public Object getPrincipal() {
    return account;
  }

  @Override
  public String getName() {
    return account.accountId().toString();
  }

  static List<String> authorityNames(DmsAuthentication authentication) {
    return authentication.getAuthorities().stream().map(a -> a.getAuthority()).toList();
  }
}
