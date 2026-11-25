package vn.edu.hust.dmhust.modules.identity.domain;

/** What the per-request session check learns about the session's account. */
public record SessionAccount(String classification, boolean mustChangePassword) {}
