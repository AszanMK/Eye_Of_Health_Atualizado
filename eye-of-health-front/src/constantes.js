// Nomes conforme o consenso brasileiro (SOBEST/SOBENDE, adaptação do NPIAP 2016)
export const ESTAGIOS = {
  Estagio_1: 'Estágio 1',
  Estagio_2: 'Estágio 2',
  Estagio_3: 'Estágio 3',
  Estagio_4: 'Estágio 4',
  Inclassificavel: 'Não Classificável',
  LTP: 'Lesão Tissular Profunda',
  Outro: 'Outra condição (não é lesão por pressão)',
};

// As quatro classes que o modelo conhece, na ordem de exibição
export const CLASSES_MODELO = ['Estagio_2', 'Estagio_3', 'Estagio_4', 'Inclassificavel'];

export const nomeEstagio = (chave) => ESTAGIOS[chave] ?? chave ?? '—';

export const classeBadge = (chave) =>
  ({ Estagio_2: 'badge-estagio2', Estagio_3: 'badge-estagio3', Estagio_4: 'badge-estagio4' })[chave] ??
  'badge-inclassificavel';

export const formatarNumero = (v) => (v === '' || v == null ? '—' : String(v).replace('.', ','));

export const formatarDataHora = (iso) => (iso ? new Date(iso).toLocaleString('pt-BR') : '—');
