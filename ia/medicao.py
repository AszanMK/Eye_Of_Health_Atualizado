"""
Medição assistida de lesões em fotografias: largura, comprimento e área.

Uma foto 2D não traz escala. Por isso o método exige um marcador ArUco impresso,
de tamanho conhecido, ao lado da lesão e no mesmo plano. Com ele:

  1. detecta o marcador e calcula a escala (pixels por cm);
  2. delimita a lesão com GrabCut dentro de uma caixa (informada pelo enfermeiro
     ou proposta a partir do mapa de calor do Grad-CAM);
  3. mede o maior diâmetro (comprimento) e a maior extensão perpendicular a ele
     (largura).

A PROFUNDIDADE NÃO É ESTIMADA: uma fotografia 2D não a contém. Ela deve ser
medida no leito da lesão e registrada pelo enfermeiro.

As medidas são estimativas e ainda não foram validadas contra medições manuais.
"""
from __future__ import annotations

import base64
import os
from functools import lru_cache

import cv2
import numpy as np

LADO_MARCADOR_CM = float(os.getenv("MARCADOR_LADO_CM", "3.0"))  # lado do quadrado preto
ID_MARCADOR = int(os.getenv("MARCADOR_ID", "0"))

LIMITE_RAZAO_INCLINACAO = 1.06  # lados do marcador diferentes (~20 graus de inclinação = ~6% de erro)
LADO_MINIMO_MARCADOR_PX = 60
CONTRASTE_MINIMO = 12.0         # distância Lab entre lesão e pele ao redor

MAX_LADO_DETECCAO = 2400
MAX_LADO_SEGMENTACAO = 900
MAX_LADO_SAIDA = 1000


# --------------------------------------------------------------------------
# Marcador de escala
# --------------------------------------------------------------------------
@lru_cache(maxsize=1)
def _detector():
    dicionario = cv2.aruco.getPredefinedDictionary(cv2.aruco.DICT_4X4_50)
    if hasattr(cv2.aruco, "ArucoDetector"):  # OpenCV >= 4.7
        params = cv2.aruco.DetectorParameters()
        params.cornerRefinementMethod = cv2.aruco.CORNER_REFINE_SUBPIX
        return cv2.aruco.ArucoDetector(dicionario, params).detectMarkers
    params = cv2.aruco.DetectorParameters_create()
    return lambda cinza: cv2.aruco.detectMarkers(cinza, dicionario, parameters=params)


def detectar_marcador(img_bgr, id_marcador=ID_MARCADOR):
    """Devolve os 4 cantos (x, y) do marcador na imagem original, ou None."""
    h, w = img_bgr.shape[:2]
    f = min(1.0, MAX_LADO_DETECCAO / max(h, w))
    base = cv2.resize(img_bgr, None, fx=f, fy=f, interpolation=cv2.INTER_AREA) if f < 1 else img_bgr
    cantos, ids, _ = _detector()(cv2.cvtColor(base, cv2.COLOR_BGR2GRAY))
    if ids is None:
        return None
    for c, i in zip(cantos, ids.flatten()):
        if int(i) == id_marcador:
            return c.reshape(4, 2).astype(np.float64) / f
    return None


def _lados(quad):
    return np.array([np.linalg.norm(quad[k] - quad[(k + 1) % 4]) for k in range(4)])


def escala_do_marcador(quad, lado_cm):
    """(pixels por cm, razão maior/menor lado, lado médio em px)."""
    lados = _lados(quad)
    return float(lados.mean() / lado_cm), float(lados.max() / lados.min()), float(lados.mean())


def remover_marcador(img_bgr, quad):
    """Apaga o marcador (inpainting) para ele não influenciar o classificador."""
    mascara = np.zeros(img_bgr.shape[:2], np.uint8)
    cv2.fillConvexPoly(mascara, np.round(quad).astype(np.int32), 255)
    k = max(3, int(0.25 * _lados(quad).mean())) | 1  # inclui a margem branca
    mascara = cv2.dilate(mascara, np.ones((k, k), np.uint8))
    return cv2.inpaint(img_bgr, mascara, 5, cv2.INPAINT_TELEA)


