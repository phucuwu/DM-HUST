package vn.edu.hust.dmhust.modules.application.application.appeal;

import java.util.List;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.edu.hust.dmhust.modules.application.application.ApplicationActor;
import vn.edu.hust.dmhust.modules.application.application.port.read.AppealFileReadRepository;
import vn.edu.hust.dmhust.modules.application.application.port.read.AppealFileReadRepository.Content;
import vn.edu.hust.dmhust.modules.application.application.port.read.AppealFileRow;
import vn.edu.hust.dmhust.modules.application.application.port.read.StaffApplicationReadRepository;
import vn.edu.hust.dmhust.modules.application.domain.ApplicationError;
import vn.edu.hust.dmhust.modules.identity.contract.Operation;

/** Staff reads of the files a student sent with an appeal (008-02). */
@Service
@Transactional(readOnly = true)
public class ReadAppealFileHandler {

  private final ApplicationActor actor;
  private final StaffApplicationReadRepository appeals;
  private final AppealFileReadRepository files;

  public ReadAppealFileHandler(
      ApplicationActor actor,
      StaffApplicationReadRepository appeals,
      AppealFileReadRepository files) {
    this.actor = actor;
    this.appeals = appeals;
    this.files = files;
  }

  // TRACE: US-S2-F13-008 AC-S2-F13-008-02
  public List<AppealFileRow> files(UUID appealId) {
    actor.require(Operation.ACCOMMODATION_APPEAL_REVIEW);
    appeals.appeal(appealId).orElseThrow(ApplicationError::notFound);
    return files.files(appealId);
  }

  /** One file of the appeal; any other id answers as a missing one. */
  // TRACE: US-S2-F13-008 AC-S2-F13-008-02
  public Content content(UUID appealId, UUID fileId) {
    actor.require(Operation.ACCOMMODATION_APPEAL_REVIEW);
    return files.content(appealId, fileId).orElseThrow(ApplicationError::notFound);
  }
}
