"""Testa a lógica da API com um motor falso (sem TensorFlow nem FastAPI).  python test_servico.py"""
import cv2
import numpy as np

import servico
from test_medicao import fazer_cena, caixa_da_lesao


class MotorFalso:
    def __init__(self):
        self.ultima_entrada = None

    def prever(self, x):
        self.ultima_entrada = x
        mapa = np.zeros((7, 7), np.float32)
        mapa[2:5, 1:4] = 1.0
        return np.array([0.10, 0.20, 0.60, 0.10], np.float32), mapa


def jpeg(img):
    return cv2.imencode(".jpg", img)[1].tobytes()


def test_diagnostico_completo():
    motor = MotorFalso()
    r = servico.diagnosticar(jpeg(fazer_cena()), motor, "teste@v1")
    assert r["diagnostico_principal"] == "Estagio_4" and r["confianca_porcentagem"] == 60.0
    assert r["baixa_confianca"] is False
    assert abs(sum(r["detalhamento"].values()) - 100) < 0.1
    assert r["gradcam"].startswith("data:image/jpeg;base64,") and r["modelo_versao"] == "teste@v1"
    assert r["medicao"]["status"] == "ok"
    assert motor.ultima_entrada.shape == (1, 224, 224, 3) and motor.ultima_entrada.max() <= 1.0


def test_baixa_confianca():
    class Incerto(MotorFalso):
        def prever(self, x):
            return np.array([0.30, 0.28, 0.22, 0.20], np.float32), np.ones((7, 7), np.float32)
    assert servico.diagnosticar(jpeg(fazer_cena()), Incerto(), "v")["baixa_confianca"] is True


def test_marcador_nao_chega_ao_classificador():
    com = MotorFalso(); sem = MotorFalso()
    servico.diagnosticar(jpeg(fazer_cena()), com, "v")
    servico.diagnosticar(jpeg(fazer_cena(com_marcador=False)), sem, "v")
    # com o marcador apagado, a entrada fica quase igual à da cena sem marcador
    assert np.abs(com.ultima_entrada - sem.ultima_entrada).mean() < 0.02


def test_foto_sem_marcador_ainda_classifica():
    r = servico.diagnosticar(jpeg(fazer_cena(com_marcador=False)), MotorFalso(), "v")
    assert r["medicao"]["status"] == "sem_marcador" and r["diagnostico_principal"] == "Estagio_4"


def test_entradas_invalidas():
    for conteudo, status in [(b"", 400), (b"isto nao e imagem", 400), (b"0" * (servico.MAX_BYTES + 1), 413)]:
        try:
            servico.ler_imagem(conteudo)
            assert False, "deveria falhar"
        except servico.ErroDeEntrada as e:
            assert e.status == status


def test_parse_caixa():
    assert servico.parse_caixa(None) is None and servico.parse_caixa("") is None
    assert servico.parse_caixa("0.1,0.2,0.8,0.9") == (0.1, 0.2, 0.8, 0.9)
    for ruim in ["a,b,c,d", "0.1,0.2,0.3", "0.5,0.2,0.4,0.9", "0.1,0.2,1.5,0.9"]:
        try:
            servico.parse_caixa(ruim)
            assert False, ruim
        except servico.ErroDeEntrada as e:
            assert e.status == 400


def test_medir_foto_com_caixa():
    caixa = ",".join(str(v) for v in caixa_da_lesao(5.0, 3.0))
    r = servico.medir_foto(jpeg(fazer_cena()), caixa)["medicao"]
    assert r["status"] == "ok" and abs(r["comprimento_cm"] - 5.0) <= 0.3 and r["caixa_manual"] is True


if __name__ == "__main__":
    testes = [(n, f) for n, f in sorted(globals().items()) if n.startswith("test_")]
    falhas = 0
    for nome, fn in testes:
        try:
            fn(); print("OK   ", nome)
        except AssertionError as e:
            falhas += 1; print("FALHA", nome, e)
    print(f"\n{len(testes) - falhas}/{len(testes)} testes passaram")
    raise SystemExit(1 if falhas else 0)
