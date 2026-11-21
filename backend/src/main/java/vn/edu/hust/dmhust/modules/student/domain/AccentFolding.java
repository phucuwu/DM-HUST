package vn.edu.hust.dmhust.modules.student.domain;

import java.text.Normalizer;
import java.util.Locale;

/**
 * The one accent and case folder of the student module (data-model.md; DEC §4.3 "case- and
 * accent-insensitive"): Unicode NFD, combining marks removed, {@code đ}/{@code Đ} mapped to {@code
 * d}, lower case. {@code student.full_name_search} holds a full name folded this way, and a search
 * term is folded the same way before it is compared.
 */
// TRACE: US-S1-F03-003 AC-S1-F03-003-04
public final class AccentFolding {

  private AccentFolding() {}

  public static String fold(String text) {
    if (text == null) {
      return null;
    }
    String decomposed = Normalizer.normalize(text, Normalizer.Form.NFD);
    String plain = decomposed.replaceAll("\\p{M}+", "").replace('đ', 'd').replace('Đ', 'D');
    return plain.toLowerCase(Locale.ROOT);
  }
}
