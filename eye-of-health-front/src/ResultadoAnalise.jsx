import { useEffect, useState } from 'react';
import api, { mensagemDeErro } from './services/api';
import ImagemAutenticada from './ImagemAutenticada';
import SelecaoCaixa from './SelecaoCaixa';
import Laudo from './Laudo';
import { CLASSES_MODELO, ESTAGIOS, classeBadge, formatarDataHora, formatarNumero, nomeEstagio } from './constantes';

const arredondar = (v) => (v == null ? '' : Math.round(v * 10) / 10);

// "3,5" ou "3.5" -> 3.5; vazio -> null; texto inválido -> NaN
const paraNumero = (v) => {
  if (v === '' || v == null) return null;
  const n = parseFloat(String(v).replace(',', '.'));
  return Number.isFinite(n) ? n : NaN;
};

// Valores iniciais do formulário: o que o enfermeiro já salvou ou, se não houver, a medição automática
function formularioDe(analise) {
  const av = analise.avaliacao ?? {};
  const med = analise.medicao ?? {};
  const auto = med.status === 'ok';
  return {
    estagio: av.estagioEnfermeiro ?? '',
    largura: av.larguraCm ?? (auto ? arredondar(med.larguraCm) : ''),
    comprimento: av.comprimentoCm ?? (auto ? arredondar(med.comprimentoCm) : ''),
    profundidade: av.profundidadeCm ?? '',
    caracteristicas: av.caracteristicas ?? '',
  };
}

