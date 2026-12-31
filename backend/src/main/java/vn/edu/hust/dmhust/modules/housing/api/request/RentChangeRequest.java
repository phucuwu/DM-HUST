package vn.edu.hust.dmhust.modules.housing.api.request;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import java.math.BigDecimal;
import java.time.LocalDate;

@Schema(name = "RentChangeRequest")
public record RentChangeRequest(
    @NotNull @Positive @Digits(integer = 18, fraction = 0) BigDecimal monthlyRent,
    @Schema(description = "The nextEffectiveFrom that was shown.") @NotNull
        LocalDate effectiveFrom) {}
