import { useEffect, useState } from 'react';
import { Link, useParams } from 'react-router-dom';
import api, { mensagemDeErro } from './services/api';
import ResultadoAnalise from './ResultadoAnalise';
import { classeBadge, formatarDataHora, formatarNumero, nomeEstagio } from './constantes';
import './AnaliseLesao.css';

export default function Historico() {
  const { pacienteId } = useParams();
  const [paciente, setPaciente] = useState(null);
  const [lista, setLista] = useState([]);
  const [selecionada, setSelecionada] = useState(null);
  const [carregando, setCarregando] = useState(true);
  const [erro, setErro] = useState('');

  useEffect(() => {
    setCarregando(true);
    setSelecionada(null);
    Promise.all([api.get(`/api/pacientes/${pacienteId}`), api.get(`/api/analise/paciente/${pacienteId}`)])
      .then(([p, a]) => {
        setPaciente(p.data);
        setLista(a.data);
        setErro('');
      })
      .catch((e) => setErro(mensagemDeErro(e)))
      .finally(() => setCarregando(false));
  }, [pacienteId]);

  const atualizar = (nova) => {
    setLista((l) => l.map((x) => (x.id === nova.id ? nova : x)));
    setSelecionada(nova);
  };

  return (
    <div className="container-analise historico">
      <div className="no-print">
        <div className="d-flex flex-wrap justify-content-between align-items-center gap-2 mb-3">
          <h2 className="h4 mb-0">Histórico{paciente ? `: ${paciente.nome}` : ''}</h2>
          <Link className="btn btn-primary btn-sm" to={`/analise/${pacienteId}`}>Nova análise</Link>
        </div>

        {erro && <div className="alert alert-danger py-2" role="alert">{erro}</div>}
        {carregando && <p className="text-muted">Carregando…</p>}
        {!carregando && !erro && lista.length === 0 && <p className="text-muted">Este paciente ainda não tem análises.</p>}

        {lista.length > 0 && (
          <div className="table-responsive">
            <table className="table table-hover align-middle">
              <thead>
                <tr><th>Data e hora</th><th>Sugestão da IA</th><th>Estágio avaliado</th><th>Medidas (C × L, cm)</th><th /></tr>
              </thead>
              <tbody>
                {lista.map((a) => (
                  <tr key={a.id} className={selecionada?.id === a.id ? 'table-active' : ''}>
                    <td>{formatarDataHora(a.criadoEm)}</td>
                    <td><span className={classeBadge(a.diagnostico)}>{nomeEstagio(a.diagnostico)}</span></td>
                    <td>{a.avaliacao?.estagioEnfermeiro ? nomeEstagio(a.avaliacao.estagioEnfermeiro) : '—'}</td>
                    <td>
                      {formatarNumero(a.avaliacao?.comprimentoCm ?? a.medicao?.comprimentoCm)} ×{' '}
                      {formatarNumero(a.avaliacao?.larguraCm ?? a.medicao?.larguraCm)}
                    </td>
                    <td className="text-end">
                      <button type="button" className="btn btn-sm btn-outline-primary" onClick={() => setSelecionada(a)}>
                        Ver detalhes
                      </button>
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        )}
      </div>

      {selecionada && <ResultadoAnalise key={selecionada.id} analise={selecionada} onAtualizar={atualizar} />}
    </div>
  );
}
