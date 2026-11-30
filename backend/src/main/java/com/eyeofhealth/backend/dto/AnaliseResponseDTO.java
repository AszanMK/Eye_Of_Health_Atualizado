package com.eyeofhealth.backend.dto;

import com.eyeofhealth.backend.model.Analise;
import com.eyeofhealth.backend.model.Paciente;

import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * O que a API devolve de uma análise. Não expõe caminhos de arquivo do servidor:
 * as imagens são baixadas pelas URLs, que exigem token.
 */
public record AnaliseResponseDTO(
        Long id,
        PacienteResumo paciente,
        LocalDateTime criadoEm,
        String registradoPor,
        String diagnostico,
        Double confianca,
        Boolean baixaConfianca,
        Map<String, Double> probabilidades,
        String modeloVersao,
        String urlImagem,
        String urlHeatmap,
        Medicao medicao,
        Avaliacao avaliacao) {

    public record PacienteResumo(Long id, String nome, String numeroProntuario) {}

    public record Medicao(String status, Double larguraCm, Double comprimentoCm, Double areaCm2,
                          List<String> avisos, String mensagem, String urlImagem, Boolean manual) {}

    public record Avaliacao(Double larguraCm, Double comprimentoCm, Double profundidadeCm,
                            String caracteristicas, String estagioEnfermeiro,
                            String avaliadoPor, LocalDateTime avaliadoEm) {}

    public static AnaliseResponseDTO de(Analise a) {
        String base = "/api/analise/" + a.getId();
        Paciente p = a.getPaciente();
        List<String> avisos = (a.getMedicaoAvisos() == null || a.getMedicaoAvisos().isBlank())
                ? List.of()
                : Arrays.asList(a.getMedicaoAvisos().split("\\|"));

        return new AnaliseResponseDTO(
                a.getId(),
                p == null ? null : new PacienteResumo(p.getId(), p.getNome(), p.getNumeroProntuario()),
                a.getCriadoEm(),
                a.getRegistradoPor(),
                a.getDiagnostico(),
                a.getConfianca(),
                a.getBaixaConfianca(),
                new HashMap<>(a.getProbabilidades()),
                a.getModeloVersao(),
                url(base, "imagem", a.getArquivoImagem()),
                url(base, "heatmap", a.getArquivoHeatmap()),
                new Medicao(a.getMedicaoStatus(), a.getMedicaoLarguraCm(), a.getMedicaoComprimentoCm(),
                        a.getMedicaoAreaCm2(), avisos, a.getMedicaoMensagem(),
                        url(base, "medicao", a.getArquivoMedicao()), a.getMedicaoManual()),
                new Avaliacao(a.getLarguraCm(), a.getComprimentoCm(), a.getProfundidadeCm(),
                        a.getCaracteristicas(), a.getEstagioEnfermeiro(), a.getAvaliadoPor(), a.getAvaliadoEm()));
    }

    // O parâmetro ?v=<nome do arquivo> muda quando a imagem muda, para o front não usar uma versão antiga.
    private static String url(String base, String tipo, String arquivo) {
        return arquivo == null ? null : base + "/" + tipo + "?v=" + arquivo;
    }
}
