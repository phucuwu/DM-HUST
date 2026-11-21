package vn.edu.hust.dmhust.modules.student.domain;

import java.text.Normalizer;
import java.util.Locale;

/** The search form of a full name (data-model.md): lower case, Vietnamese diacritics removed. */
public final class FullNameSearch {

  private FullNameSearch() {}

  public static String of(String fullName) {
    String decomposed = Normalizer.normalize(fullName, Normalizer.Form.NFD);
    String plain = decomposed.replaceAll("\\p{M}+", "").replace('đ', 'd').replace('Đ', 'D');
    return plain.toLowerCase(Locale.ROOT);
  }
}
