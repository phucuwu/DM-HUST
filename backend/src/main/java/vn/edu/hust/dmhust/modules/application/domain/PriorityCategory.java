package vn.edu.hust.dmhust.modules.application.domain;

/** The priority categories of APP-Q02; an intake names the qualifying documents of each. */
public enum PriorityCategory {
  DISABILITY("disability"),
  FINANCIAL_HARDSHIP("hardship");

  private final String slotPrefix;

  PriorityCategory(String slotPrefix) {
    this.slotPrefix = slotPrefix;
  }

  /** Whether a profile file in {@code slot} supports this category (analysis S7-H1). */
  public boolean supportedBy(String slot) {
    return slot.startsWith(slotPrefix);
  }
}
