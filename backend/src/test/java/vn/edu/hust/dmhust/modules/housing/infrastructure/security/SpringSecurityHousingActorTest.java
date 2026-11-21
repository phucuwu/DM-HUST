package vn.edu.hust.dmhust.modules.housing.infrastructure.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.Arrays;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.AuthorityUtils;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;

/**
 * T020: only the HOUSING_MANAGER role passes, whatever else the caller holds; a System
 * Administrator gets no implicit housing right (research R2; DEP-1: roles as {@code ROLE_<code>},
 * the principal name is the account id).
 */
class SpringSecurityHousingActorTest {

  private final SpringSecurityHousingActor actor = new SpringSecurityHousingActor();

  @AfterEach
  void clear() {
    SecurityContextHolder.clearContext();
  }

  private static void signIn(UUID account, String... roles) {
    List<SimpleGrantedAuthority> authorities =
        Arrays.stream(roles).map(r -> new SimpleGrantedAuthority("ROLE_" + r)).toList();
    SecurityContextHolder.getContext()
        .setAuthentication(
            UsernamePasswordAuthenticationToken.authenticated(
                account.toString(), null, authorities));
  }

  @Test
  @Tag("AC-S1-F04-006-07")
  void aHousingManagerPassesAndIsIdentifiedByTheAccountId() {
    UUID account = UUID.randomUUID();
    signIn(account, "HOUSING_MANAGER");
    assertThat(actor.requireHousingManager()).isEqualTo(account);
  }

  @Test
  @Tag("AC-S1-F04-006-07")
  void aHousingManagerWhoIsAlsoAdministratorPasses() {
    UUID account = UUID.randomUUID();
    signIn(account, "SYSTEM_ADMINISTRATOR", "HOUSING_MANAGER");
    assertThat(actor.requireHousingManager()).isEqualTo(account);
  }

  @Test
  @Tag("AC-S1-F04-006-07")
  void everyOtherRoleIsRefused() {
    for (String role :
        List.of(
            "SYSTEM_ADMINISTRATOR",
            "ACCOMMODATION_STAFF",
            "FINANCE_STAFF",
            "MAINTENANCE_STAFF",
            "STUDENT")) {
      signIn(UUID.randomUUID(), role);
      assertThatThrownBy(actor::requireHousingManager)
          .as(role)
          .isInstanceOf(AccessDeniedException.class);
    }
    signIn(UUID.randomUUID());
    assertThatThrownBy(actor::requireHousingManager).isInstanceOf(AccessDeniedException.class);
  }

  @Test
  @Tag("AC-S1-F04-006-07")
  void anAnonymousOrMissingCallerIsRefused() {
    assertThatThrownBy(actor::requireHousingManager).isInstanceOf(AccessDeniedException.class);

    SecurityContextHolder.getContext()
        .setAuthentication(
            new AnonymousAuthenticationToken(
                "key", "anonymousUser", AuthorityUtils.createAuthorityList("ROLE_ANONYMOUS")));
    assertThatThrownBy(actor::requireHousingManager).isInstanceOf(AccessDeniedException.class);
  }

  @Test
  @Tag("AC-S1-F04-006-07")
  void aRoleWithoutAnAccountIdAsNameIsRefused() {
    SecurityContextHolder.getContext()
        .setAuthentication(
            UsernamePasswordAuthenticationToken.authenticated(
                "not-an-account-id",
                null,
                List.of(new SimpleGrantedAuthority("ROLE_HOUSING_MANAGER"))));
    assertThatThrownBy(actor::requireHousingManager).isInstanceOf(AccessDeniedException.class);
  }
}
