package vn.edu.hust.archfixture.modules.alpha.application;

import java.time.ZoneId;

/** VIOLATION (S3-F19 RF-05): a business module names its own zone instead of the calendar's. */
public class UsesLiteralZone {
  public ZoneId zone() {
    return ZoneId.of("Asia/Ho_Chi_Minh");
  }
}
