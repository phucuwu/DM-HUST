package vn.edu.hust.dmhust.modules.student.application.port.read;

import java.util.UUID;

/** The bytes of one supporting-file version (AC-S2-F12-010-03). */
public record EvidenceContentRow(UUID fileId, String contentType, byte[] content) {

  public EvidenceContentRow {
    content = content.clone();
  }

  @Override
  public byte[] content() {
    return content.clone();
  }
}
