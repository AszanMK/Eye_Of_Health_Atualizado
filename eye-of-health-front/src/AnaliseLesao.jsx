import { useEffect, useState } from 'react';
import { Link, useParams } from 'react-router-dom';
import api, { mensagemDeErro } from './services/api';
import ResultadoAnalise from './ResultadoAnalise';
import './AnaliseLesao.css';

const TIPOS_ACEITOS = ['image/jpeg', 'image/png'];

// Reduz fotos grandes antes de enviar: o modelo usa 224x224, então 1600 px já é mais que suficiente
// e o envio fica bem mais rápido. Se algo falhar, envia o arquivo original.
async function prepararImagem(file, maxLado = 1600) {
  try {
    const bmp = await createImageBitmap(file);
    const fator = Math.min(1, maxLado / Math.max(bmp.width, bmp.height));
    if (fator === 1 && file.size <= 1.5 * 1024 * 1024) {
      bmp.close?.();
      return file;
    }
    const canvas = document.createElement('canvas');
    canvas.width = Math.round(bmp.width * fator);
    canvas.height = Math.round(bmp.height * fator);
    canvas.getContext('2d').drawImage(bmp, 0, 0, canvas.width, canvas.height);
    bmp.close?.();
    const blob = await new Promise((resolve) => canvas.toBlob(resolve, 'image/jpeg', 0.92));
    return blob ? new File([blob], 'lesao.jpg', { type: 'image/jpeg' }) : file;
  } catch {
    return file;
  }
}

export default function AnaliseLesao() {
  const { pacienteId } = useParams();
  const [paciente, setPaciente] = useState(null);
  const [imagem, setImagem] = useState(null);
  const [preview, setPreview] = useState(null);
  const [confirmou, setConfirmou] = useState(false);
  const [loading, setLoading] = useState(false);
  const [analise, setAnalise] = useState(null);
  const [erro, setErro] = useState('');

  useEffect(() => {
    setPaciente(null);
    api.get(`/api/pacientes/${pacienteId}`)
      .then((r) => setPaciente(r.data))
      .catch((e) => setErro(mensagemDeErro(e, 'Paciente não encontrado.')));
  }, [pacienteId]);

  // Libera a memória da prévia anterior
  useEffect(() => () => { if (preview) URL.revokeObjectURL(preview); }, [preview]);

  const handleImagemChange = async (e) => {
    const file = e.target.files[0];
    if (!file) return;
    if (!TIPOS_ACEITOS.includes(file.type)) {
      setErro('Formato não suportado. Envie uma foto JPG ou PNG (fotos HEIC do iPhone precisam ser convertidas).');
      return;
    }
    const pronta = await prepararImagem(file);
    setImagem(pronta);
    setPreview(URL.createObjectURL(pronta));
    setAnalise(null);
    setErro('');
  };

  const handleSubmit = async (e) => {
    e.preventDefault();
    if (!imagem) {
      setErro('Selecione a foto da lesão.');
      return;
    }
    if (!confirmou) {
      setErro('Confirme que a foto pertence a este paciente.');
      return;
    }
    setLoading(true);
    setErro('');
    const formData = new FormData();
    formData.append('file', imagem);
    formData.append('pacienteId', pacienteId);
    try {
      // Não definimos Content-Type: o navegador coloca o multipart com o boundary correto
      const response = await api.post('/api/analise/imagem', formData);
      setAnalise(response.data);
    } catch (err) {
      setErro(mensagemDeErro(err, 'Falha ao processar a imagem.'));
    } finally {
      setLoading(false);
    }
  };

  const atualizarAnalise = (nova) => setAnalise(nova);

  return (
    <div className="container-analise">
      <div className="no-print">
        <h2 className="h4">Triagem de lesão por pressão (LPP)</h2>

        <div className="alert alert-light border small" role="note">
          <strong>Para medir a lesão automaticamente:</strong> fotografe com o <strong>marcador de escala impresso</strong> ao
          lado da lesão, no mesmo plano, com a câmera de frente (perpendicular) e boa iluminação. Sem o marcador, a
          análise funciona, mas as medidas precisam ser digitadas.
        </div>

        {paciente && (
          <p className="mb-2">
            Paciente: <strong>{paciente.nome}</strong>
            {paciente.numeroProntuario ? ` (prontuário ${paciente.numeroProntuario})` : ''}{' '}
            <Link to="/pacientes" className="small">trocar paciente</Link>
          </p>
        )}

        <form onSubmit={handleSubmit} className="form-principal">
          <div className="grid-analise">
            <div className="coluna-esquerda">
              <div className="form-group">
                {/* Sem "required": a validação é feita no handleSubmit, com mensagem clara */}
                <input type="file" id="upload-imagem" className="input-arquivo-oculto"
                       accept="image/jpeg,image/png" onChange={handleImagemChange} />
                <label htmlFor="upload-imagem" className="dropzone-area">
                  <span className="dropzone-icone" aria-hidden="true">📸</span>
                  <span className="dropzone-texto">
                    {imagem ? `Arquivo: ${imagem.name}` : 'Clique aqui para selecionar a foto da lesão'}
                  </span>
                  <span className="dropzone-dica">Formatos suportados: JPG e PNG</span>
                </label>
              </div>

              <div className="form-check mt-2">
                <input className="form-check-input" type="checkbox" id="confirma" checked={confirmou}
                       onChange={(e) => setConfirmou(e.target.checked)} />
                <label className="form-check-label" htmlFor="confirma">
                  Confirmo que a foto pertence ao paciente acima.
                </label>
              </div>

              {erro && <div className="mensagem-erro" role="alert">{erro}</div>}
            </div>

            <div className="coluna-direita">
              {preview && (
                <div className="preview-container">
                  <p>Prévia da foto:</p>
                  <div className="imagem-wrapper imagem-mesmo-tamanho">
                    <img src={preview} alt="Prévia da lesão" className={`imagem-preview ${loading ? 'imagem-carregando' : ''}`} />
                    {loading && <div className="scanner-overlay" />}
                  </div>
                </div>
              )}
            </div>
          </div>

          <div className="container-botao-central">
            <button type="submit" className="btn-diagnosticar" disabled={loading || !paciente}>
              {loading ? (<><span className="spinner" /> Analisando e medindo…</>) : 'Analisar lesão'}
            </button>
          </div>
        </form>
      </div>

      {analise && <ResultadoAnalise analise={analise} onAtualizar={atualizarAnalise} />}
    </div>
  );
}