export default function ResultadoAnalise({ analise, onAtualizar }) {
  const [form, setForm] = useState(() => formularioDe(analise));
  const [ajustando, setAjustando] = useState(false);
  const [caixa, setCaixa] = useState(null);
  const [medindo, setMedindo] = useState(false);
  const [salvando, setSalvando] = useState(false);
  const [aviso, setAviso] = useState(null); // { tipo: 'success' | 'danger', texto }

  useEffect(() => {
    setForm(formularioDe(analise));
    setAjustando(false);
    setCaixa(null);
    setAviso(null);
  }, [analise.id]); // eslint-disable-line react-hooks/exhaustive-deps

  const mudar = (campo) => (e) => setForm((f) => ({ ...f, [campo]: e.target.value }));
  const med = analise.medicao ?? {};
  const medicaoOk = med.status === 'ok';

  const remedir = async () => {
    if (!caixa) return;
    setMedindo(true);
    setAviso(null);
    try {
      const r = await api.post(`/api/analise/${analise.id}/medicao`, { caixa });
      onAtualizar(r.data);
      if (r.data.medicao?.status === 'ok') {
        setForm((f) => ({
          ...f,
          largura: arredondar(r.data.medicao.larguraCm),
          comprimento: arredondar(r.data.medicao.comprimentoCm),
        }));
        setAjustando(false);
        setCaixa(null);
      }
    } catch (e) {
      setAviso({ tipo: 'danger', texto: mensagemDeErro(e) });
    } finally {
      setMedindo(false);
    }
  };

  const salvar = async () => {
    const dados = {
      larguraCm: paraNumero(form.largura),
      comprimentoCm: paraNumero(form.comprimento),
      profundidadeCm: paraNumero(form.profundidade),
      caracteristicas: form.caracteristicas.trim() || null,
      estagioEnfermeiro: form.estagio || null,
    };
    if ([dados.larguraCm, dados.comprimentoCm, dados.profundidadeCm].some(Number.isNaN)) {
      setAviso({ tipo: 'danger', texto: 'Use apenas números nas medidas (ex.: 3,5).' });
      return;
    }
    setSalvando(true);
    setAviso(null);
    try {
      const r = await api.put(`/api/analise/${analise.id}/avaliacao`, dados);
      onAtualizar(r.data);
      setAviso({ tipo: 'success', texto: 'Avaliação salva.' });
    } catch (e) {
      setAviso({ tipo: 'danger', texto: mensagemDeErro(e) });
    } finally {
      setSalvando(false);
    }
  };

  return (
    <section className="resultado-comprido" aria-live="polite">
      <h3>Resultado da análise</h3>
      <p className="text-center text-muted small">
        {analise.paciente?.nome} | {formatarDataHora(analise.criadoEm)} | registrada por {analise.registradoPor}
      </p>

      {/* ============ Sugestão da IA ============ */}
      <div className="bloco-resultado">
        <h4>Sugestão do modelo de IA</h4>
        <div className="diagnostico-header">
          <span className={classeBadge(analise.diagnostico)}>{nomeEstagio(analise.diagnostico)}</span>
          <span>Pontuação do modelo: <strong>{formatarNumero(analise.confianca)}%</strong>
            <span className="text-muted small"> (softmax, não calibrada)</span></span>
        </div>

        {analise.baixaConfianca && (
          <div className="alert alert-warning py-2" role="alert">
            <strong>Baixa confiança.</strong> O modelo está incerto sobre esta imagem. Dê mais peso à sua avaliação.
          </div>
        )}
        <p className="small text-muted">
          O modelo só reconhece Estágios 2, 3, 4 e Não Classificável. Estágio 1, lesão tissular profunda e outras
          condições (como dermatite associada à umidade) não são identificados e podem receber uma dessas classes.
        </p>

        <div className="resultado-detalhes-grid">
          <div>
            <h5 className="h6">Pontuação por classe</h5>
            {CLASSES_MODELO.map((classe) => {
              const valor = analise.probabilidades?.[classe] ?? 0;
              return (
                <div key={classe} className="mb-2">
                  <span className="estagio-label">{nomeEstagio(classe)}: {formatarNumero(valor)}%</span>
                  <div className="barra-fundo" role="img" aria-label={`${nomeEstagio(classe)}: ${valor}%`}>
                    <div className="barra-preenchimento" style={{ width: `${valor}%` }} />
                  </div>
                </div>
              );
            })}
          </div>
          {analise.urlHeatmap && (
            <div className="gradcam-container">
              <h5 className="h6">Foco da IA (mapa de calor)</h5>
              <ImagemAutenticada url={analise.urlHeatmap} alt="Mapa de calor Grad-CAM" className="imagem-gradcam" />
              <p className="small text-muted mt-2 mb-0">
                Mostra onde o modelo "olhou", não prova que a região é clinicamente relevante.
              </p>
            </div>
          )}
        </div>
      </div>

      {/* ============ Medição pela foto ============ */}
      <div className="bloco-resultado">
        <h4>Medição pela foto</h4>
        {medicaoOk ? (
          <div className="row g-3 align-items-start">
            <div className="col-md-6">
              <ImagemAutenticada url={med.urlImagem} alt="Foto com o contorno e as medidas da lesão" className="img-fluid rounded" />
            </div>
            <div className="col-md-6">
              <table className="table table-sm mb-2">
                <tbody>
                  <tr><th scope="row">Comprimento (maior diâmetro)</th><td>{formatarNumero(med.comprimentoCm)} cm</td></tr>
                  <tr><th scope="row">Largura (perpendicular)</th><td>{formatarNumero(med.larguraCm)} cm</td></tr>
                  <tr><th scope="row">Área</th><td>{formatarNumero(med.areaCm2)} cm²</td></tr>
                </tbody>
              </table>
              <p className="small text-muted mb-1">
                Estimativa pela foto com o marcador de escala{med.manual ? ' (área marcada por você)' : ''}. Confira o
                contorno verde: vermelho = comprimento, azul = largura. Ajuste os valores abaixo se necessário.
              </p>
            </div>
          </div>
        ) : (
          <div className="alert alert-secondary py-2" role="status">
            {med.mensagem || 'A medição automática não foi feita.'} Você pode informar as medidas manualmente abaixo.
          </div>
        )}

        {(med.avisos ?? []).map((texto) => (
          <div key={texto} className="alert alert-warning py-2 small" role="alert">{texto}</div>
        ))}
        <p className="small text-muted">
          A <strong>profundidade não é medida pela foto</strong>: meça no leito da lesão e registre abaixo.
        </p>

        {!ajustando ? (
          <button type="button" className="btn btn-outline-primary btn-sm no-print" onClick={() => setAjustando(true)}>
            {medicaoOk ? 'Ajustar a área da lesão' : 'Marcar a área da lesão para medir'}
          </button>
        ) : (
          <div className="no-print">
            <p className="small mb-2">
              Arraste sobre a foto para desenhar uma caixa em volta da lesão (sem incluir o marcador) e clique em
              "Medir de novo".
            </p>
            <SelecaoCaixa ativo={ajustando} onSelecionar={setCaixa}>
              <ImagemAutenticada url={analise.urlImagem} alt="Foto original para marcar a lesão" className="img-fluid selecao-imagem" />
            </SelecaoCaixa>
            <div className="mt-2 d-flex gap-2">
              <button type="button" className="btn btn-primary btn-sm" onClick={remedir} disabled={!caixa || medindo}>
                {medindo ? 'Medindo…' : 'Medir de novo'}
              </button>
              <button type="button" className="btn btn-outline-secondary btn-sm" onClick={() => { setAjustando(false); setCaixa(null); }}>
                Cancelar
              </button>
            </div>
          </div>
        )}
      </div>

      {/* ============ Registro do enfermeiro (não sai no PDF como formulário) ============ */}
      <div className="bloco-resultado campos-preenchimento-enfermeiro no-print">
        <h4>Avaliação do enfermeiro</h4>
        <p className="small text-muted">
          Este registro prevalece sobre a sugestão da IA. Você pode escolher categorias que o modelo não conhece.
        </p>
        <div className="row g-3">
          <div className="col-12">
            <label htmlFor="estagio" className="form-label">Estágio avaliado</label>
            <select id="estagio" className="form-select" value={form.estagio} onChange={mudar('estagio')}>
              <option value="">Selecione…</option>
              {Object.entries(ESTAGIOS).map(([chave, nome]) => <option key={chave} value={chave}>{nome}</option>)}
            </select>
          </div>
          <div className="col-md-4">
            <label htmlFor="comprimento" className="form-label">Comprimento (cm)</label>
            <input id="comprimento" className="form-control" inputMode="decimal" value={form.comprimento} onChange={mudar('comprimento')} />
          </div>
          <div className="col-md-4">
            <label htmlFor="largura" className="form-label">Largura (cm)</label>
            <input id="largura" className="form-control" inputMode="decimal" value={form.largura} onChange={mudar('largura')} />
          </div>
          <div className="col-md-4">
            <label htmlFor="profundidade" className="form-label">Profundidade (cm)</label>
            <input id="profundidade" className="form-control" inputMode="decimal" value={form.profundidade} onChange={mudar('profundidade')} />
            <div className="form-text">Medida no leito da lesão pelo profissional.</div>
          </div>
          <div className="col-12">
            <label htmlFor="caracteristicas" className="form-label">Características da lesão</label>
            <textarea id="caracteristicas" className="form-control" rows="3" value={form.caracteristicas}
                      onChange={mudar('caracteristicas')}
                      placeholder="Exsudato, bordas, odor, tipo de tecido, pele ao redor, dor…" />
          </div>
        </div>

        {aviso && <div className={`alert alert-${aviso.tipo} py-2 mt-3 mb-0`} role="status">{aviso.texto}</div>}
        {analise.avaliacao?.avaliadoPor && (
          <p className="small text-muted mt-2 mb-0">
            Último registro: {analise.avaliacao.avaliadoPor}, {formatarDataHora(analise.avaliacao.avaliadoEm)}.
          </p>
        )}
        <div className="mt-3 d-flex flex-wrap gap-2">
          <button type="button" className="btn btn-success" onClick={salvar} disabled={salvando}>
            {salvando ? 'Salvando…' : 'Salvar avaliação'}
          </button>
          <button type="button" className="btn btn-outline-success" onClick={() => window.print()}>
            Gerar relatório de enfermagem (imprimir ou salvar em PDF)
          </button>
        </div>
      </div>

      <Laudo analise={analise} form={form} />
    </section>
  );
}
