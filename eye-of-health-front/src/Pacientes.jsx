import { useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import api, { mensagemDeErro } from './services/api';

const VAZIO = { nome: '', cpf: '', dataNascimento: '', numeroProntuario: '', email: '', telefone: '' };

// A data chega como "2001-05-30"; evita new Date() para não deslocar o dia por causa do fuso
const formatarData = (iso) => (iso ? iso.split('-').reverse().join('/') : '—');

export default function Pacientes() {
  const [busca, setBusca] = useState('');
  const [lista, setLista] = useState([]);
  const [carregando, setCarregando] = useState(true);
  const [erro, setErro] = useState('');
  const [aviso, setAviso] = useState('');
  const [mostrarForm, setMostrarForm] = useState(false);
  const [form, setForm] = useState(VAZIO);
  const [salvando, setSalvando] = useState(false);
  const [recarregar, setRecarregar] = useState(0);

  // Busca por nome ou prontuário (espera 300 ms depois da última tecla)
  useEffect(() => {
    const espera = setTimeout(async () => {
      setCarregando(true);
      try {
        const termo = busca.trim();
        const r = await api.get('/api/pacientes', { params: termo ? { busca: termo } : {} });
        setLista(r.data);
        setErro('');
      } catch (e) {
        setErro(mensagemDeErro(e));
      } finally {
        setCarregando(false);
      }
    }, 300);
    return () => clearTimeout(espera);
  }, [busca, recarregar]);

  const mudar = (campo) => (e) => setForm((f) => ({ ...f, [campo]: e.target.value }));

  const cadastrar = async (e) => {
    e.preventDefault();
    setErro('');
    setAviso('');
    setSalvando(true);
    try {
      await api.post('/api/pacientes', {
        nome: form.nome.trim(),
        cpf: form.cpf.replace(/\D/g, ''),
        dataNascimento: form.dataNascimento || null,
        numeroProntuario: form.numeroProntuario.trim() || null,
        email: form.email.trim() || null,
        telefone: form.telefone.trim() || null,
      });
      setForm(VAZIO);
      setMostrarForm(false);
      setAviso('Paciente cadastrado.');
      setRecarregar((n) => n + 1);
    } catch (err) {
      setErro(mensagemDeErro(err));
    } finally {
      setSalvando(false);
    }
  };

  return (
    <div>
      <div className="d-flex flex-wrap justify-content-between align-items-center gap-2 mb-3">
        <h2 className="h4 mb-0">Pacientes</h2>
        <button type="button" className="btn btn-primary" onClick={() => setMostrarForm((v) => !v)}>
          {mostrarForm ? 'Fechar cadastro' : 'Cadastrar paciente'}
        </button>
      </div>

      {aviso && <div className="alert alert-success py-2" role="status">{aviso}</div>}
      {erro && <div className="alert alert-danger py-2" role="alert">{erro}</div>}

      {mostrarForm && (
        <form onSubmit={cadastrar} className="card card-body mb-3">
          <div className="row g-3">
            <div className="col-md-6">
              <label htmlFor="p-nome" className="form-label">Nome completo *</label>
              <input id="p-nome" className="form-control" value={form.nome} onChange={mudar('nome')} required />
            </div>
            <div className="col-md-3">
              <label htmlFor="p-cpf" className="form-label">CPF *</label>
              <input id="p-cpf" className="form-control" value={form.cpf} onChange={mudar('cpf')}
                     inputMode="numeric" placeholder="somente números" required />
            </div>
            <div className="col-md-3">
              <label htmlFor="p-nasc" className="form-label">Data de nascimento</label>
              <input id="p-nasc" type="date" className="form-control" value={form.dataNascimento}
                     onChange={mudar('dataNascimento')} />
            </div>
            <div className="col-md-4">
              <label htmlFor="p-pront" className="form-label">Nº do prontuário</label>
              <input id="p-pront" className="form-control" value={form.numeroProntuario} onChange={mudar('numeroProntuario')} />
            </div>
            <div className="col-md-4">
              <label htmlFor="p-email" className="form-label">E-mail</label>
              <input id="p-email" type="email" className="form-control" value={form.email} onChange={mudar('email')} />
            </div>
            <div className="col-md-4">
              <label htmlFor="p-tel" className="form-label">Telefone</label>
              <input id="p-tel" className="form-control" value={form.telefone} onChange={mudar('telefone')} />
            </div>
          </div>
          <div className="mt-3">
            <button type="submit" className="btn btn-success" disabled={salvando}>
              {salvando ? 'Salvando…' : 'Salvar paciente'}
            </button>
          </div>
        </form>
      )}

      <label htmlFor="busca" className="form-label">Buscar por nome ou número do prontuário</label>
      <input id="busca" className="form-control mb-3" value={busca} onChange={(e) => setBusca(e.target.value)}
             placeholder="Digite para buscar…" />

      <div className="table-responsive">
        <table className="table table-hover align-middle">
          <thead>
            <tr>
              <th>Nome</th><th>Prontuário</th><th>Nascimento</th><th>CPF</th><th className="text-end">Ações</th>
            </tr>
          </thead>
          <tbody>
            {carregando && <tr><td colSpan="5" className="text-muted">Carregando…</td></tr>}
            {!carregando && lista.length === 0 && (
              <tr><td colSpan="5" className="text-muted">Nenhum paciente encontrado.</td></tr>
            )}
            {!carregando && lista.map((p) => (
              <tr key={p.id}>
                <td>{p.nome}</td>
                <td>{p.numeroProntuario ?? '—'}</td>
                <td>{formatarData(p.dataNascimento)}</td>
                <td>{p.cpfMascarado}</td>
                <td className="text-end text-nowrap">
                  <Link className="btn btn-sm btn-primary me-2" to={`/analise/${p.id}`}>Nova análise</Link>
                  <Link className="btn btn-sm btn-outline-secondary" to={`/historico/${p.id}`}>Histórico</Link>
                </td>
              </tr>
            ))}
          </tbody>
        </table>
      </div>
    </div>
  );
}
