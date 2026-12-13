package vn.edu.hust.dmhust.modules.finance.domain;

import java.time.Instant;
import java.util.*;

public record ReadingImport(
    UUID id,
    UUID parentImportId,
    UUID sourceReference,
    String sourceDigest,
    UUID actor,
    Instant recordedAt,
    long revision,
    Outcome outcome,
    Instant acceptedAt,
    UUID acceptedBy,
    List<RowReport> report) {
  public enum Outcome {
    VALIDATED,
    EXCEPTION,
    ACCEPTED
  }

  public enum Status {
    VALID,
    DUPLICATE,
    EXCEPTION
  }

  public record RowReport(int row, Status status, String reason) {
    public RowReport {
      Objects.requireNonNull(status);
      if (row < 0
          || row >= 50000
          || (status == Status.EXCEPTION && (reason == null || reason.isBlank())))
        throw new IllegalArgumentException("Invalid import row report");
      if (status != Status.EXCEPTION && reason != null)
        throw new IllegalArgumentException("Unexpected row exception reason");
    }
  }

  public ReadingImport {
    Objects.requireNonNull(id);
    Objects.requireNonNull(sourceReference);
    Objects.requireNonNull(actor);
    Objects.requireNonNull(recordedAt);
    Objects.requireNonNull(outcome);
    report = List.copyOf(report);
    if (!sourceDigest.matches("[0-9a-f]{64}")
        || id.equals(parentImportId)
        || revision < 0
        || report.isEmpty()
        || report.size() > 50000)
      throw new IllegalArgumentException("Invalid import source or revision");
    for (int i = 0; i < report.size(); i++)
      if (report.get(i).row() != i) throw new IllegalArgumentException("Incomplete report");
    boolean errors = report.stream().anyMatch(r -> r.status() == Status.EXCEPTION);
    if ((outcome == Outcome.EXCEPTION) != errors
        || (outcome == Outcome.ACCEPTED) != (acceptedAt != null)
        || (outcome != Outcome.ACCEPTED && acceptedBy != null)
        || (acceptedAt != null && acceptedAt.isBefore(recordedAt)))
      throw new IllegalArgumentException("Inconsistent import outcome");
  }

  // TRACE: US-S2-F15-002 AC-S2-F15-002-02 AC-S2-F15-002-07
  public ReadingImport accept(long expectedRevision, UUID acceptor, Instant at) {
    if (expectedRevision != revision) throw new IllegalStateException("Stale import revision");
    if (outcome == Outcome.EXCEPTION)
      throw new IllegalStateException("Whole file has unresolved rows");
    if (outcome == Outcome.ACCEPTED) return this;
    return new ReadingImport(
        id,
        parentImportId,
        sourceReference,
        sourceDigest,
        actor,
        recordedAt,
        Math.incrementExact(revision),
        Outcome.ACCEPTED,
        Objects.requireNonNull(at),
        Objects.requireNonNull(acceptor),
        report);
  }
}
