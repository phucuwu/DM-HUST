package vn.edu.hust.archfixture.modules.alpha.domain.repository.write;

import vn.edu.hust.archfixture.modules.alpha.application.UsesBetaApi;

/** VIOLATION (issue #15): write repository depends on {@code application}. */
public interface WriteRepoUsesApplication {
  void record(UsesBetaApi handler);
}
