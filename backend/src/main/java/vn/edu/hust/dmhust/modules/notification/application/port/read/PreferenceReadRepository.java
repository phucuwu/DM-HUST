package vn.edu.hust.dmhust.modules.notification.application.port.read;

import java.util.Optional;
import java.util.UUID;

/** Reads of a student's business-email preference. */
public interface PreferenceReadRepository {

  /** The stored choice; empty when the student never chose, which means enabled. */
  Optional<Boolean> emailsEnabled(UUID accountId);
}
