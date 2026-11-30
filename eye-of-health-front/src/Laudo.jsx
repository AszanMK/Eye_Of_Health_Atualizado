import ImagemAutenticada from './ImagemAutenticada';
import { formatarDataHora, formatarNumero, nomeEstagio } from './constantes';

// Relatório de Enfermagem: fica escondido na tela e só aparece na impressão (Ctrl+P / Salvar como PDF).
export default function Laudo({ analise, form }) {
  const medicao = analise.medicao ?? {};
  const medicaoOk = medicao.status === 'ok';
  const pac = analise.paciente;

  return (
    <div className="laudo-impressao">
      <div className="laudo-cabecalho">
        <h2>PLATAFORMA EYE OF HEALTH</h2>
        <p>Relatório de Enfermagem: apoio ao estadiamento de lesões por pressão</p>
        <p className="laudo-aviso">Protótipo de pesquisa acadêmica. Não adequado ao uso clínico.</p>
        <hr />
      </div>

      <div className="laudo-corpo">
        <p><strong>Paciente:</strong> {pac?.nome ?? '—'}
          {pac?.numeroProntuario ? ` (prontuário ${pac.numeroProntuario})` : ''}</p>
        <p><strong>Data e hora da análise:</strong> {formatarDataHora(analise.criadoEm)}
          {' | '}<strong>Registrada por:</strong> {analise.registradoPor ?? '—'}</p>

        <div className="laudo-imagem-container">
          <ImagemAutenticada
            url={medicaoOk && medicao.urlImagem ? medicao.urlImagem : analise.urlImagem}
            alt="Lesão analisada"
            className="laudo-imagem"
          />
        </div>

        <div className="laudo-diagnostico">
          <h3>Avaliação do enfermeiro</h3>
          <p><strong>Estágio avaliado:</strong> {form.estagio ? nomeEstagio(form.estagio) : 'não informado'}</p>
          <p>
            <strong>Comprimento:</strong> {formatarNumero(form.comprimento)} cm
            {' | '}<strong>Largura:</strong> {formatarNumero(form.largura)} cm
            {' | '}<strong>Profundidade:</strong> {formatarNumero(form.profundidade)} cm
          </p>
          <p className="laudo-aviso">
            Comprimento e largura podem ter sido estimados pela foto com marcador de escala e conferidos pelo
            profissional. A profundidade não é medida pela foto: é informada pelo profissional.
          </p>
          <p><strong>Características:</strong> {form.caracteristicas || 'Nenhuma característica descrita.'}</p>
        </div>

        <div className="laudo-diagnostico laudo-ia">
          <h3>Sugestão do modelo de IA (apoio, não substitui a avaliação)</h3>
          <p><strong>Classe sugerida:</strong> {nomeEstagio(analise.diagnostico)}
            {' | '}<strong>Pontuação do modelo:</strong> {formatarNumero(analise.confianca)}% (softmax, não calibrada)</p>
          {analise.baixaConfianca && <p><strong>Atenção:</strong> baixa confiança do modelo nesta imagem.</p>}
          <p className="laudo-aviso">
            O modelo só reconhece Estágios 2, 3, 4 e Não Classificável. Estágio 1, lesão tissular profunda e
            outras condições não são identificados. Modelo: {analise.modeloVersao ?? '—'}.
          </p>
        </div>
      </div>

      <div className="laudo-rodape">
        <div className="guia-referencia">
          <h4>Referência (NPIAP 2016, EPUAP/NPIAP/PPPIA 2019; adaptação SOBEST/SOBENDE)</h4>
          <ul>
            <li><strong>Estágio 1:</strong> pele íntegra com eritema que não embranquece.</li>
            <li><strong>Estágio 2:</strong> perda de pele em espessura parcial, com exposição da derme.</li>
            <li><strong>Estágio 3:</strong> perda de pele em espessura total, com tecido adiposo visível.</li>
            <li><strong>Estágio 4:</strong> perda de pele em espessura total e perda tissular, com exposição de fáscia, músculo, tendão, ligamento, cartilagem ou osso.</li>
            <li><strong>Não Classificável:</strong> perda de pele e tecido em espessura total, com o leito encoberto por esfacelo ou escara.</li>
            <li><strong>Lesão Tissular Profunda:</strong> descoloração vermelho-escura, marrom ou púrpura persistente, ou bolha com sangue.</li>
          </ul>
        </div>
        <p>___________________________________________________</p>
        <p>Assinatura do profissional responsável | COREN: ______________</p>
        <p className="laudo-aviso">
          Este relatório inclui uma triagem algorítmica e não substitui a avaliação clínica presencial.
        </p>
      </div>
    </div>
  );
}
