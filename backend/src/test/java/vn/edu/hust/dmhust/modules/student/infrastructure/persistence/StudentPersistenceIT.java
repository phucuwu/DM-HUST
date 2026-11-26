package vn.edu.hust.dmhust.modules.student.infrastructure.persistence;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import vn.edu.hust.dmhust.modules.identity.infrastructure.persistence.entity.UserAccountEntity;
import vn.edu.hust.dmhust.modules.identity.infrastructure.persistence.write.UserAccountJpaRepository;
import vn.edu.hust.dmhust.modules.student.application.port.read.StudentProfileReadRepository;
import vn.edu.hust.dmhust.modules.student.domain.ProfileInput;
import vn.edu.hust.dmhust.modules.student.domain.ProfileStatus;
import vn.edu.hust.dmhust.modules.student.domain.repository.write.StudentProfileWriteRepository;
import vn.edu.hust.dmhust.support.PostgresIT;

class StudentPersistenceIT extends PostgresIT {
  @Autowired StudentProfileWriteRepository writeProfiles;
  @Autowired StudentProfileReadRepository readProfiles;
  @Autowired UserAccountJpaRepository accounts;

  @Test
  void aStudentProfileRoundTripsWithItsVersion() {
    UUID account = UUID.randomUUID();
    Instant now = Instant.parse("2026-11-21T08:00:00Z");
    accounts.save(
        UserAccountEntity.newStudent(account, account + "@example.test", "{argon2}x", now));
    ProfileInput input =
        new ProfileInput(
            "2026" + account.toString().substring(0, 8),
            "Nguyen Van A",
            null,
            null,
            null,
            null,
            null);
    writeProfiles.insertPending(account, input, "nguyen van a", now);

    var found = readProfiles.find(account).orElseThrow();
    assertThat(found.fields()).isEqualTo(input);
    assertThat(found.status()).isEqualTo(ProfileStatus.PENDING);
    assertThat(found.submittedAt().truncatedTo(ChronoUnit.SECONDS)).isEqualTo(now);
    assertThat(found.version()).isZero();
  }
}
