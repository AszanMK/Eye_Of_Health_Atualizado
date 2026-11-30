// Sessão do usuário: o token JWT fica no localStorage (aceitável para o protótipo; veja limitações).

function decodificar(token) {
  try {
    const payload = token.split('.')[1].replace(/-/g, '+').replace(/_/g, '/');
    return JSON.parse(atob(payload));
  } catch {
    return null;
  }
}

export function lerSessao() {
  const token = localStorage.getItem('token');
  if (!token) return null;
  const dados = decodificar(token);
  if (!dados?.exp) return null;
  return { token, login: dados.sub, expiraEm: dados.exp * 1000 };
}

// Vale só se existe E ainda não expirou (o token dura 2 horas)
export function sessaoValida() {
  const sessao = lerSessao();
  return !!sessao && sessao.expiraEm > Date.now();
}

export function limparSessao() {
  localStorage.removeItem('token');
}
