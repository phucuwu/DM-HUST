package vn.edu.hust.dmhust.modules.finance.infrastructure.housing;

import java.math.BigInteger;
import java.time.Instant;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.springframework.stereotype.Component;
import vn.edu.hust.dmhust.modules.finance.contract.Coverage;
import vn.edu.hust.dmhust.modules.finance.contract.Coverage.SourceProblem;
import vn.edu.hust.dmhust.modules.finance.contract.EffectiveHousingFactsPort;
import vn.edu.hust.dmhust.modules.finance.contract.HousingFactsBatch;
import vn.edu.hust.dmhust.modules.finance.contract.RentSegment;
import vn.edu.hust.dmhust.modules.housing.contract.EffectiveHousingHistory;
import vn.edu.hust.dmhust.modules.housing.contract.EffectiveHousingHistory.RoomHistory;

/**
 * Finance's {@link EffectiveHousingFactsPort} over housing's {@link EffectiveHousingHistory}
 * (FC-6). A field-for-field translation: housing decides segments, coverage and revisions, keyed by
 * room. It joins the caller's transaction and takes no lock. Housing cannot implement the port
 * itself without a module cycle, since Finance already reads {@code housing.contract}.
 */
@Component
public class EffectiveHousingFactsAdapter implements EffectiveHousingFactsPort {

  private final EffectiveHousingHistory history;

  public EffectiveHousingFactsAdapter(EffectiveHousingHistory history) {
    this.history = history;
  }

  // TRACE: US-S2-F15-004 AC-S2-F15-004-04 BR-RT-04 BR-RT-09 BR-RT-14
  @Override
  public HousingFactsBatch readFacts(
      Set<UUID> roomIds, Instant from, Instant toExclusive, Map<UUID, String> expectedRevisions) {
    RoomHistory answer = history.read(roomIds, from, toExclusive, expectedRevisions);
    var segments =
        answer.segments().stream()
            .map(s ->
                new RentSegment(
                    s.roomId(),
                    s.roomTypeId(),
                    s.from(),
                    s.toExclusive(),
                    BigInteger.valueOf(s.monthlyRentVnd()),
                    s.recordedAt(),
                    s.revision(),
                    "room_type_association:"
                        + s.associationId()
                        + ";room_type_rent_price:"
                        + s.rentPriceId()))
            .toList();
    Map<UUID, Coverage> coverage = new HashMap<>();
    answer
        .coverage()
        .forEach((room, c) -> {
          var reasons = EnumSet.noneOf(SourceProblem.class);
          c.problems().forEach(p -> reasons.add(SourceProblem.valueOf(p.name())));
          coverage.put(room, new Coverage(c.complete(), reasons, from, toExclusive));
        });
    return new HousingFactsBatch(segments, coverage, answer.revisions());
  }
}
