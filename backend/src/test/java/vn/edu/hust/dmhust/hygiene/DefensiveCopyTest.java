package vn.edu.hust.dmhust.hygiene;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import vn.edu.hust.dmhust.modules.identity.api.response.MeResponse;
import vn.edu.hust.dmhust.modules.identity.application.account.AccountViewResult;
import vn.edu.hust.dmhust.modules.identity.domain.Classification;
import vn.edu.hust.dmhust.modules.student.domain.CorrectionRequestRules;
import vn.edu.hust.dmhust.platform.audit.ActorType;
import vn.edu.hust.dmhust.platform.audit.AuditEntry;
import vn.edu.hust.dmhust.platform.audit.AuditQuery;

/**
 * The record types whose SpotBugs exclusions S3-F19 removed (RF-06) keep their own unmodifiable
 * copies, with the same content and order as before.
 */
class DefensiveCopyTest {

  @Test
  @Tag("AC-S3-F19-003-06")
  void meAndAccountViewKeepTheirOwnRoles() {
    List<String> roles = new ArrayList<>(List.of("ADMINISTRATOR", "FINANCE_STAFF"));
    var view =
        new AccountViewResult(
            UUID.randomUUID(), "a@hust.edu.vn", Classification.STAFF, "A", roles, false, null);
    var me = MeResponse.of(view);
    roles.add("STUDENT");

    assertThat(view.roles()).containsExactly("ADMINISTRATOR", "FINANCE_STAFF");
    assertThat(me.roles()).containsExactly("ADMINISTRATOR", "FINANCE_STAFF");
    assertThatThrownBy(() -> me.roles().add("X")).isInstanceOf(UnsupportedOperationException.class);
  }

  @Test
  @Tag("AC-S3-F19-003-06")
  void auditValuesKeepOrderAndNullsAndCannotChange() {
    Map<String, Object> values = new LinkedHashMap<>();
    values.put("z", 1);
    values.put("a", null);
    var entry = new AuditEntry(ActorType.SYSTEM, null, "EVENT", "target", "1", values, null);
    var view = new AuditQuery.AuditView(Instant.EPOCH, "EVENT", values, null);
    values.put("later", 2);

    for (Map<String, Object> copy : List.of(entry.oldValues(), view.oldValues())) {
      assertThat(new ArrayList<>(copy.keySet())).containsExactly("z", "a");
      assertThat(copy).containsEntry("z", 1).containsEntry("a", null);
    }
    assertThat(entry.newValues()).isNull();
    assertThat(view.newValues()).isNull();
    assertThatThrownBy(() -> entry.oldValues().put("x", 1))
        .isInstanceOf(UnsupportedOperationException.class);
  }

  @Test
  @Tag("AC-S3-F19-003-06")
  void aCheckedCorrectionKeepsItsOwnChanges() {
    Map<String, String> changes = new HashMap<>(Map.of("phone", "0912345678"));
    var checked = new CorrectionRequestRules.Checked(changes, "moved", List.of());
    changes.put("email", "x@y.z");

    assertThat(checked.changes()).containsExactly(Map.entry("phone", "0912345678"));
    assertThatThrownBy(() -> checked.changes().put("a", "b"))
        .isInstanceOf(UnsupportedOperationException.class);
  }
}
