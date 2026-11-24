package vn.edu.hust.boundaryfixture.modules.identity.application;

import vn.edu.hust.boundaryfixture.modules.student.contract.StudentApi;

/** VIOLATION: identity depends on student, even through its api package. */
public class UsesStudent {
  public String call(StudentApi student) {
    return student.profile();
  }
}
