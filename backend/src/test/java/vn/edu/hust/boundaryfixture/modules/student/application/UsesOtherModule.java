package vn.edu.hust.boundaryfixture.modules.student.application;

import vn.edu.hust.boundaryfixture.modules.accommodation.AccommodationInternal;

/** Deliberately wrong: a student class using another module directly (S1-F03 T007). */
public class UsesOtherModule {
  public String room() {
    return new AccommodationInternal().room();
  }
}
