package vn.edu.hust.dmhust.modules.notification.domain;

import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.function.Function;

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
  public static <T> byte[] write(
      List<String> header, List<T> rows, Function<T, List<String>> cells) {
    byte[] bom = BOM.getBytes(StandardCharsets.UTF_8);
    byte[] first = line(header);
    // The rows are encoded twice, to measure and to write, so that the file is in memory only once.
    int size = bom.length + first.length;
    for (T row : rows) {
      size = Math.addExact(size, line(cells.apply(row)).length);
    }
    ByteBuffer csv = ByteBuffer.allocate(size).put(bom).put(first);
    for (T row : rows) {
      csv.put(line(cells.apply(row)));
    }
    return csv.array();
  }

  private static byte[] line(List<String> cells) {
    StringBuilder line = new StringBuilder(256);
    for (int i = 0; i < cells.size(); i++) {
      if (i > 0) {
        line.append(',');
      }
      line.append(cell(cells.get(i)));
    }
    return line.append("\r\n").toString().getBytes(StandardCharsets.UTF_8);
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
