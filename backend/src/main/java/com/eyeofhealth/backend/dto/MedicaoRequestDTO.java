package com.eyeofhealth.backend.dto;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.List;

/** Caixa marcada pelo enfermeiro sobre a lesão: [x0, y0, x1, y1], valores entre 0 e 1. */
public record MedicaoRequestDTO(
        @NotNull(message = "Informe a caixa da lesão.")
        @Size(min = 4, max = 4, message = "A caixa deve ter 4 valores: x0, y0, x1, y1.")
        List<@NotNull @DecimalMin("0.0") @DecimalMax("1.0") Double> caixa) {
}
