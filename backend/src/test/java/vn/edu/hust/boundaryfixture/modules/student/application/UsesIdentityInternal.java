package vn.edu.hust.boundaryfixture.modules.student.application;

import vn.edu.hust.boundaryfixture.modules.identity.infrastructure.IdentityInternal;

/** VIOLATION: student uses identity outside its api package. */
public class UsesIdentityInternal {
  public String call() {
    return new IdentityInternal().secret();
  }
}
