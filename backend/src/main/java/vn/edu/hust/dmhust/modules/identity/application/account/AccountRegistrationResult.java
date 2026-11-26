package vn.edu.hust.dmhust.modules.identity.application.account;

import java.util.UUID;
import vn.edu.hust.dmhust.modules.identity.domain.Classification;

/** The created student account returned by registration. */
public record AccountRegistrationResult(
    UUID accountId, String email, Classification classification) {}
