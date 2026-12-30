package vn.edu.hust.dmhust.modules.finance.application.payment;

import static org.assertj.core.api.Assertions.*;

import java.math.BigInteger;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import vn.edu.hust.dmhust.modules.finance.contract.ReceiptPostingCommand;
import vn.edu.hust.dmhust.modules.finance.contract.ReceiptPostingCommand.Action;
import vn.edu.hust.dmhust.modules.finance.contract.ReceiptPostingCommand.TrustedActor;

class ManageReceiptPostingHandlerTest {
  private static final UUID ACTION = UUID.randomUUID();
  private static final UUID RECEIPT = UUID.randomUUID();
  private static final UUID A = UUID.randomUUID();
  private static final UUID B = UUID.randomUUID();
  private static final UUID ACTOR = UUID.randomUUID();

  private static ReceiptPostingCommand command(
      Action action,
      Optional<UUID> source,
      Optional<UUID> target,
      long amount,
      Optional<UUID> corrects,
      Instant checkedAt) {
    return new ReceiptPostingCommand(
        ACTION,
        RECEIPT,
        action,
        source,
        target,
        BigInteger.valueOf(amount),
        "rev-1",
        corrects,
        new TrustedActor(ACTOR, checkedAt));
  }

  @Test
  @Tag("AC-S2-F15-008-01")
  void theFingerprintIgnoresTheAuthorizationTimeButCoversEveryActionInput() {
    var first =
        command(
            Action.CONFIRM,
            Optional.empty(),
            Optional.of(A),
            10,
            Optional.empty(),
            Instant.parse("2027-01-01T00:00:00Z"));
    var reauthorized =
        command(
            Action.CONFIRM,
            Optional.empty(),
            Optional.of(A),
            10,
            Optional.empty(),
            Instant.parse("2027-01-01T00:05:00Z"));
    var changed =
        command(
            Action.CONFIRM,
            Optional.empty(),
            Optional.of(A),
            11,
            Optional.empty(),
            Instant.parse("2027-01-01T00:00:00Z"));
    assertThat(ManageReceiptPostingHandler.digest(first))
        .isEqualTo(ManageReceiptPostingHandler.digest(reauthorized))
        .isNotEqualTo(ManageReceiptPostingHandler.digest(changed))
        .matches("[0-9a-f]{64}");
  }

  @Test
  @Tag("AC-S2-F15-008-01")
  void invalidActionShapesAndAmountsAreRefusedBeforeAnyEffect() {
    var at = Instant.parse("2027-01-01T00:00:00Z");
    var corrects = Optional.of(UUID.randomUUID());
    assertThatIllegalArgumentException()
        .isThrownBy(
            () -> command(Action.CONFIRM, Optional.of(A), Optional.of(B), 1, Optional.empty(), at));
    assertThatIllegalArgumentException()
        .isThrownBy(
            () -> command(Action.CONFIRM, Optional.empty(), Optional.of(A), 1, corrects, at));
    assertThatIllegalArgumentException()
        .isThrownBy(() ->
            command(Action.REVERSE, Optional.of(A), Optional.empty(), 1, Optional.empty(), at));
    assertThatIllegalArgumentException()
        .isThrownBy(() -> command(Action.REVERSE, Optional.of(A), Optional.of(B), 1, corrects, at));
    assertThatIllegalArgumentException()
        .isThrownBy(() -> command(Action.MOVE, Optional.of(A), Optional.of(A), 1, corrects, at));
    assertThatIllegalArgumentException()
        .isThrownBy(() -> command(Action.MOVE, Optional.of(A), Optional.of(B), 0, corrects, at));
    assertThatIllegalArgumentException()
        .isThrownBy(() ->
            command(Action.REVERSE, Optional.of(A), Optional.empty(), 1, Optional.of(ACTION), at));
    assertThatIllegalArgumentException()
        .isThrownBy(() ->
            new ReceiptPostingCommand(
                ACTION,
                RECEIPT,
                Action.CONFIRM,
                Optional.empty(),
                Optional.of(A),
                ReceiptPostingCommand.MONEY_LIMIT,
                "rev-1",
                Optional.empty(),
                new TrustedActor(ACTOR, at)));
    assertThatIllegalArgumentException()
        .isThrownBy(() ->
            new ReceiptPostingCommand(
                ACTION,
                RECEIPT,
                Action.CONFIRM,
                Optional.empty(),
                Optional.of(A),
                BigInteger.ONE,
                " ",
                Optional.empty(),
                new TrustedActor(ACTOR, at)));
    assertThatCode(() -> command(Action.MOVE, Optional.of(A), Optional.of(B), 1, corrects, at))
        .doesNotThrowAnyException();
  }
}
