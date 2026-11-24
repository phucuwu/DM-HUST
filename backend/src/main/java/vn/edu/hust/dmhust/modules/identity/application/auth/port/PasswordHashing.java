package vn.edu.hust.dmhust.modules.identity.application.auth.port;

public interface PasswordHashing {
  String hash(String password);

  boolean matches(String password, String hash);

  boolean matchesDummy(String password);
}
