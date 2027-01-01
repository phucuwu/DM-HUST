package vn.edu.hust.dmhust.modules.application.api.request;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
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

  /** Where to read each file from; the count is checked before any is read. */
  public List<AppealFile.Source> contents() {
    AppealFile.requireCount(files.size());
    return files.stream().<AppealFile.Source>map(file -> file::getInputStream).toList();
  }
}
