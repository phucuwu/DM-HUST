package vn.edu.hust.dmhust.modules.student.domain;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

/** T017: the one accent and case folder used for stored names and search terms. */
class AccentFoldingTest {

  @Test
  @Tag("AC-S1-F03-003-04")
  void vietnameseNamesFoldToPlainLowerCase() {
    assertThat(AccentFolding.fold("Nguyễn Văn Đức")).isEqualTo("nguyen van duc");
    assertThat(AccentFolding.fold("ĐẶNG THỊ Ánh")).isEqualTo("dang thi anh");
    assertThat(AccentFolding.fold("nguyen van duc")).isEqualTo("nguyen van duc");
    assertThat(AccentFolding.fold(null)).isNull();
  }
}
