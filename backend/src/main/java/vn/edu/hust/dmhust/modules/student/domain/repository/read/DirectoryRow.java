package vn.edu.hust.dmhust.modules.student.domain.repository.read;

import java.util.UUID;
import vn.edu.hust.dmhust.modules.student.domain.ProfileRow;

public record DirectoryRow(UUID accountId, String email, boolean active, ProfileRow profile) {}
