package vn.edu.hust.boundaryfixture.modules.student.domain;

import jakarta.servlet.http.HttpServletRequest;

/** VIOLATION: a student domain class depends on the servlet API. */
public class ServletInStudentDomain {
  public String read(HttpServletRequest request) {
    return request.getRemoteAddr();
  }
}
