package vn.edu.hust.dmhust.modules.accommodation.domain;

/**
 * Why a queued candidate does not qualify for a room (AC-S2-F14-001-02). The list is closed and the
 * server determines the reason ([DEC3] BA-12). When several apply, the first in this order is the
 * reason.
 */
public enum SkipReason {
  NOT_STUDYING,
  ACCOUNT_INACTIVE,
  OVERLAPPING_ASSIGNMENT,
  NO_CAPACITY_FOR_STAY
}
