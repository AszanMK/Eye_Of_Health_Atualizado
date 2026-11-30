package com.eyeofhealth.backend.service;

import com.eyeofhealth.backend.dto.AnaliseResponseDTO;
import com.eyeofhealth.backend.dto.AvaliacaoRequestDTO;
import com.eyeofhealth.backend.dto.PythonAiResponseDTO;
import com.eyeofhealth.backend.model.Analise;
import com.eyeofhealth.backend.model.Paciente;
import com.eyeofhealth.backend.repository.AnaliseRepository;
import com.eyeofhealth.backend.repository.PacienteRepository;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;

@Service
public class AnaliseService {

    private final IntegracaoIaService ia;
    private final ArmazenamentoService armazenamento;
    private final AnaliseRepository analises;
    private final PacienteRepository pacientes;

    public AnaliseService(IntegracaoIaService ia, ArmazenamentoService armazenamento,
                          AnaliseRepository analises, PacienteRepository pacientes) {
        this.ia = ia;
        this.armazenamento = armazenamento;
        this.analises = analises;
        this.pacientes = pacientes;
    }

    public AnaliseResponseDTO criar(MultipartFile file, Long pacienteId, String login) {
        Paciente paciente = pacientes.findById(pacienteId).orElseThrow(() -> new ResponseStatusException(
                HttpStatus.NOT_FOUND, "Paciente com ID " + pacienteId + " não foi encontrado."));

        byte[] bytes = bytesDe(file);
        String extensao = ArmazenamentoService.detectarExtensao(bytes);
        if (extensao == null) {
            throw new ResponseStatusException(HttpStatus.UNSUPPORTED_MEDIA_TYPE, "Envie uma imagem JPEG ou PNG.");
        }

        // Primeiro a IA: se ela falhar, nada é gravado em disco nem no banco.
        PythonAiResponseDTO resposta = ia.diagnosticar(bytes, "lesao." + extensao);

        Analise a = new Analise();
        a.setPaciente(paciente);
        a.setRegistradoPor(login);
        a.setDiagnostico(resposta.getDiagnosticoPrincipal());
        a.setConfianca(resposta.getConfiancaPorcentagem());
        a.setBaixaConfianca(resposta.getBaixaConfianca());
        a.setModeloVersao(resposta.getModeloVersao());
        if (resposta.getDetalhamento() != null) {
            a.setProbabilidades(new HashMap<>(resposta.getDetalhamento()));
        }
        a.setArquivoImagem(armazenamento.salvarBytes(bytes, extensao));
        if (resposta.getGradcam() != null && !resposta.getGradcam().isBlank()) {
            a.setArquivoHeatmap(armazenamento.salvarDataUri(resposta.getGradcam()));
        }
        aplicarMedicao(a, resposta.getMedicao(), false);
        return AnaliseResponseDTO.de(analises.save(a));
    }

    /** Refaz a medição dentro da caixa marcada pelo enfermeiro. */
    public AnaliseResponseDTO remedir(Long id, List<Double> caixa) {
        if (caixa.get(2) <= caixa.get(0) || caixa.get(3) <= caixa.get(1)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Caixa inválida: x1 deve ser maior que x0 e y1 maior que y0.");
        }
        Analise a = obter(id);
        String nome = a.getArquivoImagem();
        if (nome == null) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "A imagem original desta análise não está disponível.");
        }
        PythonAiResponseDTO resposta = ia.medir(armazenamento.ler(nome), nome, caixa);
        aplicarMedicao(a, resposta.getMedicao(), true);
        return AnaliseResponseDTO.de(analises.save(a));
    }

    public AnaliseResponseDTO salvarAvaliacao(Long id, AvaliacaoRequestDTO d, String login) {
        Analise a = obter(id);
        a.setLarguraCm(d.larguraCm());
        a.setComprimentoCm(d.comprimentoCm());
        a.setProfundidadeCm(d.profundidadeCm());
        a.setCaracteristicas(d.caracteristicas() == null || d.caracteristicas().isBlank() ? null : d.caracteristicas().trim());
        a.setEstagioEnfermeiro(d.estagioEnfermeiro());
        a.setAvaliadoPor(login);
        a.setAvaliadoEm(LocalDateTime.now());
        return AnaliseResponseDTO.de(analises.save(a));
    }

    public AnaliseResponseDTO buscar(Long id) {
        return AnaliseResponseDTO.de(obter(id));
    }

    public List<AnaliseResponseDTO> listarRecentes() {
        return analises.findAll(PageRequest.of(0, 100, Sort.by(Sort.Direction.DESC, "criadoEm")))
                .stream().map(AnaliseResponseDTO::de).toList();
    }

    public List<AnaliseResponseDTO> listarDoPaciente(Long pacienteId) {
        if (!pacientes.existsById(pacienteId)) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Paciente não encontrado.");
        }
        return analises.findByPacienteIdOrderByCriadoEmDesc(pacienteId)
                .stream().map(AnaliseResponseDTO::de).toList();
    }

    /** Nome do arquivo em disco: qual = "imagem", "heatmap" ou "medicao". */
    public String nomeDoArquivo(Long id, String qual) {
        Analise a = obter(id);
        String nome = switch (qual) {
            case "imagem" -> a.getArquivoImagem();
            case "heatmap" -> a.getArquivoHeatmap();
            case "medicao" -> a.getArquivoMedicao();
            default -> null;
        };
        if (nome == null) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Arquivo não disponível para esta análise.");
        }
        return nome;
    }

    private void aplicarMedicao(Analise a, PythonAiResponseDTO.Medicao m, boolean manual) {
        if (m == null) {
            return;
        }
        a.setMedicaoStatus(m.getStatus());
        a.setMedicaoLarguraCm(m.getLarguraCm());
        a.setMedicaoComprimentoCm(m.getComprimentoCm());
        a.setMedicaoAreaCm2(m.getAreaCm2());
        a.setMedicaoMensagem(m.getMensagem());
        a.setMedicaoAvisos(m.getAvisos() == null || m.getAvisos().isEmpty() ? null : String.join("|", m.getAvisos()));
        a.setMedicaoManual(manual);

        String antigo = a.getArquivoMedicao();
        boolean temImagem = m.getImagem() != null && !m.getImagem().isBlank();
        a.setArquivoMedicao(temImagem ? armazenamento.salvarDataUri(m.getImagem()) : null);
        if (antigo != null) {
            armazenamento.apagar(antigo);
        }
    }

    private Analise obter(Long id) {
        return analises.findById(id).orElseThrow(() ->
                new ResponseStatusException(HttpStatus.NOT_FOUND, "Análise não encontrada."));
    }

    private byte[] bytesDe(MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Nenhuma imagem foi enviada.");
        }
        try {
            return file.getBytes();
        } catch (IOException e) {
            throw new UncheckedIOException("Falha ao ler o arquivo enviado", e);
        }
    }
}
