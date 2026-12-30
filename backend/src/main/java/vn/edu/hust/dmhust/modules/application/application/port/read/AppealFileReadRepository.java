package vn.edu.hust.dmhust.modules.application.application.port.read;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** Staff reads of the files sent with an appeal (008-02). */
public interface AppealFileReadRepository {

  /** By id: the files of one appeal are stored together. */
  List<AppealFileRow> files(UUID appealId);

  /** Empty when the file belongs to another appeal. */
  Optional<Content> content(UUID appealId, UUID fileId);

  /** The bytes of one file. */
  record Content(String contentType, byte[] bytes) {

    public Content {
      bytes = bytes.clone();
    }

    @Override
    public byte[] bytes() {
      return bytes.clone();
    }
  }
}
