package vn.edu.hust.dmhust.modules.application.api.response;

import io.swagger.v3.oas.annotations.media.Schema;
import java.time.Instant;
import java.util.UUID;
import vn.edu.hust.dmhust.modules.application.application.port.read.AppealFileRow;

/** One file of an appeal (http-api.md, "Appeal files (S8)"). */
@Schema(name = "AppealFile")
public record AppealFileResponse(
    UUID fileId, String contentType, long sizeBytes, String sha256, Instant uploadedAt) {

  public static AppealFileResponse from(AppealFileRow f) {
    return new AppealFileResponse(
        f.fileId(), f.contentType(), f.sizeBytes(), f.sha256(), f.uploadedAt());
  }
}
