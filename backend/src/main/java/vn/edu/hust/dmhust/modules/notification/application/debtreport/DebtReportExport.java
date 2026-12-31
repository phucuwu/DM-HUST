package vn.edu.hust.dmhust.modules.notification.application.debtreport;

/** The CSV of an exported report (US-S2-F17-007) and the name to save it under. */
public final class DebtReportExport {
  private final String fileName;
  private final byte[] csv;

  DebtReportExport(String fileName, byte[] csv) {
    this.fileName = fileName;
    this.csv = csv;
  }

  public String fileName() {
    return fileName;
  }

  /** The file as UTF-8 bytes. */
  public byte[] csv() {
    return csv.clone();
  }
}
