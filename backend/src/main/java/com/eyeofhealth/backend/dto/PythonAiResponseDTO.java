package com.eyeofhealth.backend.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.Getter;
import lombok.Setter;

import java.util.List;
import java.util.Map;

/** Resposta da API Python (FastAPI). Os nomes dos campos seguem o JSON de lá. */
@Getter
@Setter
@JsonIgnoreProperties(ignoreUnknown = true)
public class PythonAiResponseDTO {

    @JsonProperty("diagnostico_principal")
    private String diagnosticoPrincipal;

    @JsonProperty("confianca_porcentagem")
    private Double confiancaPorcentagem;

    @JsonProperty("baixa_confianca")
    private Boolean baixaConfianca;

    @JsonProperty("detalhamento")
    private Map<String, Double> detalhamento;

    @JsonProperty("gradcam")
    private String gradcam; // imagem em data URI (base64)

    @JsonProperty("modelo_versao")
    private String modeloVersao;

    @JsonProperty("medicao")
    private Medicao medicao;

    @Getter
    @Setter
    @JsonIgnoreProperties(ignoreUnknown = true)
    public static class Medicao {
        private String status; // ok | sem_marcador | lesao_nao_segmentada | caixa_invalida

        @JsonProperty("largura_cm")
        private Double larguraCm;

        @JsonProperty("comprimento_cm")
        private Double comprimentoCm;

        @JsonProperty("area_cm2")
        private Double areaCm2;

        @JsonProperty("px_por_cm")
        private Double pxPorCm;

        private List<String> avisos;
        private String mensagem;

        @JsonProperty("caixa_manual")
        private Boolean caixaManual;

        private String imagem; // imagem anotada em data URI
    }
}
