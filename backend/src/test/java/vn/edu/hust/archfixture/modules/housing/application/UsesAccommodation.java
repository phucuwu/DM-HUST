package vn.edu.hust.archfixture.modules.housing.application;

import vn.edu.hust.archfixture.modules.accommodation.contract.ReservationLookup;

/**
 * Fixture: housing calling accommodation directly. The rule "housing never depends on
 * accommodation" must reject it (S1-F04 research R1): housing asks through its own SPI instead.
 */
public class UsesAccommodation {

  public boolean blocked(ReservationLookup lookup) {
    return lookup.blocked();
  }
}
