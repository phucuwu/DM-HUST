package vn.edu.hust.dmhust.modules.housing.api.request;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import java.math.BigDecimal;

@Schema(name = "CapacityRevisionRequest")
public record CapacityRevisionRequest(
    @NotNull @Positive @Digits(integer = 9, fraction = 0) BigDecimal bedCapacity) {}
