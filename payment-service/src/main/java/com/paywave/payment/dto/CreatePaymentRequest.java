package com.paywave.payment.dto;

import com.paywave.payment.entity.BillType;
import jakarta.validation.constraints.*;

import java.math.BigDecimal;

public record CreatePaymentRequest(
        @NotBlank @Size(max = 100)
        String billerName,

        @NotNull
        BillType billType,

        @NotBlank @Pattern(regexp = "^[A-Za-z0-9-]{4,40}$", message = "4 to 40 letters, digits or dashes")
        String consumerNumber,

        @NotNull
        @DecimalMin(value = "1.00", message = "must be at least 1.00")
        @DecimalMax(value = "100000.00", message = "must be at most 100000.00")
        @Digits(integer = 6, fraction = 2)
        BigDecimal amount) {
}
