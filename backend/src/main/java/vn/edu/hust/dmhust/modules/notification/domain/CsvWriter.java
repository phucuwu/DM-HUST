package vn.edu.hust.dmhust.modules.notification.domain;

import java.util.List;

/**
 * CSV for the debt-report export (S2-F17 research R-06): UTF-8 with a byte-order mark, so that
 * spreadsheet tools show Vietnamese names, RFC 4180 quoting, and a {@code '} before any cell that
 * starts with {@code =}, {@code +}, {@code -} or {@code @} (formula injection).
 */
public final class CsvWriter {

  /** The UTF-8 byte-order mark, written first. */
  public static final String BOM = "\uFEFF";

  private CsvWriter() {}

  // TRACE: US-S2-F17-007 AC-S2-F17-007-01
  public static String write(List<String> header, List<List<String>> rows) {
    StringBuilder csv = new StringBuilder(BOM);
    line(csv, header);
    for (List<String> row : rows) {
      line(csv, row);
    }
    return csv.toString();
  }

  private static void line(StringBuilder csv, List<String> cells) {
    for (int i = 0; i < cells.size(); i++) {
      if (i > 0) {
        csv.append(',');
      }
      csv.append(cell(cells.get(i)));
    }
    csv.append("\r\n");
  }

  static String cell(String value) {
    if (value == null) {
      return "";
    }
    String safe = value;
    if (!safe.isEmpty() && "=+-@".indexOf(safe.charAt(0)) >= 0) {
      safe = "'" + safe;
    }
    if (safe.contains(",") || safe.contains("\"") || safe.contains("\n") || safe.contains("\r")) {
      return '"' + safe.replace("\"", "\"\"") + '"';
    }
    return safe;
  }
}
