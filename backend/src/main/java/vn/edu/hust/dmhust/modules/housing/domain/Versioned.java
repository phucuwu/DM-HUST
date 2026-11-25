package vn.edu.hust.dmhust.modules.housing.domain;

/** A domain aggregate paired with its optimistic-locking version. */
public record Versioned<T>(T value, long version) {}
