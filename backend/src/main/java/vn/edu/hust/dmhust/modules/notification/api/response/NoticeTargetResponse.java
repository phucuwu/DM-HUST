package vn.edu.hust.dmhust.modules.notification.api.response;

import io.swagger.v3.oas.annotations.media.Schema;
import vn.edu.hust.dmhust.modules.notification.application.notice.NoticeTarget;

/** Where an opened notice points; read the record through its owner's endpoint. */
@Schema(name = "NoticeTarget")
public record NoticeTargetResponse(String recordType, String recordRef) {

  public static NoticeTargetResponse from(NoticeTarget target) {
    return new NoticeTargetResponse(target.recordType(), target.recordRef());
  }
}
