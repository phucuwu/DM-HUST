package vn.edu.hust.dmhust.modules.application.api.request;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import java.util.UUID;
import vn.edu.hust.dmhust.modules.application.domain.EvidenceRef;

/** A profile evidence file version the reviewer relied on (http-api.md, "Staff DTOs (S4)"). */
@Schema(name = "EvidenceRef")
public record EvidenceRefRequest(@NotNull UUID fileId, @NotNull @Min(1) Integer version) {

  public EvidenceRef ref() {
    return new EvidenceRef(fileId, version);
  }
}
