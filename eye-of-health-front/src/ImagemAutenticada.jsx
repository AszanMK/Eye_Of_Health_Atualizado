import { useEffect, useState } from 'react';
import api from './services/api';

// <img src> comum não envia o cabeçalho Authorization, então a imagem é baixada com o token
// e exibida a partir de um endereço temporário (blob).
export default function ImagemAutenticada({ url, alt, className }) {
  const [src, setSrc] = useState(null);
  const [falhou, setFalhou] = useState(false);

  useEffect(() => {
    if (!url) {
      setSrc(null);
      return undefined;
    }
    let cancelado = false;
    let enderecoTemporario = null;
    setSrc(null);
    setFalhou(false);
    api
      .get(url, { responseType: 'blob' })
      .then((r) => {
        if (cancelado) return;
        enderecoTemporario = URL.createObjectURL(r.data);
        setSrc(enderecoTemporario);
      })
      .catch(() => !cancelado && setFalhou(true));
    return () => {
      cancelado = true;
      if (enderecoTemporario) URL.revokeObjectURL(enderecoTemporario);
    };
  }, [url]);

  if (!url) return null;
  if (falhou) return <div className="imagem-falha">Imagem indisponível</div>;
  if (!src) return <div className="imagem-placeholder" aria-busy="true">Carregando imagem…</div>;
  return <img src={src} alt={alt} className={className} />;
}
