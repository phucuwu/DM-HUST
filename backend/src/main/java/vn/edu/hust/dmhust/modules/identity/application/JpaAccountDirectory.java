package vn.edu.hust.dmhust.modules.identity.application;

import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import org.springframework.stereotype.Service;
import vn.edu.hust.dmhust.modules.identity.api.AccountDirectory;
import vn.edu.hust.dmhust.modules.identity.infrastructure.persistence.UserAccountEntity;
import vn.edu.hust.dmhust.modules.identity.infrastructure.persistence.UserAccountRepository;

/** {@link AccountDirectory} from {@code user_account}. */
@Service
public class JpaAccountDirectory implements AccountDirectory {

  private final UserAccountRepository accounts;

  public JpaAccountDirectory(UserAccountRepository accounts) {
    this.accounts = accounts;
  }

  @Override
  public Map<UUID, String> emailsOf(Collection<UUID> accountIds) {
    Map<UUID, String> emails = new LinkedHashMap<>();
    for (UserAccountEntity account : accounts.findAllById(accountIds)) {
      emails.put(account.getId(), account.getLoginEmail());
    }
    return emails;
  }
}
