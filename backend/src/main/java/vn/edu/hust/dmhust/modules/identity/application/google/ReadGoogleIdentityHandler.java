package vn.edu.hust.dmhust.modules.identity.application.google;

import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.edu.hust.dmhust.modules.identity.application.error.IdentityErrorCode;
import vn.edu.hust.dmhust.modules.identity.application.google.port.GoogleOidc;
import vn.edu.hust.dmhust.modules.identity.application.port.read.GoogleLinkReadRepository;
import vn.edu.hust.dmhust.modules.identity.application.port.read.GoogleLinkRow;
import vn.edu.hust.dmhust.modules.identity.contract.IdentityQueries;

/** The signed-in owner's Google link status (S2-F12 slice S10, AC-S2-F12-006-01). */
@Service
@Transactional(readOnly = true)
public class ReadGoogleIdentityHandler {

  private final IdentityQueries identity;
  private final GoogleLinkReadRepository links;
  private final GoogleOidc google;

  public ReadGoogleIdentityHandler(
      IdentityQueries identity, GoogleLinkReadRepository links, GoogleOidc google) {
    this.identity = identity;
    this.links = links;
    this.google = google;
  }

  // TRACE: US-S2-F12-006 AC-S2-F12-006-01
  public GoogleIdentityStatus own() {
    UUID account =
        identity.current().orElseThrow(IdentityErrorCode.AUTH_REQUIRED::toException).accountId();
    Optional<GoogleLinkRow> link = links.linkOf(account);
    return new GoogleIdentityStatus(
        link.isPresent(), link.map(GoogleLinkRow::linkedAt).orElse(null), google.configured());
  }
}
