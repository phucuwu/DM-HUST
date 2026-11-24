package vn.edu.hust.dmhust.modules.identity.application.error;

public record ValidationError(String field, String code, String message) {}
