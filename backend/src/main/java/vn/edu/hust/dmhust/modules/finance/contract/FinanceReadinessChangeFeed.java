package vn.edu.hust.dmhust.modules.finance.contract;

/** Read-only Finance v1 feed for trusted D consumer code after its own purpose authorization. */
public interface FinanceReadinessChangeFeed {
  ReadinessPage readAfter(long position, int limit);
}
