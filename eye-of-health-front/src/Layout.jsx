import { Link, Outlet, useNavigate } from 'react-router-dom';
import { lerSessao, limparSessao } from './auth';

export default function Layout() {
  const navigate = useNavigate();
  const sessao = lerSessao();

  const sair = () => {
    limparSessao();
    navigate('/login', { replace: true });
  };

  return (
    <>
      <nav className="navbar navbar-expand navbar-dark bg-primary no-print">
        <div className="container">
          <Link className="navbar-brand" to="/pacientes">Eye of Health</Link>
          <div className="navbar-nav me-auto">
            <Link className="nav-link" to="/pacientes">Pacientes</Link>
          </div>
          <span className="navbar-text me-3 small">{sessao?.login}</span>
          <button type="button" className="btn btn-outline-light btn-sm" onClick={sair}>Sair</button>
        </div>
      </nav>

      <div className="container mt-3 no-print">
        <div className="alert alert-warning small mb-0" role="note">
          <strong>Protótipo de pesquisa.</strong> A sugestão da IA teve desempenho baixo na avaliação
          computacional e não deve orientar condutas clínicas. A avaliação do enfermeiro prevalece.
        </div>
      </div>

      <main className="container py-3">
        <Outlet />
      </main>
    </>
  );
}
