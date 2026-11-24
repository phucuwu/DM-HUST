package vn.edu.hust.dmhust.modules.student.api;

import java.util.UUID;
import vn.edu.hust.dmhust.modules.student.application.account.command.ArchiveAccountHandler;

public record AccountStateChange(UUID accountId, String accountStatus, boolean changed) {
  public static AccountStateChange from(ArchiveAccountHandler.AccountStateChange result) {
    return new AccountStateChange(result.accountId(), result.accountStatus(), result.changed());
  }
}
