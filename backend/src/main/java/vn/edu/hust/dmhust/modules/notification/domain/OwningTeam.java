package vn.edu.hust.dmhust.modules.notification.domain;

/** The team that owns a notice's outcome, and handles its failed deliveries. */
public enum OwningTeam {
  ACCOMMODATION,
  FINANCE;

  /** 2.04 and 2.05 outcomes belong to Accommodation Staff; 2.06 and 2.07 ones to Finance Staff. */
  public static OwningTeam of(NoticeSource source) {
    return switch (source) {
      case APPLICATION, RESIDENCY -> ACCOMMODATION;
      case FINANCE, REMINDER -> FINANCE;
    };
  }
}
