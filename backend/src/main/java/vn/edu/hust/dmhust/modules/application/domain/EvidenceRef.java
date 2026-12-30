package vn.edu.hust.dmhust.modules.application.domain;

import java.util.Objects;
import java.util.UUID;

/** A profile evidence file version that a reviewer relied on (005-01). */
public record EvidenceRef(UUID fileId, int version) {

  public EvidenceRef {
    Objects.requireNonNull(fileId, "fileId");
  }
}
