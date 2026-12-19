package vn.edu.hust.dmhust.modules.application.api.response;

import io.swagger.v3.oas.annotations.media.Schema;
import java.util.UUID;

/** A profile evidence file version a reviewer relied on. */
@Schema(name = "EvidenceRefView")
public record EvidenceRefResponse(UUID fileId, int version) {}
