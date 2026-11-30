import { BrowserRouter, Routes, Route, Navigate } from 'react-router-dom';
import Login from './Login';
import Layout from './Layout';
import Pacientes from './Pacientes';
import AnaliseLesao from './AnaliseLesao';
import Historico from './Historico';
import PrivateRoute from './PrivateRoute';

function App() {
  return (
    <BrowserRouter>
      <Routes>
        {/* Rota pública */}
        <Route path="/login" element={<Login />} />

        {/* Rotas privadas: todas dentro do layout com menu e botão Sair */}
        <Route element={<PrivateRoute><Layout /></PrivateRoute>}>
          <Route path="/pacientes" element={<Pacientes />} />
          <Route path="/analise/:pacienteId" element={<AnaliseLesao />} />
          <Route path="/historico/:pacienteId" element={<Historico />} />
        </Route>

        {/* Rotas antigas ou desconhecidas */}
        <Route path="/dashboard" element={<Navigate to="/pacientes" replace />} />
        <Route path="*" element={<Navigate to="/pacientes" replace />} />
      </Routes>
    </BrowserRouter>
  );
}

export default App;
