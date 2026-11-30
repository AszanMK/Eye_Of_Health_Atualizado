package com.eyeofhealth.backend.controller;

import com.eyeofhealth.backend.dto.PacienteRequestDTO;
import com.eyeofhealth.backend.dto.PacienteResponseDTO;
import com.eyeofhealth.backend.model.Paciente;
import com.eyeofhealth.backend.repository.PacienteRepository;
import jakarta.validation.Valid;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;

@RestController
@RequestMapping("/api/pacientes")
public class PacienteController {

    private final PacienteRepository repository;

    public PacienteController(PacienteRepository repository) {
        this.repository = repository;
    }

    @PostMapping
    public ResponseEntity<PacienteResponseDTO> cadastrar(@RequestBody @Valid PacienteRequestDTO dados) {
        if (repository.existsByCpf(dados.cpf())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Já existe um paciente cadastrado com esse CPF.");
        }
        Paciente paciente = new Paciente();
        paciente.setNome(dados.nome().trim());
        paciente.setCpf(dados.cpf());
        paciente.setEmail(vazioParaNulo(dados.email()));
        paciente.setTelefone(vazioParaNulo(dados.telefone()));
        paciente.setDataNascimento(dados.dataNascimento());
        paciente.setNumeroProntuario(vazioParaNulo(dados.numeroProntuario()));
        return ResponseEntity.status(HttpStatus.CREATED).body(PacienteResponseDTO.de(repository.save(paciente)));
    }

    // Busca por nome ou número do prontuário (até 50 resultados, em ordem alfabética)
    @GetMapping
    public List<PacienteResponseDTO> listar(@RequestParam(required = false) String busca) {
        PageRequest pagina = PageRequest.of(0, 50, Sort.by("nome"));
        String termo = busca == null ? "" : busca.trim();
        Page<Paciente> resultado = termo.isEmpty()
                ? repository.findAll(pagina)
                : repository.findByNomeContainingIgnoreCaseOrNumeroProntuarioContainingIgnoreCase(termo, termo, pagina);
        return resultado.stream().map(PacienteResponseDTO::de).toList();
    }

    @GetMapping("/{id}")
    public PacienteResponseDTO buscarPorId(@PathVariable Long id) {
        return repository.findById(id)
                .map(PacienteResponseDTO::de)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Paciente não encontrado."));
    }

    private static String vazioParaNulo(String valor) {
        return valor == null || valor.isBlank() ? null : valor.trim();
    }
}
