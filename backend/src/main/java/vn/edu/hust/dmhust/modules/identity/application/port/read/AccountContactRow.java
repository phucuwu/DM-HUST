package vn.edu.hust.dmhust.modules.identity.application.port.read;

/** Non-secret contact columns of an account for {@code GET /api/me}. */
public record AccountContactRow(String loginEmail, String fullName) {}
