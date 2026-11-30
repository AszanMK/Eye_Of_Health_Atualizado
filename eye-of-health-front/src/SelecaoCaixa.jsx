import { useEffect, useRef, useState } from 'react';

// Permite arrastar (mouse ou dedo) uma caixa sobre a imagem.
// Devolve [x0, y0, x1, y1] com valores de 0 a 1, relativos ao tamanho da imagem.
export default function SelecaoCaixa({ ativo, onSelecionar, children }) {
  const ref = useRef(null);
  const origem = useRef(null);
  const [caixa, setCaixa] = useState(null);

  useEffect(() => {
    if (!ativo) {
      setCaixa(null);
      origem.current = null;
    }
  }, [ativo]);

  const ponto = (e) => {
    const r = ref.current.getBoundingClientRect();
    return {
      x: Math.min(1, Math.max(0, (e.clientX - r.left) / r.width)),
      y: Math.min(1, Math.max(0, (e.clientY - r.top) / r.height)),
    };
  };
  const montar = (a, b) => ({
    x0: Math.min(a.x, b.x), y0: Math.min(a.y, b.y), x1: Math.max(a.x, b.x), y1: Math.max(a.y, b.y),
  });

  const aoPressionar = (e) => {
    if (!ativo) return;
    e.currentTarget.setPointerCapture(e.pointerId);
    origem.current = ponto(e);
    setCaixa(montar(origem.current, origem.current));
  };
  const aoMover = (e) => {
    if (!ativo || !origem.current) return;
    setCaixa(montar(origem.current, ponto(e)));
  };
  const aoSoltar = (e) => {
    if (!ativo || !origem.current) return;
    const c = montar(origem.current, ponto(e));
    origem.current = null;
    if (c.x1 - c.x0 > 0.03 && c.y1 - c.y0 > 0.03) {
      setCaixa(c);
      onSelecionar([c.x0, c.y0, c.x1, c.y1]);
    } else {
      setCaixa(null);
      onSelecionar(null);
    }
  };

  return (
    <div
      ref={ref}
      className={`selecao-wrapper${ativo ? ' selecao-ativa' : ''}`}
      onPointerDown={aoPressionar}
      onPointerMove={aoMover}
      onPointerUp={aoSoltar}
      onPointerCancel={aoSoltar}
    >
      {children}
      {ativo && caixa && (
        <div
          className="selecao-caixa"
          style={{
            left: `${caixa.x0 * 100}%`,
            top: `${caixa.y0 * 100}%`,
            width: `${(caixa.x1 - caixa.x0) * 100}%`,
            height: `${(caixa.y1 - caixa.y0) * 100}%`,
          }}
        />
      )}
    </div>
  );
}
