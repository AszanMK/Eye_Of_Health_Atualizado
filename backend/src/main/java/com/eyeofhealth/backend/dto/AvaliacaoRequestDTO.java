package com.eyeofhealth.backend.dto;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/** Registro do enfermeiro. Todos os campos são opcionais; o profundidade é sempre informada por ele. */
public record AvaliacaoRequestDTO(
        @DecimalMin(value = "0.0", message = "A largura não pode ser negativa.")
        @DecimalMax(value = "100.0", message = "A largura deve ser de até 100 cm.")
        Double larguraCm,

        @DecimalMin(value = "0.0", message = "O comprimento não pode ser negativo.")
        @DecimalMax(value = "100.0", message = "O comprimento deve ser de até 100 cm.")
        Double comprimentoCm,

        @DecimalMin(value = "0.0", message = "A profundidade não pode ser negativa.")
        @DecimalMax(value = "50.0", message = "A profundidade deve ser de até 50 cm.")
        Double profundidadeCm,

        @Size(max = 2000, message = "As características devem ter no máximo 2000 caracteres.")
        String caracteristicas,

        // O enfermeiro pode escolher categorias que o modelo não conhece (Estágio 1, LTP, outra condição)
        @Pattern(regexp = "Estagio_[1-4]|Inclassificavel|LTP|Outro", message = "Estágio inválido.")
        String estagioEnfermeiro) {
}
