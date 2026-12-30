package vn.edu.hust.dmhust.modules.student.application;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.UUID;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import vn.edu.hust.dmhust.modules.student.contract.ProfileEvidence.EvidenceContent;

class EvidenceContentTest {
  @Test
  @Tag("AC-S2-F12-010-03")
  void downloadBytesAreIsolatedFromSourceAndCallerMutations() {
    byte[] source = {1, 2};
    EvidenceContent file = new EvidenceContent(UUID.randomUUID(), "application/pdf", source);
    source[0] = 3;
    byte[] download = file.content();
    assertThat(download).containsExactly(1, 2);
    download[1] = 4;
    assertThat(file.content()).containsExactly(1, 2);
  }
}
