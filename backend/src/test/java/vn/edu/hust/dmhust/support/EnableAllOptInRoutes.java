package vn.edu.hust.dmhust.support;

import java.lang.annotation.ElementType;
import java.lang.annotation.Inherited;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;
import org.springframework.test.context.TestPropertySource;

/**
 * Switches on every route that a property keeps off by default (the S2-F15 Finance controllers), so
 * a test sees every operation the backend implements (S3-F21, AC-S3-F21-001-01 and 002-01).
 */
@Target(ElementType.TYPE)
@Retention(RetentionPolicy.RUNTIME)
@Inherited
@TestPropertySource(
    properties = {
      "dms.finance.reference-api.enabled=true",
      "dms.finance.adjustment-read-api.enabled=true",
      "dms.finance.result-read-api.enabled=true",
      "dms.finance.evidence-api.enabled=true",
      "dms.finance.assignment-api.enabled=true",
      "dms.finance.meter-read-api.enabled=true",
      "dms.finance.import-read-api.enabled=true",
      "dms.finance.meter-replacement-api.enabled=true",
      "dms.finance.reading-read-api.enabled=true",
      "dms.finance.tariff-read-api.enabled=true",
      "dms.finance.reading-correction-api.enabled=true",
      "dms.finance.adjustment-write-api.enabled=true",
      "dms.finance.result-reopen-api.enabled=true"
    })
public @interface EnableAllOptInRoutes {}
