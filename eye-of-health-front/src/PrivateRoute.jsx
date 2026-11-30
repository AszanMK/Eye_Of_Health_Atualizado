import { Navigate } from 'react-router-dom';
import { limparSessao, sessaoValida } from './auth';

export default function PrivateRoute({ children }) {
  // Confere se o token existe E ainda vale; senão volta para o login
  if (!sessaoValida()) {
    limparSessao();
    return <Navigate to="/login" replace />;
  }
  return children;
}
