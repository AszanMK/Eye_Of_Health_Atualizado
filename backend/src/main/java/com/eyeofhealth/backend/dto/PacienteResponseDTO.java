package com.eyeofhealth.backend.dto;

import com.eyeofhealth.backend.model.Paciente;

import java.time.LocalDate;

/** O CPF sai mascarado (LGPD): a API nunca devolve o número completo. */
public record PacienteResponseDTO(
        Long id,
        String nome,
        String cpfMascarado,
        String email,
        String telefone,
        LocalDate dataNascimento,
        String numeroProntuario) {

    public static PacienteResponseDTO de(Paciente p) {
        return new PacienteResponseDTO(p.getId(), p.getNome(), mascarar(p.getCpf()), p.getEmail(),
                p.getTelefone(), p.getDataNascimento(), p.getNumeroProntuario());
    }

    private static String mascarar(String cpf) {
        if (cpf == null || cpf.length() != 11) {
            return "***.***.***-**";
        }
        return "***." + cpf.substring(3, 6) + ".***-" + cpf.substring(9);
    }
}
