package vn.edu.hust.fixtures;

import org.springframework.boot.persistence.autoconfigure.EntityScan;
import org.springframework.context.annotation.ComponentScan;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.jpa.repository.config.EnableJpaRepositories;

/**
 * Registers the test-only HTTP fixtures. They live outside the application's packages, so only
 * tests that import this class see them; every other context (including the {@code local} and
 * default profiles) is unaffected.
 */
@Configuration
@ComponentScan(basePackages = "vn.edu.hust.fixtures")
@EntityScan(basePackages = {"vn.edu.hust.dmhust", "vn.edu.hust.fixtures"})
@EnableJpaRepositories(basePackages = {"vn.edu.hust.dmhust", "vn.edu.hust.fixtures"})
public class FixtureConfig {}
