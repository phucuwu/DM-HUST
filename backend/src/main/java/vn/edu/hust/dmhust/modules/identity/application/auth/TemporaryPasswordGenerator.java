package vn.edu.hust.dmhust.modules.identity.application.auth;

import java.security.SecureRandom;
import org.springframework.stereotype.Component;

/**
 * Temporary passwords for an administrator reset (DEC BQ-27c): 16 characters from a CSPRNG over
 * letters and digits without the look-alikes {@code 0 O 1 l I}, about 94 bits.
 */
// TRACE: US-S1-F02-012 AC-S1-F02-012-04
@Component
public class TemporaryPasswordGenerator {

  public static final String ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZabcdefghijkmnopqrstuvwxyz23456789";
  static final int LENGTH = 16;

  private final SecureRandom random = new SecureRandom();

  public String generate() {
    StringBuilder password = new StringBuilder(LENGTH);
    for (int i = 0; i < LENGTH; i++) {
      password.append(ALPHABET.charAt(random.nextInt(ALPHABET.length())));
    }
    return password.toString();
  }
}
