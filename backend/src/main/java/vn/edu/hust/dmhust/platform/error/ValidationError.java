package vn.edu.hust.dmhust.platform.error;

/** One invalid input field carried by a {@link DomainException}. */
public record ValidationError(String field, String code, String message) {}
