package vn.edu.hust.dmhust.modules.finance.application.port.read;

import vn.edu.hust.dmhust.modules.finance.domain.repository.write.ReceivingInstructionWriteRepository.Page;
import vn.edu.hust.dmhust.modules.finance.domain.repository.write.ReceivingInstructionWriteRepository.Sort;

public interface ReceivingInstructionReadRepository {
  Page history(int page, int size, Sort sort);
}
