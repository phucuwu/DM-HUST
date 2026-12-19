package vn.edu.hust.dmhust.modules.application.api.request;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import vn.edu.hust.dmhust.modules.application.domain.ReviewDecision.Points;

/** Upholding an appeal, with the priority inputs of the new approval (http-api.md, S4). */
@Schema(name = "UpholdRequest")
public record UpholdRequest(
    @Size(max = 1000) String decisionNote,
    @NotNull @Min(0) @Max(1) Integer disabilityPoint,
    @NotNull @Min(0) @Max(1) Integer hardshipPoint,
    @Size(max = 20) List<@Valid @NotNull EvidenceRefRequest> evidenceRefs) {

  public UpholdRequest {
    // Null elements stay until validation refuses them with 400.
    evidenceRefs =
        evidenceRefs == null ? null : Collections.unmodifiableList(new ArrayList<>(evidenceRefs));
  }

  public Points points() {
    return ApproveRequest.toPoints(disabilityPoint, hardshipPoint, evidenceRefs);
  }
}
