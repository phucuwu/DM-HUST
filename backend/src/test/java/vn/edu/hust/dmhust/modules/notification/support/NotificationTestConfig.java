package vn.edu.hust.dmhust.modules.notification.support;

import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import vn.edu.hust.dmhust.modules.notification.contract.AccommodationOutcomeFeed;
import vn.edu.hust.dmhust.modules.notification.contract.ApplicationOutcomeFeed;

/**
 * Test-scope doubles of B's and D's feeds (S2-F17 T010). Until B and D deliver, the cross-owner
 * checks of these contracts are NOT RUN.
 */
@TestConfiguration
public class NotificationTestConfig {

  /** B's 2.04 outcomes. */
  public static final FakeOutcomeFeed APPLICATIONS = new FakeOutcomeFeed();

  /** D's 2.05 outcomes. */
  public static final FakeOutcomeFeed RESIDENCY = new FakeOutcomeFeed();

  @Bean
  ApplicationOutcomeFeed fakeApplicationOutcomeFeed() {
    return APPLICATIONS::readAfter;
  }

  @Bean
  AccommodationOutcomeFeed fakeAccommodationOutcomeFeed() {
    return RESIDENCY::readAfter;
  }
}