# --------------------------------------------------------------------------
# Segmentação da lesão
# --------------------------------------------------------------------------
def _caixa_central(w, h):
    return (0.15 * w, 0.15 * h, 0.85 * w, 0.85 * h)


def _caixa_por_heatmap(heat, w, h):
    """Caixa (px) em volta da região mais ativa do Grad-CAM, com 20% de folga."""
    if heat is None:
        return None
    mapa = cv2.resize(np.asarray(heat, np.float32), (w, h), interpolation=cv2.INTER_CUBIC)
    n, rotulos, stats, _ = cv2.connectedComponentsWithStats((mapa >= 0.5).astype(np.uint8), connectivity=8)
    if n <= 1:
        return None
    melhor = max(range(1, n), key=lambda i: float(mapa[rotulos == i].sum()))
    x, y, bw, bh, _ = stats[melhor]
    mx, my = 0.2 * bw, 0.2 * bh
    caixa = (max(0, x - mx), max(0, y - my), min(w, x + bw + mx), min(h, y + bh + my))
    if (caixa[2] - caixa[0]) * (caixa[3] - caixa[1]) > 0.9 * w * h:
        return None
    return tuple(float(v) for v in caixa)


def _escalar_quad(quad, fator):
    centro = quad.mean(axis=0)
    return np.round(centro + (quad - centro) * fator).astype(np.int32)


def _grabcut(img_bgr, caixa, quad):
    """
    GrabCut inicializado por máscara:
      - fora da caixa e sobre o marcador (com a margem branca): fundo certo;
      - faixa externa da caixa: provavelmente pele;
      - interior da caixa: provavelmente lesão; centro da caixa: lesão certa.
    """
    h, w = img_bgr.shape[:2]
    f = min(1.0, MAX_LADO_SEGMENTACAO / max(h, w))
    peq = cv2.resize(img_bgr, None, fx=f, fy=f, interpolation=cv2.INTER_AREA) if f < 1 else img_bgr
    hp, wp = peq.shape[:2]
    x0, y0 = max(1, int(round(caixa[0] * f))), max(1, int(round(caixa[1] * f)))
    x1, y1 = min(wp - 1, int(round(caixa[2] * f))), min(hp - 1, int(round(caixa[3] * f)))
    if x1 - x0 < 20 or y1 - y0 < 20:
        return None
    mascara = np.full((hp, wp), cv2.GC_BGD, np.uint8)
    mascara[y0:y1, x0:x1] = cv2.GC_PR_BGD
    mx, my = max(1, int(0.12 * (x1 - x0))), max(1, int(0.12 * (y1 - y0)))
    mascara[y0 + my:y1 - my, x0 + mx:x1 - mx] = cv2.GC_PR_FGD
    cx, cy = (x0 + x1) // 2, (y0 + y1) // 2
    cv2.ellipse(mascara, (cx, cy), (max(2, int(0.08 * (x1 - x0))), max(2, int(0.08 * (y1 - y0)))),
                0, 0, 360, int(cv2.GC_FGD), -1)
    cv2.fillConvexPoly(mascara, _escalar_quad(quad * f, 1.6), int(cv2.GC_BGD))
    bgd = np.zeros((1, 65), np.float64)
    fgd = np.zeros((1, 65), np.float64)
    try:
        cv2.grabCut(peq, mascara, None, bgd, fgd, 5, cv2.GC_INIT_WITH_MASK)
    except cv2.error:
        return None
    fg = np.where((mascara == cv2.GC_FGD) | (mascara == cv2.GC_PR_FGD), 255, 0).astype(np.uint8)
    if f < 1:
        fg = (cv2.resize(fg, (w, h), interpolation=cv2.INTER_LINEAR) > 127).astype(np.uint8) * 255
    return fg


