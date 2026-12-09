package vn.edu.hust.dmhust.modules.housing.support;

import java.util.Set;
import java.util.UUID;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.context.SecurityContextHolder;
import vn.edu.hust.dmhust.modules.identity.contract.Classification;
import vn.edu.hust.dmhust.modules.identity.contract.CurrentAccount;
import vn.edu.hust.dmhust.modules.identity.contract.RoleCode;
import vn.edu.hust.dmhust.modules.identity.infrastructure.security.DmsAuthentication;

/**
 * Two operations started together behind a latch, each on its own thread as the Housing Manager
 * (research R4: concurrency proven by real races, never by mocks). A refusal of either side is an
 * expected outcome; only the database state afterwards is asserted. The latch itself is the shared
 * {@link vn.edu.hust.dmhust.support.Race}.
 */
public final class Race {

  private Race() {}

  /** Runs {@code a} and {@code b} at the same time and waits for both. */
  public static void run(Runnable a, Runnable b) {
    vn.edu.hust.dmhust.support.Race.run(asHousingManager(a), asHousingManager(b));
  }

  private static Runnable asHousingManager(Runnable operation) {
    return () -> {
      SecurityContextHolder.getContext()
          .setAuthentication(
              new DmsAuthentication(
                  new CurrentAccount(
                      HousingPrincipals.HOUSING_MANAGER.accountId(),
                      UUID.randomUUID(),
                      Classification.STAFF,
                      Set.of(RoleCode.HOUSING_MANAGER),
                      false)));
      try {
        operation.run();
      } catch (AccessDeniedException unauthenticatedFixture) {
        throw unauthenticatedFixture;
      } catch (RuntimeException refused) {
        // A refusal is one of the two legal outcomes; the state check decides.
      } finally {
        SecurityContextHolder.clearContext();
      }
    };
  }
}
