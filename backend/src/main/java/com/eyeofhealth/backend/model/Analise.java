package com.eyeofhealth.backend.model;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.Map;

@Entity
@Table(name = "tb_analises")
@Getter
@Setter
public class Analise {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    // Chave estrangeira de verdade (antes era só um número solto)
    @ManyToOne(optional = false)
    @JoinColumn(name = "paciente_id")
    private Paciente paciente;

    @Column(name = "criado_em")
    private LocalDateTime criadoEm;

    @Column(name = "registrado_por")
    private String registradoPor;

    // ---- Sugestão do modelo ----
    @Column(name = "diagnostico_ia")
    private String diagnostico;

    @Column(name = "confianca_ia")
    private Double confianca;

    @Column(name = "baixa_confianca")
    private Boolean baixaConfianca;

    @Column(name = "modelo_versao")
    private String modeloVersao;

    // Probabilidade (em %) de cada classe, não só da vencedora
    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "analise_probabilidades", joinColumns = @JoinColumn(name = "analise_id"))
    @MapKeyColumn(name = "classe")
    @Column(name = "probabilidade")
    private Map<String, Double> probabilidades = new HashMap<>();

    // ---- Arquivos: só o NOME fica no banco; a pasta vem de app.uploads.dir ----
    @Column(name = "arquivo_imagem")
    private String arquivoImagem;

    @Column(name = "arquivo_heatmap")
    private String arquivoHeatmap;

    @Column(name = "arquivo_medicao")
    private String arquivoMedicao;

    // ---- Medição automática (estimativa pela foto, com marcador de escala) ----
    @Column(name = "medicao_status")
    private String medicaoStatus;

    @Column(name = "medicao_largura_cm")
    private Double medicaoLarguraCm;

    @Column(name = "medicao_comprimento_cm")
    private Double medicaoComprimentoCm;

    @Column(name = "medicao_area_cm2")
    private Double medicaoAreaCm2;

    @Column(name = "medicao_mensagem", length = 500)
    private String medicaoMensagem;

    @Column(name = "medicao_avisos", length = 1000)
    private String medicaoAvisos; // avisos separados por "|"

    @Column(name = "medicao_manual")
    private Boolean medicaoManual; // true se o enfermeiro marcou a área da lesão

    // ---- Avaliação do enfermeiro (Human-in-the-Loop) ----
    @Column(name = "largura_cm")
    private Double larguraCm;

    @Column(name = "comprimento_cm")
    private Double comprimentoCm;

    @Column(name = "profundidade_cm") // só o profissional informa: foto 2D não mede profundidade
    private Double profundidadeCm;

    @Column(name = "caracteristicas", columnDefinition = "TEXT")
    private String caracteristicas;

    @Column(name = "estagio_enfermeiro")
    private String estagioEnfermeiro;

    @Column(name = "avaliado_por")
    private String avaliadoPor;

    @Column(name = "avaliado_em")
    private LocalDateTime avaliadoEm;

    @PrePersist
    void antesDeSalvar() {
        if (criadoEm == null) {
            criadoEm = LocalDateTime.now();
        }
    }
}
