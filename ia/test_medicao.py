"""
Testes do módulo de medição com cenas sintéticas de tamanho conhecido.
Execute:  python test_medicao.py   (ou:  pytest test_medicao.py)
"""
import cv2
import numpy as np

import medicao

PX_CM = 40          # escala da cena: 40 pixels por cm
LADO_MARCADOR = 3.0  # cm


def fazer_cena(comp_cm=5.0, larg_cm=3.0, rot_graus=30, com_marcador=True, com_lesao=True, inclinar=0.0, seed=1):
    rng = np.random.default_rng(seed)
    cena = np.full((1000, 1200, 3), (170, 190, 235), np.uint8)               # pele (BGR)
    cena = np.clip(cena + rng.normal(0, 4, cena.shape), 0, 255).astype(np.uint8)
    if com_lesao:
        a, b = comp_cm * PX_CM / 2, larg_cm * PX_CM / 2
        lesao = np.zeros(cena.shape[:2], np.uint8)
        cv2.ellipse(lesao, (480, 520), (int(a), int(b)), rot_graus, 0, 360, 255, -1)
        lesao = cv2.GaussianBlur(lesao, (5, 5), 0)
        alfa = (lesao.astype(np.float32) / 255)[..., None]
        cor = np.array((45, 45, 190), np.float32)
        cena = (cena * (1 - alfa) + cor * alfa).astype(np.uint8)
    if com_marcador:
        lado = int(LADO_MARCADOR * PX_CM)
        dic = cv2.aruco.getPredefinedDictionary(cv2.aruco.DICT_4X4_50)
        marc = cv2.aruco.generateImageMarker(dic, 0, lado)
        marc = cv2.copyMakeBorder(marc, 20, 20, 20, 20, cv2.BORDER_CONSTANT, value=255)  # margem branca
        marc = cv2.cvtColor(marc, cv2.COLOR_GRAY2BGR)
        cena[150:150 + marc.shape[0], 880:880 + marc.shape[1]] = marc
    if inclinar:
        h, w = cena.shape[:2]
        origem = np.float32([[0, 0], [w, 0], [w, h], [0, h]])
        destino = np.float32([[0, 0], [w, inclinar * h], [w, h - inclinar * h], [0, h]])
        cena = cv2.warpPerspective(cena, cv2.getPerspectiveTransform(origem, destino), (w, h),
                                   borderValue=(170, 190, 235))
    return cena


def caixa_da_lesao(comp_cm, larg_cm, folga=0.3, cx=480, cy=520, h=1000, w=1200):
    """Caixa (0..1) em volta da lesão, como o enfermeiro desenharia, com folga."""
    meia = max(comp_cm, larg_cm) * PX_CM / 2 * (1 + folga)
    return ((cx - meia) / w, (cy - meia) / h, (cx + meia) / w, (cy + meia) / h)


def resumo(r):
    return {k: v for k, v in r.items() if k != "imagem"}


def test_detecta_marcador_e_escala():
    quad = medicao.detectar_marcador(fazer_cena())
    assert quad is not None
    px_cm, razao, _ = medicao.escala_do_marcador(quad, LADO_MARCADOR)
    assert abs(px_cm - PX_CM) < 1.0 and razao < 1.05


def test_mede_lesao_com_caixa_do_enfermeiro():
    r = medicao.medir(fazer_cena(), caixa_norm=caixa_da_lesao(5.0, 3.0))
    assert r["status"] == "ok", r["mensagem"]
    assert abs(r["comprimento_cm"] - 5.0) <= 0.3, resumo(r)
    assert abs(r["largura_cm"] - 3.0) <= 0.3, resumo(r)
    assert abs(r["area_cm2"] - np.pi * 2.5 * 1.5) <= 1.0, resumo(r)
    assert r["imagem"].startswith("data:image/jpeg;base64,")


def test_mede_lesao_com_caixa_proposta_pelo_heatmap():
    cena = fazer_cena(rot_graus=-20)
    heat = np.zeros((7, 7), np.float32)
    heat[2:5, 1:4] = 1.0  # região do Grad-CAM sobre a lesão (aprox.)
    heat[3, 2] = 1.0
    r = medicao.medir(cena, heatmap=heat)
    assert r["status"] == "ok", r["mensagem"]
    assert abs(r["comprimento_cm"] - 5.0) <= 0.4 and abs(r["largura_cm"] - 3.0) <= 0.4, resumo(r)


def test_lesoes_de_tamanhos_diferentes():
    for comp, larg in [(2.0, 1.2), (4.0, 4.0), (7.0, 2.5)]:
        r = medicao.medir(fazer_cena(comp, larg, rot_graus=45), caixa_norm=caixa_da_lesao(comp, larg))
        assert r["status"] == "ok", (comp, larg, r["mensagem"])
        assert abs(r["comprimento_cm"] - comp) <= 0.35 and abs(r["largura_cm"] - larg) <= 0.35, (comp, larg, resumo(r))


def test_sem_marcador_nao_inventa_medida():
    r = medicao.medir(fazer_cena(com_marcador=False), caixa_norm=caixa_da_lesao(5.0, 3.0))
    assert r["status"] == "sem_marcador" and r["comprimento_cm"] is None and r["largura_cm"] is None


def test_pele_sem_lesao_nao_e_medida():
    r = medicao.medir(fazer_cena(com_lesao=False), caixa_norm=caixa_da_lesao(5.0, 3.0))
    assert r["status"] == "lesao_nao_segmentada", resumo(r)
    assert r["comprimento_cm"] is None


def test_foto_inclinada_gera_aviso():
    r = medicao.medir(fazer_cena(inclinar=0.2), caixa_norm=caixa_da_lesao(5.0, 3.0))
    assert any("inclinada" in a for a in r["avisos"]), resumo(r)


def test_caixa_pequena_demais():
    r = medicao.medir(fazer_cena(), caixa_norm=(0.5, 0.5, 0.505, 0.505))
    assert r["status"] == "caixa_invalida"


def test_remover_marcador_apaga_o_quadrado():
    cena = fazer_cena()
    quad = medicao.detectar_marcador(cena)
    limpa = medicao.remover_marcador(cena, quad)
    assert medicao.detectar_marcador(limpa) is None


if __name__ == "__main__":
    import time
    testes = [(n, f) for n, f in sorted(globals().items()) if n.startswith("test_")]
    falhas = 0
    for nome, fn in testes:
        t0 = time.time()
        try:
            fn()
            print(f"OK    {nome}  ({time.time() - t0:.2f}s)")
        except AssertionError as e:
            falhas += 1
            print(f"FALHA {nome}: {e}")
    print(f"\n{len(testes) - falhas}/{len(testes)} testes passaram")
    raise SystemExit(1 if falhas else 0)
