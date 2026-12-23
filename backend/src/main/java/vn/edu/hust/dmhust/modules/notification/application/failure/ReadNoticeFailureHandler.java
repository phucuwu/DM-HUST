package vn.edu.hust.dmhust.modules.notification.application.failure;

import java.util.ArrayList;
import java.util.List;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.edu.hust.dmhust.modules.notification.application.port.read.DeliveryReadRepository;
import vn.edu.hust.dmhust.modules.notification.application.port.read.FailureRow;
import vn.edu.hust.dmhust.modules.notification.domain.OwningTeam;

/**
 * Lists a team's failure queue (S2-F17 T127; http-api §4): {@code FAILED} deliveries, newest
 * failure first. An ACCOMMODATION listing keeps only the entries in the caller's scope, so its page
 * and totals count those entries alone.
 */
@Service
@Transactional(readOnly = true)
public class ReadNoticeFailureHandler {

  /** Rows read per query while filtering an ACCOMMODATION queue by scope. */
  static final int CHUNK = 200;

  private final DeliveryReadRepository deliveries;
  private final NoticeFailureAccess access;

  public ReadNoticeFailureHandler(DeliveryReadRepository deliveries, NoticeFailureAccess access) {
    this.deliveries = deliveries;
    this.access = access;
  }

  // TRACE: US-S2-F17-005 AC-S2-F17-005-02 AC-S2-F17-005-03
  public Page<FailureRow> failures(String team, int page, int size) {
    OwningTeam owning = access.team(team);
    access.require(owning);
    PageRequest request = PageRequest.of(page, size);
    if (owning == OwningTeam.FINANCE) {
      return new PageImpl<>(
          deliveries.failures(owning, request.getOffset(), size),
          request,
          deliveries.countFailures(owning));
    }
    List<FailureRow> visible = new ArrayList<>();
    long offset = 0;
    List<FailureRow> chunk;
    do {
      chunk = deliveries.failures(owning, offset, CHUNK);
      offset += chunk.size();
      for (FailureRow row : chunk) {
        if (access.inScope(row)) {
          visible.add(row);
        }
      }
    } while (chunk.size() == CHUNK);
    int from = (int) Math.min(request.getOffset(), visible.size());
    int to = Math.min(from + size, visible.size());
    return new PageImpl<>(visible.subList(from, to), request, visible.size());
  }
}
