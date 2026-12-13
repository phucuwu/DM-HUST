package vn.edu.hust.dmhust.modules.finance.domain;

import java.math.*;
import java.time.*;
import java.util.*;

/** Pure financial predicate only; never executes a D clearance transition. */
public final class FinancialReadinessPolicy {
  public enum Block {
    POSITIVE_POSTED_BALANCE,
    UNRESOLVED_FINAL_CHARGES,
    FINANCE_INCOMPLETE
  }

  public record Result(boolean ready, Set<Block> blockingCategories) {
    public Result {
      blockingCategories = Set.copyOf(blockingCategories);
    }
  }

  // TRACE: US-S2-F15-009 AC-S2-F15-009-01 AC-S2-F15-009-02
  public Result evaluate(
      Optional<BigInteger> debt, boolean complete, boolean finalChargesComplete) {
    Objects.requireNonNull(debt);
    debt.ifPresent(ExactMoney::unsigned);
    if (complete && debt.isEmpty())
      throw new IllegalArgumentException("Complete financial basis requires debt value");
    var blocked = EnumSet.noneOf(Block.class);
    if (!complete || debt.isEmpty()) blocked.add(Block.FINANCE_INCOMPLETE);
    if (debt.isPresent() && debt.get().signum() > 0) blocked.add(Block.POSITIVE_POSTED_BALANCE);
    if (!finalChargesComplete) blocked.add(Block.UNRESOLVED_FINAL_CHARGES);
    return new Result(blocked.isEmpty(), blocked);
  }
}
