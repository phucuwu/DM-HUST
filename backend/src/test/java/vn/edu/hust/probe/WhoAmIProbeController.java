package vn.edu.hust.probe;

import java.util.Map;
import java.util.TreeSet;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;
import vn.edu.hust.dmhust.modules.identity.contract.IdentityQueries;

/**
 * Test-only handler at {@code /api/probe/whoami}: answers who {@link IdentityQueries} says is
 * signed in. Outside every scanned package; only a test that imports it sees it.
 */
@RestController
public class WhoAmIProbeController {

  private final IdentityQueries identity;

  public WhoAmIProbeController(IdentityQueries identity) {
    this.identity = identity;
  }

  @GetMapping("/api/probe/whoami")
  public Map<String, Object> whoami() {
    return identity
        .current()
        .<Map<String, Object>>map(a ->
            Map.of(
                "accountId", a.accountId().toString(),
                "sessionId", a.sessionId().toString(),
                "classification", a.classification().name(),
                "roles", new TreeSet<>(a.roles().stream().map(Enum::name).toList()),
                "mustChangePassword", a.mustChangePassword()))
        .orElse(Map.of());
  }
}
