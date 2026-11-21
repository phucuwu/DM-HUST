package vn.edu.hust.dmhust;

import java.util.TimeZone;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/** Entry point of the HUST Dormitory Management System backend. */
// TRACE: US-S1-F01-001 AC-S1-F01-001-01
@SpringBootApplication
public class DmsApplication {

  public static void main(String[] args) {
    // Instants are stored in UTC (Constitution V); business dates use the business calendar.
    TimeZone.setDefault(TimeZone.getTimeZone("UTC"));
    SpringApplication.run(DmsApplication.class, args);
  }
}
