package vn.edu.hust.archfixture.modules.alpha.domain;

import java.time.LocalDate;

/** Allowed: a domain class using only the JDK. */
public record PureDomain(String name, LocalDate since) {}
