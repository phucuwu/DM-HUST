package vn.edu.hust.dmhust.modules.application.domain;

import java.util.Objects;
import java.util.UUID;

/**
 * A profile evidence file version that a reviewer relied on (analysis S4-H1; empty until the lead
 * closes OPEN-02 for the evidence ACs).
 */
public record EvidenceRef(UUID fileId, int version) {

  public EvidenceRef {
    Objects.requireNonNull(fileId, "fileId");
  }
}
