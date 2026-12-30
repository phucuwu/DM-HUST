// Prints the Argon2id hash of $DMS_LOAD_STUDENT_PASSWORD with the application's own hasher
// (PasswordHashingConfig.defaultHasher(), the OWASP-minimum parameters the application also
// starts with). Nothing is registered and no database is touched. See qa/seed/README.md.
//
// The password is read from the environment, never from the command line, so it does not land
// in the shell history or the process list.
import vn.edu.hust.dmhust.modules.identity.infrastructure.security.PasswordHashingConfig;

// Without the variable nothing is printed, and generate_seed.py refuses the empty file.
String loadPassword = System.getenv("DMS_LOAD_STUDENT_PASSWORD");
if (loadPassword == null || loadPassword.isBlank()) {
  System.err.println("Set DMS_LOAD_STUDENT_PASSWORD first.");
} else {
  System.out.println(PasswordHashingConfig.defaultHasher().hash(loadPassword));
}
/exit
