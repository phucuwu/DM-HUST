package vn.edu.hust.dmhust.modules.finance.infrastructure.persistence.adapter;

import java.time.*;
import java.util.Optional;
import org.springframework.stereotype.Component;
import vn.edu.hust.dmhust.modules.finance.application.port.read.PostedBalanceReadRepository;
import vn.edu.hust.dmhust.modules.finance.contract.*;

@Component
public class PostedBalanceQueryAdapter implements PostedBalanceQuery {
  private final PostedBalanceReadRepository balances;

  public PostedBalanceQueryAdapter(PostedBalanceReadRepository balances) {
    this.balances = balances;
  }

  // TRACE: US-S2-F15-008 AC-S2-F15-008-03 AC-S2-F15-008-04
  @Override
  public BalanceReference captureReadReference(Instant asOf) {
    return balances.capture(asOf);
  }

  // TRACE: US-S2-F15-008 AC-S2-F15-008-01 BR-S2-PAY-02
  // TRACE: US-S2-F15-008 AC-S2-F15-008-02 AC-S2-F15-008-03 AC-S2-F15-008-04
  @Override
  public BalancePage readAt(
      BalanceReference ref, BalanceFilter filter, Optional<InvoiceKey> after, int limit) {
    limit(limit, 100);
    return balances.read(ref, filter, after, limit, Optional.empty());
  }

  // TRACE: US-S2-F15-008 AC-S2-F15-008-05
  @Override
  public BalancePage readReportAt(
      BalanceReference ref, BalanceFilter filter, Optional<InvoiceKey> after, int limit) {
    limit(limit, 15000);
    return balances.read(ref, filter, after, limit, Optional.empty());
  }

  // TRACE: US-S2-F15-008 AC-S2-F15-008-05
  @Override
  public BalanceSlice reportRowsAfter(
      BalanceReference ref, BalanceFilter filter, InvoiceKey after, int limit) {
    limit(limit, 15000);
    return balances.readReportRows(ref, filter, after, limit);
  }

  // TRACE: US-S2-F15-008 AC-S2-F15-008-01 BR-S2-PAY-02
  @Override
  public BalancePage dueOn(
      LocalDate date, BalanceReference ref, Optional<InvoiceKey> after, int limit) {
    limit(limit, 100);
    return balances.read(ref, BalanceFilter.outstanding(), after, limit, Optional.of(date));
  }

  // TRACE: US-S2-F15-008 AC-S2-F15-008-01 BR-S2-PAY-02
  @Override
  public BalancePage firstOverdueOn(
      LocalDate date, BalanceReference ref, Optional<InvoiceKey> after, int limit) {
    return dueOn(date.minusDays(1), ref, after, limit);
  }

  // TRACE: US-S2-F15-008 AC-S2-F15-008-01 BR-S2-PAY-02
  @Override
  public BalanceSlice dueRowsOn(
      LocalDate date, BalanceReference ref, Optional<InvoiceKey> after, int limit) {
    limit(limit, 15000);
    return balances.readRows(ref, BalanceFilter.outstanding(), after, limit, Optional.of(date));
  }

  // TRACE: US-S2-F15-008 AC-S2-F15-008-01 BR-S2-PAY-02
  @Override
  public BalanceSlice firstOverdueRowsOn(
      LocalDate date, BalanceReference ref, Optional<InvoiceKey> after, int limit) {
    return dueRowsOn(date.minusDays(1), ref, after, limit);
  }

  private void limit(int value, int maximum) {
    if (value < 1 || value > maximum)
      throw new IllegalArgumentException("Invalid balance page limit");
  }
}
