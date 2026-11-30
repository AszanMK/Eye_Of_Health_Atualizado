"""
Lógica da API sem dependência de FastAPI ou TensorFlow (por isso é testável sozinha).

O "motor" é qualquer objeto com o método  prever(x) -> (probabilidades, mapa_gradcam).
Em produção é o MotorTF de api.py; nos testes, um motor falso.
"""
from __future__ import annotations

import os

import cv2
import numpy as np

import medicao

# Mesma ordem do treino (pastas em ordem alfabética no flow_from_directory).
CLASSES = ["Estagio_2", "Estagio_3", "Estagio_4", "Inclassificavel"]
# Heurística: abaixo disso a tela avisa "baixa confiança". O softmax NÃO é calibrado.
LIMIAR_CONFIANCA = float(os.getenv("LIMIAR_CONFIANCA", "60"))
LADO_MAX_VISUAL = 640
MAX_BYTES = 15 * 1024 * 1024


class ErroDeEntrada(Exception):
    def __init__(self, status: int, mensagem: str):
        super().__init__(mensagem)
        self.status = status
        self.mensagem = mensagem


def ler_imagem(conteudo: bytes):
    if not conteudo:
        raise ErroDeEntrada(400, "Arquivo vazio.")
    if len(conteudo) > MAX_BYTES:
        raise ErroDeEntrada(413, "Imagem maior que 15 MB.")
    img = cv2.imdecode(np.frombuffer(conteudo, np.uint8), cv2.IMREAD_COLOR)
    if img is None:
        raise ErroDeEntrada(400, "Não foi possível ler a imagem. Use JPEG ou PNG.")
    return img


def parse_caixa(texto):
    """'x0,y0,x1,y1' (valores entre 0 e 1) -> tupla de floats, ou None se vazio."""
    if texto is None or not str(texto).strip():
        return None
    try:
        x0, y0, x1, y1 = (float(v) for v in str(texto).split(","))
    except ValueError:
        raise ErroDeEntrada(400, "Caixa inválida: use 'x0,y0,x1,y1' com valores entre 0 e 1.")
    if not all(0.0 <= v <= 1.0 for v in (x0, y0, x1, y1)) or x1 <= x0 or y1 <= y0:
        raise ErroDeEntrada(400, "Caixa inválida: valores devem estar entre 0 e 1, com x1 > x0 e y1 > y0.")
    return x0, y0, x1, y1


def reduzir(img, max_lado):
    f = min(1.0, max_lado / max(img.shape[:2]))
    if f < 1:
        img = cv2.resize(img, None, fx=f, fy=f, interpolation=cv2.INTER_AREA)
    return img, f


def preparar_entrada(img_bgr):
    """Mesmo pré-processamento do treino atual: RGB, 224x224, divisão por 255."""
    rgb = cv2.cvtColor(img_bgr, cv2.COLOR_BGR2RGB)
    rgb = cv2.resize(rgb, (224, 224))
    return np.expand_dims(rgb / 255.0, axis=0).astype(np.float32)


def sobrepor_mapa(img_bgr, mapa):
    h, w = img_bgr.shape[:2]
    m = np.clip(cv2.resize(np.asarray(mapa, np.float32), (w, h), interpolation=cv2.INTER_CUBIC), 0, 1)
    cor = cv2.applyColorMap(np.uint8(255 * m), cv2.COLORMAP_JET)
    return cv2.addWeighted(img_bgr, 0.6, cor, 0.4, 0)


def diagnosticar(conteudo: bytes, motor, versao: str) -> dict:
    img = ler_imagem(conteudo)
    quad = medicao.detectar_marcador(img)
    visual, f = reduzir(img, LADO_MAX_VISUAL)
    # O marcador é apagado antes da classificação para não influenciar o modelo.
    entrada = medicao.remover_marcador(visual, quad * f) if quad is not None else visual
    probs, mapa = motor.prever(preparar_entrada(entrada))

    detalhamento = {c: round(float(p) * 100, 2) for c, p in zip(CLASSES, probs)}
    classe = CLASSES[int(np.argmax(probs))]
    confianca = detalhamento[classe]
    return {
        "diagnostico_principal": classe,
        "confianca_porcentagem": confianca,
        "baixa_confianca": confianca < LIMIAR_CONFIANCA,
        "detalhamento": detalhamento,
        "gradcam": medicao.para_data_uri(sobrepor_mapa(visual, mapa)),
        "modelo_versao": versao,
        "medicao": medicao.medir(img, heatmap=mapa, quad=quad),
    }


def medir_foto(conteudo: bytes, caixa_texto) -> dict:
    img = ler_imagem(conteudo)
    return {"medicao": medicao.medir(img, caixa_norm=parse_caixa(caixa_texto))}
