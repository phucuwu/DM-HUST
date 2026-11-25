package vn.edu.hust.schemafixture;

import org.springframework.boot.persistence.autoconfigure.EntityScan;
import org.springframework.context.annotation.Configuration;

/** Adds {@link MissingTableEntity} to the scanned entities, for SchemaValidationIT only. */
@Configuration
@EntityScan(basePackages = {"vn.edu.hust.dmhust", "vn.edu.hust.schemafixture"})
public class SchemaFixtureConfig {}
