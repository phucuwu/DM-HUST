package vn.edu.hust.archfixture.modules.alpha.infrastructure.web;

import java.util.List;
import vn.edu.hust.archfixture.modules.alpha.infrastructure.persistence.AlphaEntity;

/** VIOLATION (AC-S1-F01-002-05): web methods take and return an entity, also inside a generic. */
public class LeaksEntity {

  public AlphaEntity returnsEntity() {
    return null;
  }

  public void takesEntity(AlphaEntity entity) {}

  public List<AlphaEntity> returnsEntityInList() {
    return List.of();
  }

  /** Allowed: a private helper is not part of the web signature. */
  private AlphaEntity internalHelper() {
    return null;
  }

  /** Allowed: a view type. */
  public String returnsView() {
    return internalHelper() == null ? "none" : "some";
  }
}
