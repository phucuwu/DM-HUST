package vn.edu.hust.boundaryfixture.modules.identity.domain;

import jakarta.persistence.Transient;

/** VIOLATION: an identity domain class depends on JPA. */
public class JpaInIdentityDomain {
  @Transient private String cache;
}
