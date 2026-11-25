package vn.edu.hust.dmhust.modules.identity.application.account.query;

import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import org.springframework.stereotype.Service;
import vn.edu.hust.dmhust.modules.identity.contract.AccountDirectory;
import vn.edu.hust.dmhust.modules.identity.domain.UserAccount;
import vn.edu.hust.dmhust.modules.identity.domain.repository.read.AccountReadRepository;

/** {@link AccountDirectory} from {@code user_account}. */
@Service
public class AccountDirectoryQueryHandler implements AccountDirectory {

  private final AccountReadRepository accounts;

  public AccountDirectoryQueryHandler(AccountReadRepository accounts) {
    this.accounts = accounts;
  }

  @Override
  public Map<UUID, String> emailsOf(Collection<UUID> accountIds) {
    Map<UUID, String> emails = new LinkedHashMap<>();
    for (UserAccount account : accounts.findAllById(accountIds)) {
      emails.put(account.id(), account.loginEmail());
    }
    return emails;
  }
}
