"""
API de inferência do Eye of Health (FastAPI + TensorFlow).

Rodar localmente (a partir da pasta ia/):
    set MODELO_PATH=C:\\caminho\\melhor_modelo_lesao_finetuned.keras     (Windows)
    set API_KEY=uma-chave-longa-e-secreta
    uvicorn api:app --host 127.0.0.1 --port 8000

Variáveis de ambiente: MODELO_PATH, API_KEY, MODELO_VERSAO, GRADCAM_LAYER,
LIMIAR_CONFIANCA, MARCADOR_LADO_CM, MARCADOR_ID.
"""
import hmac
import logging
import os
import threading
import time
from contextlib import asynccontextmanager
from pathlib import Path
from typing import Optional

from fastapi import Depends, FastAPI, File, Form, Header, HTTPException, UploadFile

import medicao
import servico

log = logging.getLogger("eyeofhealth.ia")

API_KEY = os.getenv("API_KEY", "")
CAMINHO_MODELO = Path(os.getenv("MODELO_PATH", "modelo/modelo.keras"))
# Última camada convolucional da MobileNetV2 (mapa 7x7). Para um mapa mais detalhado (14x14),
# experimente GRADCAM_LAYER=block_13_expand_relu.
CAMADA_CONV = os.getenv("GRADCAM_LAYER", "out_relu")


class MotorTF:
    """Carrega o modelo e devolve probabilidades + Grad-CAM numa única passagem pela rede."""

    def __init__(self, caminho: Path, camada: str):
        import tensorflow as tf  # importado aqui para o resto do módulo poder ser testado sem TF

        if not caminho.exists():
            raise RuntimeError(f"Modelo não encontrado em '{caminho}'. Defina a variável MODELO_PATH.")
        self.tf = tf
        self.modelo = tf.keras.models.load_model(caminho)
        self.grad_model = tf.keras.models.Model(
            self.modelo.inputs, [self.modelo.get_layer(camada).output, self.modelo.output]
        )
        self.trava = threading.Lock()  # uma inferência por vez (o modelo não é pensado para threads)
        data = time.strftime("%Y-%m-%d", time.localtime(caminho.stat().st_mtime))
        self.versao = os.getenv("MODELO_VERSAO") or f"{caminho.name}@{data}"

    def prever(self, x):
        tf = self.tf
        with self.trava:
            with tf.GradientTape() as fita:
                conv, previsoes = self.grad_model(tf.convert_to_tensor(x), training=False)
                idx = tf.argmax(previsoes[0])
                valor = previsoes[:, idx]
            grads = fita.gradient(valor, conv)
        pesos = tf.reduce_mean(grads, axis=(0, 1, 2))
        mapa = tf.squeeze(conv[0] @ pesos[..., tf.newaxis])
        mapa = tf.maximum(mapa, 0)
        mapa = mapa / (tf.reduce_max(mapa) + 1e-8)  # o 1e-8 evita divisão por zero
        return previsoes[0].numpy(), mapa.numpy()


motor = None


@asynccontextmanager
async def lifespan(_app: FastAPI):
    global motor
    if motor is None:
        motor = MotorTF(CAMINHO_MODELO, CAMADA_CONV)
        log.info("Modelo carregado: %s", motor.versao)
    yield


app = FastAPI(title="Eye of Health - IA", lifespan=lifespan)


def exigir_chave(x_api_key: Optional[str] = Header(default=None)):
    if API_KEY and not hmac.compare_digest(x_api_key or "", API_KEY):
        raise HTTPException(status_code=401, detail="Chave de API inválida.")


@app.get("/saude")
def saude():
    return {
        "status": "ok",
        "modelo_versao": motor.versao if motor else None,
        "marcador_lado_cm": medicao.LADO_MARCADOR_CM,
        "chave_exigida": bool(API_KEY),
    }


# Funções comuns (def, não async): o FastAPI as executa em threads e a inferência não trava o servidor.
@app.post("/diagnosticar", dependencies=[Depends(exigir_chave)])
def diagnosticar(file: UploadFile = File(...)):
    try:
        return servico.diagnosticar(file.file.read(), motor, motor.versao)
    except servico.ErroDeEntrada as e:
        raise HTTPException(status_code=e.status, detail=e.mensagem)


@app.post("/medir", dependencies=[Depends(exigir_chave)])
def medir(file: UploadFile = File(...), caixa: Optional[str] = Form(default=None)):
    try:
        return servico.medir_foto(file.file.read(), caixa)
    except servico.ErroDeEntrada as e:
        raise HTTPException(status_code=e.status, detail=e.mensagem)
