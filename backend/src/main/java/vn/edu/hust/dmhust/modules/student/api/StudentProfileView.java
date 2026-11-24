package vn.edu.hust.dmhust.modules.student.api;

import com.fasterxml.jackson.annotation.JsonAnyGetter;
import java.util.Map;
import vn.edu.hust.dmhust.modules.student.application.profile.result.StudentProfileResult;

/** Only fields visible to the caller are emitted, including visible null values. */
public record StudentProfileView(@JsonAnyGetter Map<String, Object> fields) {
  public static StudentProfileView from(StudentProfileResult result) {
    return new StudentProfileView(result.fields());
  }
}
