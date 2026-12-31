package vn.edu.hust.dmhust.docs;

import java.nio.file.Files;
import java.nio.file.Path;

/** Paths of the repository-root documentation (S3-F21), from {@code backend/} or the root. */
final class RepositoryDocs {

  private RepositoryDocs() {}

  static Path root() {
    Path here = Path.of("").toAbsolutePath();
    return Files.isDirectory(here.resolve("backend")) ? here : here.getParent();
  }

  static Path resolve(String relative) {
    return root().resolve(relative);
  }
}