def _limpar(mascara, quad, referencia_px):
    """Remove ruído, o marcador e tudo que não seja a maior região."""
    k = max(3, int(referencia_px * 0.01)) | 1
    nucleo = cv2.getStructuringElement(cv2.MORPH_ELLIPSE, (k, k))
    m = cv2.morphologyEx(mascara, cv2.MORPH_OPEN, nucleo)
    m = cv2.morphologyEx(m, cv2.MORPH_CLOSE, nucleo)
    cv2.fillConvexPoly(m, _escalar_quad(quad, 1.6), 0)
    contornos, _ = cv2.findContours(m, cv2.RETR_EXTERNAL, cv2.CHAIN_APPROX_NONE)
    if not contornos:
        return None, None
    c = max(contornos, key=cv2.contourArea)
    limpa = np.zeros_like(m)
    cv2.drawContours(limpa, [c], -1, 255, -1)
    return limpa, c


def _segmentar(img_bgr, caixa, quad):
    """
    Duas passadas de GrabCut. A segunda aperta a caixa em volta do primeiro resultado:
    com a caixa mais justa, os modelos de cor de lesão e de pele ficam mais específicos.
    Devolve (máscara, contorno, caixa usada) ou (None, None, caixa).
    """
    h, w = img_bgr.shape[:2]
    bruta = _grabcut(img_bgr, caixa, quad)
    mascara, contorno = (None, None) if bruta is None else _limpar(bruta, quad, max(h, w))
    if mascara is None:
        return None, None, caixa
    x, y, bw, bh = cv2.boundingRect(contorno)
    area_caixa = (caixa[2] - caixa[0]) * (caixa[3] - caixa[1])
    if bw * bh < 0.6 * area_caixa:  # caixa folgada: refaz com uma caixa mais justa
        mx, my = 0.2 * bw, 0.2 * bh
        caixa2 = (max(0.0, x - mx), max(0.0, y - my), min(float(w), x + bw + mx), min(float(h), y + bh + my))
        bruta2 = _grabcut(img_bgr, caixa2, quad)
        mascara2, contorno2 = (None, None) if bruta2 is None else _limpar(bruta2, quad, max(h, w))
        if mascara2 is not None:
            return mascara2, contorno2, caixa2
    return mascara, contorno, caixa


def _contraste(img_bgr, mascara):
    """Distância média em Lab entre a região segmentada e um anel de pele ao redor."""
    lab = cv2.cvtColor(img_bgr, cv2.COLOR_BGR2LAB).astype(np.float32)
    k = max(5, int(0.03 * max(mascara.shape)))
    nucleo = cv2.getStructuringElement(cv2.MORPH_ELLIPSE, (2 * k + 1, 2 * k + 1))
    anel = cv2.subtract(cv2.dilate(mascara, nucleo), mascara)
    if cv2.countNonZero(anel) < 50:
        return 0.0
    return float(np.linalg.norm(lab[mascara > 0].mean(axis=0) - lab[anel > 0].mean(axis=0)))


def _feret(contorno):
    """Comprimento = maior diâmetro; largura = maior extensão perpendicular a ele."""
    pontos = cv2.convexHull(contorno).reshape(-1, 2).astype(np.float64)
    if len(pontos) < 3:
        return None
    dist = np.linalg.norm(pontos[:, None, :] - pontos[None, :, :], axis=2)
    i, j = np.unravel_index(np.argmax(dist), dist.shape)
    comp = float(dist[i, j])
    if comp <= 0:
        return None
    eixo = (pontos[j] - pontos[i]) / comp
    perp = np.array([-eixo[1], eixo[0]])
    proj = pontos @ perp
    pmin, pmax = float(proj.min()), float(proj.max())
    meio = float(((pontos[i] + pontos[j]) / 2) @ eixo)
    return {
        "comprimento_px": comp + 1.0,  # +1 px: os pontos são centros de pixel
        "largura_px": (pmax - pmin) + 1.0,
        "eixo_comprimento": (pontos[i], pontos[j]),
        "eixo_largura": (eixo * meio + perp * pmin, eixo * meio + perp * pmax),
    }


