package vn.edu.hust.dmhust.modules.identity.domain.repository.write;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import vn.edu.hust.dmhust.modules.identity.domain.AccountActionLink;
import vn.edu.hust.dmhust.modules.identity.domain.AccountActionLink.EndReason;
import vn.edu.hust.dmhust.modules.identity.domain.AccountActionLink.Purpose;

/**
 * Account-action links (S2-F12 research R-10). Callers lock the account's {@code user_account} row
 * first, then the links: the order of deactivation and of every completion.
 */
public interface AccountActionLinkWriteRepository {

  /** Stores a new open link; the caller ended the older open link of the purpose first. */
  void issue(AccountActionLink link, String secretDigest);

  /**
   * Ends the account's open links of {@code purpose}, or of every purpose when it is {@code null}.
   *
   * @return how many links ended
   */
  int endOpen(UUID accountId, Purpose purpose, EndReason reason, Instant now);

  /** The link with this secret digest, without a lock; empty for an unknown digest. */
  Optional<AccountActionLink> findByDigest(String secretDigest);

  /** The link with this id, locked {@code FOR UPDATE} until the end of the transaction. */
  Optional<AccountActionLink> lock(UUID linkId);

  /** Marks a locked open link used. */
  void consume(UUID linkId, Instant now);
}
