package vn.edu.hust.dmhust.modules.application.api.request;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.List;
import org.springframework.web.multipart.MultipartFile;
import vn.edu.hust.dmhust.modules.application.domain.AppealFile;

/** An appeal with files, as a multipart form (http-api.md, "Appeal files (S8)"). */
@Schema(name = "FileAppealForm")
public record FileAppealForm(
    @NotBlank @Size(max = 2000) String reason, @Schema(nullable = true) List<MultipartFile> files) {

  public FileAppealForm {
    files = files == null ? List.of() : List.copyOf(files);
  }

  /** The bytes of each file; the count is checked before any is read. */
  public List<byte[]> contents() {
    AppealFile.requireCount(files.size());
    return files.stream().map(FileAppealForm::bytes).toList();
  }

  private static byte[] bytes(MultipartFile file) {
    try {
      return file.getBytes();
    } catch (IOException e) {
      throw new UncheckedIOException(e);
    }
  }
}
