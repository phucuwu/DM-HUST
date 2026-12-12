package vn.edu.hust.dmhust.modules.identity.domain;

import java.util.Locale;

/**
 * The folding of {@code user_account.full_name_search} (changeset identity-012): lower case, then
 * Vietnamese letters with diacritics replaced by their base letter, so a search ignores letter case
 * and accents (AC-S2-F12-007-02). Must stay identical to the database expression.
 */
public final class NameFolding {

  /** The letters with diacritics, as {@code translate} takes them in the database expression. */
  public static final String FROM =
      "àáạảãâầấậẩẫăằắặẳẵèéẹẻẽêềếệểễìíịỉĩòóọỏõôồốộổỗơờớợởỡùúụủũưừứựửữỳýỵỷỹđ";

  /** Their base letters, position by position. */
  public static final String TO =
      "aaaaaaaaaaaaaaaaaeeeeeeeeeeeiiiiiooooooooooooooooouuuuuuuuuuuyyyyyd";

  private NameFolding() {}

  /** {@code text} folded as the database folds full names; {@code null} stays {@code null}. */
  public static String fold(String text) {
    if (text == null) {
      return null;
    }
    String lower = text.toLowerCase(Locale.ROOT);
    StringBuilder folded = new StringBuilder(lower.length());
    for (int i = 0; i < lower.length(); i++) {
      char c = lower.charAt(i);
      int at = FROM.indexOf(c);
      folded.append(at < 0 ? c : TO.charAt(at));
    }
    return folded.toString();
  }
}
