package vn.edu.hust.dmhust.modules.student.application.error;

public record ValidationError(String field, String code, String message) {}
