package vn.edu.hust.dmhust.modules.finance.application.payment;

import org.springframework.stereotype.Service;
import vn.edu.hust.dmhust.modules.finance.application.authorization.FinanceActorGuard;
import vn.edu.hust.dmhust.modules.finance.application.port.read.ReceivingInstructionReadRepository;
import vn.edu.hust.dmhust.modules.finance.domain.repository.write.ReceivingInstructionWriteRepository.Page;
import vn.edu.hust.dmhust.modules.finance.domain.repository.write.ReceivingInstructionWriteRepository.Sort;
import vn.edu.hust.dmhust.modules.identity.contract.Operation;

@Service
public final class ReadReceivingInstructionsHandler {
  private final FinanceActorGuard actors;
  private final ReceivingInstructionReadRepository instructions;

  public ReadReceivingInstructionsHandler(
      FinanceActorGuard actors, ReceivingInstructionReadRepository instructions) {
    this.actors = actors;
    this.instructions = instructions;
  }

  // TRACE: US-S2-F16-002 AC-S2-F16-002-01 BR-AUTH-03 BR-AUTH-04
  public Page history(int page, int size, Sort sort) {
    actors.requireRead(Operation.FINANCE_PAYMENT_INSTRUCTIONS);
    return instructions.history(page, size, sort);
  }
}
