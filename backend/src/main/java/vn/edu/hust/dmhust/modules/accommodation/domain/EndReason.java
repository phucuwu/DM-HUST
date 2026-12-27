package vn.edu.hust.dmhust.modules.accommodation.domain;

/** Why a CHECKED_OUT assignment ended: the resident left, moved, or went on to the next stay. */
public enum EndReason {
  DEPARTURE,
  TRANSFER,
  CONTINUATION
}
