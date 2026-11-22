package vn.edu.hust.boundaryfixture.modules.student.application;

import vn.edu.hust.boundaryfixture.modules.identity.contract.IdentityApi;

/** Allowed: student uses identity through its api package. */
public class UsesIdentityApi {
  public String call(IdentityApi identity) {
    return identity.currentAccount();
  }
}
