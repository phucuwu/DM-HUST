package vn.edu.hust.dmhust.modules.identity.domain;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.text.Normalizer;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * The password policy of BQ-27a: 8 to 64 characters, not on the bundled common-password list, and
 * no character-class rule. Passwords are compared after Unicode NFC normalisation,
 * case-insensitively; length counts characters (code points of the NFC form), not bytes, so long
 * Vietnamese passphrases are allowed. Checked offline: the list ships with the application
 * (research B2).
 */
// TRACE: US-S1-F02-010 AC-S1-F02-010-03 AC-S1-F02-012-03
public final class PasswordPolicy {

  public static final int MIN_LENGTH = 8;
  public static final int MAX_LENGTH = 64;
  static final String BUNDLED_LIST = "security/common-passwords.txt";

  /** Why a password is refused. */
  public enum Violation {
    TOO_SHORT,
    TOO_LONG,
    COMMON
  }

  private final Set<String> common;

  /** A policy over {@code commonPasswords}, normalised the same way as candidate passwords. */
  // TRACE: US-S1-F02-010 AC-S1-F02-010-03 AC-S1-F02-012-03
  public PasswordPolicy(Set<String> commonPasswords) {
    Set<String> normalised = new HashSet<>();
    for (String entry : commonPasswords) {
      normalised.add(key(entry));
    }
    this.common = Set.copyOf(normalised);
  }

  /** The policy over the bundled list; fails if the list is missing, so it is never skipped. */
  public static PasswordPolicy withBundledList() {
    ClassLoader loader = PasswordPolicy.class.getClassLoader();
    try (InputStream in = loader.getResourceAsStream(BUNDLED_LIST)) {
      if (in == null) {
        throw new IllegalStateException("Missing classpath resource " + BUNDLED_LIST);
      }
      Set<String> entries = new HashSet<>();
      try (BufferedReader reader =
          new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8))) {
        String line;
        while ((line = reader.readLine()) != null) {
          String entry = line.strip();
          if (!entry.isEmpty()) {
            entries.add(entry);
          }
        }
      }
      return new PasswordPolicy(entries);
    } catch (IOException e) {
      throw new UncheckedIOException("Cannot read " + BUNDLED_LIST, e);
    }
  }

  /** Every rule {@code password} breaks; empty means accepted. */
  public List<Violation> violations(String password) {
    List<Violation> violations = new ArrayList<>();
    int length = length(password);
    if (length < MIN_LENGTH) {
      violations.add(Violation.TOO_SHORT);
    } else if (length > MAX_LENGTH) {
      violations.add(Violation.TOO_LONG);
    }
    if (isCommon(password)) {
      violations.add(Violation.COMMON);
    }
    return List.copyOf(violations);
  }

  /** The policy's length: characters (code points) of the NFC form, not bytes or UTF-16 units. */
  public static int length(String password) {
    String nfc = Normalizer.normalize(password, Normalizer.Form.NFC);
    return nfc.codePointCount(0, nfc.length());
  }

  public boolean isCommon(String password) {
    return common.contains(key(password));
  }

  public int listSize() {
    return common.size();
  }

  private static String key(String value) {
    return Normalizer.normalize(value, Normalizer.Form.NFC).toLowerCase(Locale.ROOT);
  }
}
