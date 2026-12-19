package vn.edu.hust.dmhust.modules.application.api.request;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.List;
import vn.edu.hust.dmhust.modules.application.domain.ReviewDecision.Points;

/** An approval of the revision the reviewer saw (http-api.md, "Staff DTOs (S4)"). */
@Schema(name = "ApproveRequest")
public record ApproveRequest(
    @NotNull Long revision,
    @NotNull @Min(0) @Max(1) Integer disabilityPoint,
    @NotNull @Min(0) @Max(1) Integer hardshipPoint,
    @Size(max = 20) List<@Valid @NotNull EvidenceRefRequest> evidenceRefs) {

  public Points points() {
    return toPoints(disabilityPoint, hardshipPoint, evidenceRefs);
  }

  static Points toPoints(int disability, int hardship, List<EvidenceRefRequest> refs) {
    return new Points(
        disability,
        hardship,
        refs == null ? List.of() : refs.stream().map(EvidenceRefRequest::ref).toList());
  }
}