# --------------------------------------------------------------------------
# Imagem anotada
# --------------------------------------------------------------------------
def para_data_uri(img_bgr, max_lado=MAX_LADO_SAIDA, qualidade=85):
    h, w = img_bgr.shape[:2]
    f = min(1.0, max_lado / max(h, w))
    if f < 1:
        img_bgr = cv2.resize(img_bgr, None, fx=f, fy=f, interpolation=cv2.INTER_AREA)
    ok, buf = cv2.imencode(".jpg", img_bgr, [cv2.IMWRITE_JPEG_QUALITY, qualidade])
    return "data:image/jpeg;base64," + base64.b64encode(buf.tobytes()).decode("ascii") if ok else None


def _anotar(img_bgr, quad, caixa, contorno, feret, linhas):
    h, w = img_bgr.shape[:2]
    s = min(1.0, MAX_LADO_SAIDA / max(h, w))
    vis = cv2.resize(img_bgr, None, fx=s, fy=s, interpolation=cv2.INTER_AREA) if s < 1 else img_bgr.copy()

    def P(p):
        return int(round(p[0] * s)), int(round(p[1] * s))

    if quad is not None:  # marcador: amarelo
        cv2.polylines(vis, [np.round(quad * s).astype(np.int32)], True, (0, 215, 255), 3, cv2.LINE_AA)
    if caixa is not None:  # área analisada: laranja
        cv2.rectangle(vis, P(caixa[:2]), P(caixa[2:]), (0, 140, 255), 1, cv2.LINE_AA)
    if contorno is not None:  # contorno da lesão: verde
        cv2.polylines(vis, [np.round(contorno.reshape(-1, 2) * s).astype(np.int32)], True, (0, 255, 0), 2, cv2.LINE_AA)
    if feret is not None:  # comprimento: vermelho; largura: azul
        a, b = feret["eixo_comprimento"]
        c, d = feret["eixo_largura"]
        cv2.line(vis, P(a), P(b), (0, 0, 255), 2, cv2.LINE_AA)
        cv2.line(vis, P(c), P(d), (255, 120, 0), 2, cv2.LINE_AA)
    y = 28
    for texto in linhas:  # sem acentos: a fonte do OpenCV não os desenha
        cv2.putText(vis, texto, (10, y), cv2.FONT_HERSHEY_SIMPLEX, 0.7, (0, 0, 0), 4, cv2.LINE_AA)
        cv2.putText(vis, texto, (10, y), cv2.FONT_HERSHEY_SIMPLEX, 0.7, (255, 255, 255), 2, cv2.LINE_AA)
        y += 28
    return vis


