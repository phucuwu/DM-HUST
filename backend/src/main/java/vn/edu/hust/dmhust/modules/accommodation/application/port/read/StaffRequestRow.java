package vn.edu.hust.dmhust.modules.accommodation.application.port.read;

import java.time.LocalDate;
import java.util.UUID;
import vn.edu.hust.dmhust.modules.accommodation.domain.CancellationRequest;

/** A cancellation request with the facts of its assignment that staff decide on. */
public record StaffRequestRow(
    CancellationRequest request,
    UUID roomId,
    UUID studentAccountId,
    LocalDate startDate,
    LocalDate expectedEndDate) {}
