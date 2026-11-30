import axios from 'axios';
import { limparSessao } from '../auth';

const api = axios.create({
  baseURL: import.meta.env.VITE_API_URL ?? 'http://localhost:8080',
  timeout: 120000, // a análise passa pela IA e pela medição; sem timeout a tela ficaria presa se a IA cair
});

api.interceptors.request.use((config) => {
  const token = localStorage.getItem('token');
  // Não envia o token na rota de login
  if (token && !config.url.endsWith('/auth/login')) {
    config.headers.Authorization = `Bearer ${token}`;
  }
  return config;
});

// Sessão inválida ou expirada: o backend responde 401 e o usuário volta para o login
api.interceptors.response.use(
  (resposta) => resposta,
  (erro) => {
    const ehLogin = erro.config?.url?.endsWith('/auth/login');
    if (erro.response?.status === 401 && !ehLogin) {
      limparSessao();
      if (window.location.pathname !== '/login') {
        window.location.assign('/login');
      }
    }
    return Promise.reject(erro);
  }
);

// Mensagem clara para a enfermagem (o backend devolve { erro: "..." })
export function mensagemDeErro(erro, padrao = 'Não foi possível concluir a operação.') {
  if (erro.response?.data?.erro) return erro.response.data.erro;
  if (erro.code === 'ECONNABORTED') return 'A operação demorou demais. Tente novamente.';
  if (!erro.response) return 'Não foi possível conectar ao servidor. Verifique se o sistema está no ar.';
  return padrao;
}

export default api;
