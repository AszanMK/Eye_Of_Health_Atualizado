package com.eyeofhealth.backend.controller;

import com.eyeofhealth.backend.dto.AnaliseResponseDTO;
import com.eyeofhealth.backend.dto.AvaliacaoRequestDTO;
import com.eyeofhealth.backend.dto.MedicaoRequestDTO;
import com.eyeofhealth.backend.service.AnaliseService;
import com.eyeofhealth.backend.service.ArmazenamentoService;
import jakarta.validation.Valid;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.time.Duration;
import java.util.List;

/** Todas as rotas daqui exigem token (veja SecurityConfigurations). */
@RestController
@RequestMapping("/api/analise")
public class AnaliseController {

    private final AnaliseService service;
    private final ArmazenamentoService armazenamento;

    public AnaliseController(AnaliseService service, ArmazenamentoService armazenamento) {
        this.service = service;
        this.armazenamento = armazenamento;
    }

    // Envia a foto, roda a IA e salva a análise ligada ao paciente e ao enfermeiro logado
    @PostMapping(value = "/imagem", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<AnaliseResponseDTO> analisar(@RequestParam("file") MultipartFile file,
                                                       @RequestParam("pacienteId") Long pacienteId,
                                                       Authentication autenticacao) {
        AnaliseResponseDTO criada = service.criar(file, pacienteId, autenticacao.getName());
        return ResponseEntity.status(HttpStatus.CREATED).body(criada);
    }

    @GetMapping
    public List<AnaliseResponseDTO> listarRecentes() {
        return service.listarRecentes();
    }

    @GetMapping("/paciente/{pacienteId}")
    public List<AnaliseResponseDTO> listarDoPaciente(@PathVariable Long pacienteId) {
        return service.listarDoPaciente(pacienteId);
    }

    @GetMapping("/{id}")
    public AnaliseResponseDTO buscar(@PathVariable Long id) {
        return service.buscar(id);
    }

    // O enfermeiro marcou a área da lesão: mede de novo dentro da caixa
    @PostMapping("/{id}/medicao")
    public AnaliseResponseDTO remedir(@PathVariable Long id, @RequestBody @Valid MedicaoRequestDTO dados) {
        return service.remedir(id, dados.caixa());
    }

    // Registro clínico do enfermeiro: estágio avaliado, medidas, profundidade e características
    @PutMapping("/{id}/avaliacao")
    public AnaliseResponseDTO salvarAvaliacao(@PathVariable Long id,
                                              @RequestBody @Valid AvaliacaoRequestDTO dados,
                                              Authentication autenticacao) {
        return service.salvarAvaliacao(id, dados, autenticacao.getName());
    }

    // Imagens: o front baixa com o token (não dá para usar <img src> direto, que não envia o cabeçalho)
    @GetMapping("/{id}/imagem")
    public ResponseEntity<byte[]> imagem(@PathVariable Long id) {
        return arquivo(service.nomeDoArquivo(id, "imagem"));
    }

    @GetMapping("/{id}/heatmap")
    public ResponseEntity<byte[]> heatmap(@PathVariable Long id) {
        return arquivo(service.nomeDoArquivo(id, "heatmap"));
    }

    @GetMapping("/{id}/medicao")
    public ResponseEntity<byte[]> imagemMedicao(@PathVariable Long id) {
        return arquivo(service.nomeDoArquivo(id, "medicao"));
    }

    private ResponseEntity<byte[]> arquivo(String nome) {
        return ResponseEntity.ok()
                .contentType(ArmazenamentoService.tipoPorNome(nome))
                .cacheControl(CacheControl.maxAge(Duration.ofHours(1)).cachePrivate())
                .body(armazenamento.ler(nome));
    }
}
