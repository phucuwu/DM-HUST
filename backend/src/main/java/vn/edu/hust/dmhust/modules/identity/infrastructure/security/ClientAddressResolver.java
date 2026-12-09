package vn.edu.hust.dmhust.modules.identity.infrastructure.security;

import jakarta.servlet.http.HttpServletRequest;
import java.net.InetAddress;
import java.net.UnknownHostException;
import java.util.Arrays;
import java.util.Set;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import vn.edu.hust.dmhust.modules.identity.api.port.ClientAddresses;

/**
 * {@link ClientAddresses} with the trusted proxies of registration ({@code
 * dms.registration.trusted-proxies}). Only IP literals are parsed, so no hop ever causes a DNS
 * lookup; a hop that is not one falls back to the direct peer.
 */
// TRACE: US-S2-F12-004 AC-S2-F12-004-06
@Component
public final class ClientAddressResolver implements ClientAddresses {

  private static final Pattern IP_LITERAL = Pattern.compile("[0-9a-fA-F:.]{2,45}");

  private final Set<String> trustedProxies;

  public ClientAddressResolver(
      @Value("${dms.registration.trusted-proxies:}") String trustedProxies) {
    this.trustedProxies =
        trustedProxies == null
            ? Set.of()
            : Arrays.stream(trustedProxies.split(","))
                .map(String::strip)
                .filter(entry -> !entry.isEmpty())
                .collect(Collectors.toUnmodifiableSet());
  }

  @Override
  public InetAddress of(HttpServletRequest request) {
    String peer = request.getRemoteAddr();
    String chosen = peer;
    if (trustedProxies.contains(peer)) {
      String forwarded = request.getHeader("X-Forwarded-For");
      if (forwarded != null && !forwarded.isBlank()) {
        String[] hops = forwarded.split(",");
        for (int i = hops.length - 1; i >= 0; i--) {
          String hop = hops[i].strip();
          if (!hop.isEmpty() && !trustedProxies.contains(hop)) {
            chosen = hop;
            break;
          }
        }
      }
    }
    return literal(chosen).orElseGet(() -> literal(peer).orElseThrow());
  }

  private static java.util.Optional<InetAddress> literal(String text) {
    if (text == null || !IP_LITERAL.matcher(text).matches()) {
      return java.util.Optional.empty();
    }
    try {
      return java.util.Optional.of(InetAddress.getByName(text));
    } catch (UnknownHostException e) {
      return java.util.Optional.empty();
    }
  }
}
