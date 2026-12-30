package vn.edu.hust.dmhust.modules.application.support;

import java.util.Set;
import java.util.UUID;
import java.util.function.Supplier;
import org.springframework.security.core.context.SecurityContextHolder;
import vn.edu.hust.dmhust.modules.housing.support.HousingPrincipals;
import vn.edu.hust.dmhust.modules.identity.contract.Classification;
import vn.edu.hust.dmhust.modules.identity.contract.CurrentAccount;
import vn.edu.hust.dmhust.modules.identity.contract.RoleCode;
import vn.edu.hust.dmhust.modules.identity.infrastructure.security.DmsAuthentication;

/** Runs 2.05's side of a claim: Java calls by a signed-in Accommodation Staff member. */
public final class Claims {

  private Claims() {}

  /** The result of {@code action}, called by the fixture staff account on this thread. */
  public static <T> T asStaff(Supplier<T> action) {
    SecurityContextHolder.getContext()
        .setAuthentication(
            new DmsAuthentication(
                new CurrentAccount(
                    HousingPrincipals.ACCOMMODATION_STAFF.accountId(),
                    UUID.randomUUID(),
                    Classification.STAFF,
                    Set.of(RoleCode.ACCOMMODATION_STAFF),
                    false)));
    try {
      return action.get();
    } finally {
      SecurityContextHolder.clearContext();
    }
  }
}
