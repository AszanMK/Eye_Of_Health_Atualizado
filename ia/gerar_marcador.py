"""
Gera a folha A4 com marcadores ArUco (4x4, ID 0) para recortar e usar como escala nas fotos.

    python gerar_marcador.py                 # marcador de 3 cm (padrão)
    python gerar_marcador.py --lado-cm 2

Imprima em 100% (tamanho real, sem "ajustar à página") e CONFIRA com uma régua:
a linha de 10 cm da folha deve medir 10 cm, e o lado do quadrado preto deve
medir o valor impresso. Se a impressora alterar a escala, meça o quadrado e
informe o valor real em MARCADOR_LADO_CM.
"""
import argparse

import cv2
import numpy as np

DPI = 300
LARGURA, ALTURA = 2480, 3508  # A4 a 300 dpi


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("--lado-cm", type=float, default=3.0)
    ap.add_argument("--saida", default="marcador_aruco_A4.png")
    args = ap.parse_args()

    lado_px = int(round(args.lado_cm / 2.54 * DPI))
    lado_px -= lado_px % 6  # 6 módulos por lado: bordas nítidas
    lado_real = lado_px / DPI * 2.54

    dic = cv2.aruco.getPredefinedDictionary(cv2.aruco.DICT_4X4_50)
    if hasattr(cv2.aruco, "generateImageMarker"):
        marcador = cv2.aruco.generateImageMarker(dic, 0, lado_px)
    else:
        marcador = cv2.aruco.drawMarker(dic, 0, lado_px)

    margem = int(round(lado_px * 0.25))  # margem branca obrigatória em volta do marcador
    celula = lado_px + 2 * margem
    colunas, linhas = LARGURA // celula, (ALTURA - 450) // celula
    x_ini, y_ini = (LARGURA - colunas * celula) // 2, 120

    folha = np.full((ALTURA, LARGURA), 255, np.uint8)
    for r in range(linhas):
        for c in range(colunas):
            x, y = x_ini + c * celula, y_ini + r * celula
            folha[y + margem:y + margem + lado_px, x + margem:x + margem + lado_px] = marcador
            cv2.rectangle(folha, (x, y), (x + celula, y + celula), 190, 1)  # guia de corte

    fonte = cv2.FONT_HERSHEY_SIMPLEX
    base = y_ini + linhas * celula + 70
    cv2.putText(folha, f"Eye of Health - marcador de escala (ArUco 4x4, ID 0) - lado do quadrado preto = {lado_real:.2f} cm",
                (x_ini, base), fonte, 1.0, 0, 2, cv2.LINE_AA)
    cv2.putText(folha, "Imprima em 100% (tamanho real) e confira com uma regua: a linha abaixo deve medir 10 cm.",
                (x_ini, base + 50), fonte, 0.9, 0, 2, cv2.LINE_AA)
    comp10 = int(round(10 / 2.54 * DPI))
    y_linha = base + 130
    cv2.line(folha, (x_ini, y_linha), (x_ini + comp10, y_linha), 0, 4)
    for x in (x_ini, x_ini + comp10):
        cv2.line(folha, (x, y_linha - 20), (x, y_linha + 20), 0, 4)
    cv2.putText(folha, "10 cm", (x_ini + comp10 + 30, y_linha + 12), fonte, 1.0, 0, 2, cv2.LINE_AA)

    cv2.imwrite(args.saida, folha, [cv2.IMWRITE_PNG_COMPRESSION, 9])
    print(f"{args.saida}: {colunas * linhas} marcadores de {lado_real:.2f} cm. "
          f"Configure MARCADOR_LADO_CM={lado_real:.2f} (ou o valor medido com régua).")


if __name__ == "__main__":
    main()