# --------------------------------------------------------------------------
# Função principal
# --------------------------------------------------------------------------
def medir(img_bgr, caixa_norm=None, heatmap=None, lado_marcador_cm=None, quad=None):
    """
    img_bgr:     imagem original (BGR).
    caixa_norm:  (x0, y0, x1, y1) entre 0 e 1, marcada pelo enfermeiro (opcional).
    heatmap:     mapa do Grad-CAM (0..1) para propor a caixa quando não houver uma.
    quad:        cantos do marcador, se já detectados.
    Devolve um dict pronto para virar JSON.
    """
    lado_cm = lado_marcador_cm or LADO_MARCADOR_CM
    h, w = img_bgr.shape[:2]
    res = {
        "status": "sem_marcador", "largura_cm": None, "comprimento_cm": None, "area_cm2": None,
        "px_por_cm": None, "avisos": [], "mensagem": "", "caixa_manual": caixa_norm is not None,
        "imagem": None,
    }

    if quad is None:
        quad = detectar_marcador(img_bgr)
    if quad is None:
        res["mensagem"] = ("Marcador de escala não encontrado na foto. Fotografe a lesão com o marcador "
                           "impresso ao lado, no mesmo plano, ou informe as medidas manualmente.")
        return res

    px_cm, razao, lado_px = escala_do_marcador(quad, lado_cm)
    res["px_por_cm"] = round(px_cm, 2)
    avisos = res["avisos"]
    if razao > LIMITE_RAZAO_INCLINACAO:
        avisos.append("Foto inclinada em relação ao plano da lesão: a medida pode ter erro. "
                      "Refaça com a câmera perpendicular.")
    if lado_px < LADO_MINIMO_MARCADOR_PX:
        avisos.append("Marcador pequeno na imagem: aproxime a câmera para medir com mais precisão.")

    if caixa_norm is not None:
        x0, y0, x1, y1 = (float(v) for v in caixa_norm)
        caixa = (min(x0, x1) * w, min(y0, y1) * h, max(x0, x1) * w, max(y0, y1) * h)
    else:
        caixa = _caixa_por_heatmap(heatmap, w, h) or _caixa_central(w, h)
    caixa = (max(0.0, caixa[0]), max(0.0, caixa[1]), min(float(w), caixa[2]), min(float(h), caixa[3]))

    def falhar(status, mensagem, contorno=None):
        res["status"], res["mensagem"] = status, mensagem
        res["imagem"] = para_data_uri(_anotar(img_bgr, quad, caixa, contorno, None, ["Lesao nao delimitada"]))
        return res

    if (caixa[2] - caixa[0]) < 0.02 * w or (caixa[3] - caixa[1]) < 0.02 * h:
        return falhar("caixa_invalida", "A área marcada é pequena demais. Marque a lesão com uma caixa maior.")

    mascara, contorno, caixa = _segmentar(img_bgr, caixa, quad)
    msg_manual = "Marque a lesão com uma caixa ou informe as medidas manualmente."
    if mascara is None:
        return falhar("lesao_nao_segmentada", "Não foi possível delimitar a lesão. " + msg_manual)

    area_px = cv2.countNonZero(mascara)
    fracao = area_px / max(1.0, (caixa[2] - caixa[0]) * (caixa[3] - caixa[1]))
    if fracao < 0.02 or fracao > 0.90:
        return falhar("lesao_nao_segmentada", "O contorno encontrado não parece ser a lesão. " + msg_manual, contorno)
    contraste = _contraste(img_bgr, mascara)
    if contraste < CONTRASTE_MINIMO:
        return falhar("lesao_nao_segmentada", "Pouco contraste entre a lesão e a pele ao redor. " + msg_manual, contorno)
    feret = _feret(contorno)
    if feret is None:
        return falhar("lesao_nao_segmentada", "Não foi possível medir o contorno. " + msg_manual, contorno)

    x, y, bw, bh = cv2.boundingRect(contorno)
    folga = 3
    if (x <= caixa[0] + folga or y <= caixa[1] + folga
            or x + bw >= caixa[2] - folga or y + bh >= caixa[3] - folga):
        avisos.append("A lesão chega à borda da área analisada: amplie a caixa para não cortar a medida.")
    if contraste < 2 * CONTRASTE_MINIMO:
        avisos.append("Contraste baixo entre a lesão e a pele: confira o contorno na imagem.")

    comp_cm = feret["comprimento_px"] / px_cm
    larg_cm = feret["largura_px"] / px_cm
    area_cm2 = area_px / px_cm ** 2
    res.update(
        status="ok",
        comprimento_cm=round(comp_cm, 1),
        largura_cm=round(larg_cm, 1),
        area_cm2=round(area_cm2, 1),
        mensagem="Medida estimada pela foto. Confira o contorno e ajuste os valores se necessário.",
        imagem=para_data_uri(_anotar(
            img_bgr, quad, caixa, contorno, feret,
            [f"Comprimento {comp_cm:.1f} cm", f"Largura {larg_cm:.1f} cm", f"Area {area_cm2:.1f} cm2"],
        )),
    )
    return res
