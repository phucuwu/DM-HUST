package vn.edu.hust.dmhust.modules.identity.application.port.read;

import java.util.Optional;
import java.util.UUID;

/** Whether an account has a linked Google identity (S2-F12 slice S10). */
public interface GoogleLinkReadRepository {

  Optional<GoogleLinkRow> linkOf(UUID accountId);
}
