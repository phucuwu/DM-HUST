package vn.edu.hust.dmhust.platform.audit;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;

import jakarta.persistence.EntityManager;
import java.util.Set;
import org.junit.jupiter.api.Test;
import vn.edu.hust.dmhust.platform.web.PageQuery;

class AuditQueryTest {

  private final AuditQuery query = new AuditQuery(mock(EntityManager.class));

  @Test
  void forTargetRejectsOutOfBoundsPageAndSize() {
    assertThatThrownBy(() -> query.forTarget("STUDENT_PROFILE", "id-1", Set.of("EV"), -1, 20))
        .isInstanceOf(IllegalArgumentException.class);
    assertThatThrownBy(() -> query.forTarget("STUDENT_PROFILE", "id-1", Set.of("EV"), 0, 0))
        .isInstanceOf(IllegalArgumentException.class);
    assertThatThrownBy(() ->
            query.forTarget("STUDENT_PROFILE", "id-1", Set.of("EV"), 0, PageQuery.MAX_SIZE + 1))
        .isInstanceOf(IllegalArgumentException.class);
  }
}
