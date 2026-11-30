import { useState } from 'react';
import { Navigate, useNavigate } from 'react-router-dom';
import api, { mensagemDeErro } from './services/api';
import { sessaoValida } from './auth';

export default function Login() {
  const [login, setLogin] = useState('');
  const [senha, setSenha] = useState('');
  const [erro, setErro] = useState('');
  const [enviando, setEnviando] = useState(false);
  const navigate = useNavigate();

  if (sessaoValida()) return <Navigate to="/pacientes" replace />;

  const handleSubmit = async (e) => {
    e.preventDefault();
    setErro('');
    setEnviando(true);
    try {
      const response = await api.post('/auth/login', { login, senha });
      localStorage.setItem('token', response.data.token);
      navigate('/pacientes', { replace: true });
    } catch (err) {
      // 401 = credenciais erradas; sem resposta = servidor fora do ar
      setErro(err.response?.status === 401 ? 'E-mail ou senha incorretos.' : mensagemDeErro(err));
    } finally {
      setEnviando(false);
    }
  };

  return (
    <div className="container d-flex justify-content-center align-items-center vh-100">
      <div className="card p-4 shadow-sm" style={{ maxWidth: '400px', width: '100%' }}>
        <h3 className="text-center text-primary mb-3 font-weight-bold">Eye of Health</h3>
        <p className="text-center text-muted mb-4">Acesso Restrito à Enfermagem</p>

        {erro && <div className="alert alert-danger p-2 text-center small" role="alert">{erro}</div>}

        <form onSubmit={handleSubmit}>
          <div className="mb-3 text-start">
            <label htmlFor="login" className="form-label">E-mail</label>
            <input
              id="login"
              type="email"
              className="form-control"
              value={login}
              onChange={(e) => setLogin(e.target.value)}
              placeholder="enfermeiro@eyeofhealth.com"
              autoComplete="username"
              required
            />
          </div>
          <div className="mb-3 text-start">
            <label htmlFor="senha" className="form-label">Senha</label>
            <input
              id="senha"
              type="password"
              className="form-control"
              value={senha}
              onChange={(e) => setSenha(e.target.value)}
              autoComplete="current-password"
              required
            />
          </div>
          <button type="submit" className="btn btn-primary w-100 mt-2" disabled={enviando}>
            {enviando ? 'Entrando…' : 'Entrar no Sistema'}
          </button>
        </form>
      </div>
    </div>
  );
}
