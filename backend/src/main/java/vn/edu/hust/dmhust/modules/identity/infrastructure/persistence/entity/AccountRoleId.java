package vn.edu.hust.dmhust.modules.identity.infrastructure.persistence.entity;

import java.io.Serializable;
import java.util.UUID;
import vn.edu.hust.dmhust.modules.identity.domain.RoleCode;

/** Primary key of {@link AccountRoleEntity}: one row per account and role (BR-AUTH-51). */
public record AccountRoleId(UUID accountId, RoleCode roleCode) implements Serializable {}
