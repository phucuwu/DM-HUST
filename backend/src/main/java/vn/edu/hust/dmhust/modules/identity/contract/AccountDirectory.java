package vn.edu.hust.dmhust.modules.identity.contract;

import java.util.Collection;
import java.util.Map;
import java.util.UUID;

/** Read-only facts about accounts for other modules (research B6): today, their sign-in email. */
public interface AccountDirectory {

  /** The sign-in email of each existing account among {@code accountIds}. */
  Map<UUID, String> emailsOf(Collection<UUID> accountIds);
}
