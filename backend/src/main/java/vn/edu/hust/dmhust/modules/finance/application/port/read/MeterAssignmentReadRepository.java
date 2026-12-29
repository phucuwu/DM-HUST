package vn.edu.hust.dmhust.modules.finance.application.port.read;

import java.time.Instant;
import java.util.*;
import vn.edu.hust.dmhust.modules.finance.domain.MeterAssignmentPolicy.Assignment;

/** Finance-owned facts for guarded replacement/correction commands and authorized history. */
public interface MeterAssignmentReadRepository {
  Optional<Current> find(UUID assignmentId);

  Optional<Page> history(UUID assignmentId, int page, int size);

  record MeterPage(UUID meterId, List<Current> assignments, long total, int page, int size) {
    public MeterPage {
      assignments = List.copyOf(assignments);
    }
  }

  Optional<MeterPage> forMeter(UUID meterId, int page, int size);

  Optional<MeterPage> forMeter(UUID meterId, int page, int size, String sort);

  List<Assignment> remainingForReplacement(
      UUID roomId, Set<UUID> meterIds, UUID excludedAssignmentId);

  record Revision(
      UUID id,
      long revision,
      Assignment assignment,
      UUID evidenceReference,
      Instant recordedAt,
      UUID actorId,
      UUID sourceCorrectionId,
      String reason) {}

  record Current(UUID id, Revision revision) {}

  record Page(UUID assignmentId, List<Revision> revisions, long total, int page, int size) {
    public Page {
      revisions = List.copyOf(revisions);
    }
  }
}
