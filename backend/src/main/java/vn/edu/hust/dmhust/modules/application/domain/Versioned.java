package vn.edu.hust.dmhust.modules.application.domain;

/** A stored value with the version the caller must send back to change it. */
public record Versioned<T>(T value, long version) {}
