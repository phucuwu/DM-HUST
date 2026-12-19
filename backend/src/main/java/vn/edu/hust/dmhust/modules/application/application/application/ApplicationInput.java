package vn.edu.hust.dmhust.modules.application.application.application;

import java.time.LocalDate;
import vn.edu.hust.dmhust.modules.application.domain.ApplicationDetails;
import vn.edu.hust.dmhust.modules.application.domain.StayRange;

/** The editable fields of a submit or edit request. */
public record ApplicationInput(
    LocalDate stayStart,
    LocalDate stayEnd,
    String preferences,
    boolean claimsDisability,
    boolean claimsHardship) {

  ApplicationDetails details() {
    return new ApplicationDetails(
        new StayRange(stayStart, stayEnd), preferences, claimsDisability, claimsHardship);
  }
}
