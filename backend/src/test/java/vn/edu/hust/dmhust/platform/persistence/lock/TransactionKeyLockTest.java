package vn.edu.hust.dmhust.platform.persistence.lock;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.UUID;
import org.junit.jupiter.api.Test;

/** S2-F14 T003: the advisory key of contract C-14. */
class TransactionKeyLockTest {

  private static final String NAMESPACE = "student-residency";
  private static final UUID ONE = UUID.fromString("00000000-0000-0000-0000-000000000001");

  /**
   * First 8 bytes, big-endian, of SHA-256("student-residency" || 0x00 || UUID bytes of {@link
   * #ONE}). B (2.04) and D (2.05) rely on this derivation: changing it breaks this test.
   */
  private static final long FIXED_VECTOR = -4587597893021523948L;

  @Test
  void sameInputsGiveTheSameKey() {
    UUID id = UUID.randomUUID();
    assertThat(TransactionKeyLock.key(NAMESPACE, id))
        .isEqualTo(TransactionKeyLock.key(NAMESPACE, UUID.fromString(id.toString())));
  }

  @Test
  void namespacesSeparateKeys() {
    assertThat(TransactionKeyLock.key(NAMESPACE, ONE))
        .isNotEqualTo(TransactionKeyLock.key("other", ONE));
  }

  @Test
  void idsSeparateKeys() {
    UUID two = UUID.fromString("00000000-0000-0000-0000-000000000002");
    assertThat(TransactionKeyLock.key(NAMESPACE, ONE))
        .isNotEqualTo(TransactionKeyLock.key(NAMESPACE, two));
  }

  @Test
  void fixedVectorPinsTheDerivation() {
    assertThat(TransactionKeyLock.key(NAMESPACE, ONE)).isEqualTo(FIXED_VECTOR);
  }

  @Test
  void nullInputsAreRefused() {
    assertThatThrownBy(() -> TransactionKeyLock.key(null, ONE))
        .isInstanceOf(NullPointerException.class);
    assertThatThrownBy(() -> TransactionKeyLock.key(NAMESPACE, null))
        .isInstanceOf(NullPointerException.class);
  }

  @Test
  void blankNamespaceIsRefused() {
    assertThatThrownBy(() -> TransactionKeyLock.key(" ", ONE))
        .isInstanceOf(IllegalArgumentException.class);
    assertThatThrownBy(() -> TransactionKeyLock.key("", ONE))
        .isInstanceOf(IllegalArgumentException.class);
  }
}
