package vn.edu.hust.archfixture.modules.alpha.domain.repository.write;

import vn.edu.hust.archfixture.modules.alpha.domain.repository.read.AlphaReadProjection;

/** VIOLATION (issue #15): write repository depends on read projection package. */
public interface WriteRepoUsesReadProjection {
  void saveFrom(AlphaReadProjection projection);
}
