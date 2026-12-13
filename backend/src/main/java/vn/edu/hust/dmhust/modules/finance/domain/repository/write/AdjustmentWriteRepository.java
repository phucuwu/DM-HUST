package vn.edu.hust.dmhust.modules.finance.domain.repository.write;

import java.math.BigInteger;
import vn.edu.hust.dmhust.modules.finance.domain.ChargeAdjustment;

/** Caller holds all earlier source/student/invoice guards and the publication fence last. */
public interface AdjustmentWriteRepository {
  void insert(ChargeAdjustment adjustment, BigInteger expectedPostedCharges);
}
