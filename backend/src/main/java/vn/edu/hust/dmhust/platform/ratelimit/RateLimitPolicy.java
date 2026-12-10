package vn.edu.hust.dmhust.platform.ratelimit;

import java.time.Duration;
import java.util.Objects;
import java.util.regex.Pattern;

/**
 * A named limit: a cooldown after the last event of a key, and at most {@code cap} consuming events
 * within a rolling {@code window}. Consumers define their policies; the platform only enforces
 * them.
 *
 * @param name stored with each event; 1 to 40 of {@code [a-z0-9.-]}
 * @param cooldown time after the last event of the key before a new attempt; zero for none
 * @param cap the most consuming events within the window; at least one
 * @param window the rolling window for the cap; more than zero
 */
public record RateLimitPolicy(String name, Duration cooldown, int cap, Duration window) {

  private static final Pattern NAME = Pattern.compile("[a-z0-9][a-z0-9.-]{0,39}");

  public RateLimitPolicy {
    Objects.requireNonNull(name, "name");
    Objects.requireNonNull(cooldown, "cooldown");
    Objects.requireNonNull(window, "window");
    if (!NAME.matcher(name).matches()) {
      throw new IllegalArgumentException("Policy name must be 1 to 40 of [a-z0-9.-]: " + name);
    }
    if (cooldown.isNegative()) {
      throw new IllegalArgumentException("Cooldown must not be negative");
    }
    if (cap < 1) {
      throw new IllegalArgumentException("Cap must be at least one");
    }
    if (window.isNegative() || window.isZero()) {
      throw new IllegalArgumentException("Window must be positive");
    }
  }

  /** How long an event can still matter: the longer of the window and the cooldown. */
  Duration horizon() {
    return window.compareTo(cooldown) >= 0 ? window : cooldown;
  }
}
