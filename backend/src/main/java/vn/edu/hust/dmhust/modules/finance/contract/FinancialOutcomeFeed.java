package vn.edu.hust.dmhust.modules.finance.contract;

/** Read-only Finance v1 feed for trusted A consumer code after its own purpose authorization. */
public interface FinancialOutcomeFeed {
  OutcomePage readAfter(long position, int limit);
}
