package vn.edu.hust.dmhust.modules.student.api.response;

import com.fasterxml.jackson.annotation.JsonAnyGetter;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import vn.edu.hust.dmhust.modules.student.application.student.StudentProfileResult;

/** Only fields visible to the caller are emitted, including visible null values. */
public record StudentProfileResponse(@JsonAnyGetter Map<String, Object> fields) {

  public StudentProfileResponse {
    fields = fields == null ? Map.of() : Collections.unmodifiableMap(new LinkedHashMap<>(fields));
  }

  public Map<String, Object> fields() {
    return Collections.unmodifiableMap(new LinkedHashMap<>(fields));
  }

  public static StudentProfileResponse from(StudentProfileResult result) {
    return new StudentProfileResponse(result.fields());
  }
}
