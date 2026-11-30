# Eye of Health

Protótipo de Inteligência Artificial para **apoio ao enfermeiro no estadiamento de lesões por pressão (LPP)** a partir de fotografias. Trabalho de Conclusão de Curso do Bacharelado em Ciência da Computação (Centro Universitário Jorge Amado, Unijorge).

> **Aviso importante:** este é um **protótipo de pesquisa**. O classificador teve desempenho baixo na avaliação computacional (veja [Resultados e limitações](#resultados-e-limitações)) e **não deve ser usado para decisões clínicas**. A avaliação do enfermeiro prevalece sobre qualquer sugestão do sistema.

## Material de entrega

| Item | Link |
|---|---|
| Artigo (PDF) | (https://www.overleaf.com/project/6a859fdb705f014c43f323da/share#535009a53d91ed8fdf45a64d288f1ca05247a4f56cc0e9fa) |
| Modelo treinado (`modelo.keras`) | (https://drive.google.com/file/d/17tWbI9aKDKQpvmMGqZtx435gbJ5M1hYL/view?usp=sharing) |

O arquivo `modelo.keras` não está no repositório por causa do tamanho. Depois de baixá-lo, salve-o em **`ia/modelo/modelo.keras`** (crie a pasta `modelo`).

## O que o sistema faz

- **Login com JWT** (sessão de 2 horas) e **cadastro e busca de pacientes** em PostgreSQL. O CPF é mascarado nas respostas da API.
- **Análise de fotografia da lesão:** sugestão de classe (Estágio 2, 3, 4 ou Não Classificável) com a pontuação de cada classe, mapa de calor **Grad-CAM** e aviso de baixa confiança.
- **Medição automática** de comprimento, largura e área com um **marcador ArUco** de tamanho conhecido e segmentação **GrabCut**. O enfermeiro pode marcar a área da lesão e corrigir os valores. A profundidade **não é estimada** (foto 2D): é informada pelo profissional.
- **Registro do enfermeiro** (estágio avaliado, medidas, profundidade e características), o que mantém o profissional como responsável pela decisão (Human-in-the-Loop).
- **Relatório de Enfermagem em PDF** (impressão do navegador) e **histórico de análises** por paciente.

## Arquitetura

```
Navegador ──► React + Vite (:5173) ──► Spring Boot (:8080) ──► PostgreSQL (:5432)
                                              │
                                              └──► FastAPI + TensorFlow + OpenCV (:8000)
```

| Pasta | Tecnologia | Porta | Função |
|---|---|---|---|
| `eye-of-health-front/` | React, Vite, Bootstrap | 5173 | Interface do enfermeiro |
| `backend/` | Java 21, Spring Boot 4, Spring Security, JPA | 8080 | Autenticação, pacientes, análises e arquivos |
| `ia/` | Python, FastAPI, TensorFlow (MobileNetV2), OpenCV | 8000 | Classificação, Grad-CAM e medição |
| (serviço) | PostgreSQL | 5432 | Banco de dados |

Fluxo de uma análise: o front envia a foto ao backend (com o token JWT); o backend valida a imagem e a repassa à API de IA; a IA devolve a classe sugerida, o Grad-CAM e a medição; o backend grava tudo ligado ao paciente e ao enfermeiro; o front exibe o resultado e o enfermeiro registra a própria avaliação.

## Pré-requisitos

- **Python 3.10 a 3.12** (3.13 ou mais novo pode não ser compatível com o TensorFlow)
- **Java 21**
- **Node.js 18 ou superior** e npm
- **PostgreSQL** em execução (padrão: `127.0.0.1:5432`, banco `postgres`, usuário `postgres`)
- O arquivo `modelo.keras` (link acima)

## Como executar

Os comandos abaixo são para **Windows (PowerShell)**. Cada programa roda em um terminal separado, e as variáveis de ambiente valem só para o terminal em que foram definidas.

### 1. Clonar

```powershell
git clone https://github.com/AszanMK/Eye_Of_Health_Atualizado.git
cd Eye_Of_Health_Atualizado
```

### 2. API de IA (Python), porta 8000

```powershell
cd ia
python -m venv .venv
.venv/Scripts/Activate.ps1
pip install -r requirements.txt
```

Coloque o modelo em `ia/modelo/modelo.keras` e suba a API:

```powershell
$env:API_KEY = 'uma-chave-secreta-qualquer'
uvicorn api:app --host 127.0.0.1 --port 8000
```

Confira em http://localhost:8000/saude (mostra a versão do modelo). A documentação interativa está em http://localhost:8000/docs.

### 3. Backend (Java), porta 8080

Em outro terminal:

```powershell
cd backend
$env:DB_PASSWORD = 'senha-do-seu-postgres'
$env:JWT_SECRET  = 'uma-frase-aleatoria-com-32-ou-mais-caracteres'
$env:IA_API_KEY  = 'uma-chave-secreta-qualquer'   # igual ao API_KEY da IA
$env:IA_API_URL  = 'http://localhost:8000'
./mvnw.cmd spring-boot:run
```

As tabelas são criadas automaticamente na primeira execução. Deu certo quando aparecer `Started BackendApplication`.

### 4. Front (React), porta 5173

Em outro terminal:

```powershell
cd eye-of-health-front
npm install
npm run dev
```

Abra http://localhost:5173.

### 5. Acesso de teste

No perfil de desenvolvimento (padrão), o sistema cria **um usuário de teste** quando a tabela de usuários está vazia:

- **Login:** `enfermeiro@eyeofhealth.com`
- **Senha:** `123456`

Esse usuário existe apenas para avaliação do protótipo. Em produção, use `SPRING_PROFILES_ACTIVE=prod` (o usuário não é criado).

### Mac e Linux

- Ambiente virtual: `source .venv/bin/activate`
- Variáveis: `export NOME='valor'`
- Backend: `./mvnw spring-boot:run`

## Medição automática (marcador de escala)

Uma foto 2D não tem escala. Por isso a medição usa um **marcador ArUco** (4x4, ID 0) impresso, de lado conhecido, ao lado da lesão e no mesmo plano.

1. Imprima `ia/marcador_aruco_3cm_A4.png` em papel A4, em **tamanho real** (100%, sem ajustar à página).
2. **Meça com uma régua** o lado do quadrado preto. O ideal é 3,0 cm; se medir outro valor, defina `MARCADOR_LADO_CM` (por exemplo, `$env:MARCADOR_LADO_CM = '2.9'`) antes de subir a API.
3. Recorte um marcador deixando a margem branca em volta e fotografe a lesão de frente, com boa luz, com o marcador ao lado.
4. O sistema detecta o marcador (escala em pixels por centímetro), delimita a lesão e mede o **comprimento** (maior diâmetro) e a **largura** (maior extensão perpendicular). Se o contorno não estiver bom, use **Ajustar a área da lesão** e arraste uma caixa sobre a lesão.

Limites: lesão e marcador devem estar no mesmo plano. Superfícies curvas e fotos inclinadas geram erro (o sistema avisa quando o marcador aparece deformado). Sem marcador, não há medição automática e os valores são digitados.

## Variáveis de ambiente

| Componente | Variável | Obrigatória | Descrição |
|---|---|---|---|
| Backend | `DB_PASSWORD` | Sim | Senha do PostgreSQL |
| Backend | `JWT_SECRET` | Sim | Segredo do JWT (32 caracteres ou mais) |
| Backend | `IA_API_KEY` | Se a IA exigir chave | Igual ao `API_KEY` da IA |
| Backend | `IA_API_URL` | Não | Padrão `http://localhost:8000` |
| Backend | `DB_HOST`, `DB_PORT`, `DB_NAME`, `DB_USER` | Não | Padrão `127.0.0.1`, `5432`, `postgres`, `postgres` |
| Backend | `CORS_ORIGINS` | Não | Padrão `http://localhost:5173,http://localhost:5174` |
| Backend | `UPLOADS_DIR` | Não | Pasta das imagens (padrão `uploads`) |
| IA | `API_KEY` | Recomendada | Chave exigida no cabeçalho `X-API-Key` |
| IA | `MODELO_PATH` | Não | Padrão `modelo/modelo.keras` |
| IA | `MARCADOR_LADO_CM` | Não | Lado real do marcador impresso (padrão 3.0) |
| IA | `LIMIAR_CONFIANCA` | Não | Abaixo disso, avisa baixa confiança (padrão 60) |
| Front | `VITE_API_URL` | Não | Padrão `http://localhost:8080` (arquivo `.env`) |

## API (resumo)

**Backend** (exige `Authorization: Bearer <token>`, exceto o login):

| Método e rota | Função |
|---|---|
| `POST /auth/login` | Login; devolve o token |
| `GET /api/pacientes?busca=` e `POST /api/pacientes` | Buscar e cadastrar pacientes |
| `POST /api/analise/imagem` | Enviar foto (`file`, `pacienteId`) e analisar |
| `POST /api/analise/{id}/medicao` | Medir de novo dentro da caixa marcada |
| `PUT /api/analise/{id}/avaliacao` | Salvar a avaliação do enfermeiro |
| `GET /api/analise/paciente/{id}` | Histórico do paciente |
| `GET /api/analise/{id}/imagem`, `/heatmap`, `/medicao` | Imagens da análise |

**IA** (cabeçalho `X-API-Key`): `GET /saude`, `POST /diagnosticar` e `POST /medir`.

## Testes automatizados

```powershell
cd ia
python test_medicao.py     # 9 testes de medição com imagens sintéticas
python test_servico.py     # 7 testes da lógica da API (com um motor falso)
```

## Segurança e privacidade

- Segredos (senha do banco, JWT, chave da IA) vêm de **variáveis de ambiente**, e não do código. O sistema não inicia sem `JWT_SECRET`.
- Todas as rotas, exceto o login, exigem token. Token inválido ou expirado devolve 401.
- As imagens só são servidas por rotas autenticadas; a API não expõe caminhos de arquivos do servidor.
- Imagens enviadas são validadas pelos bytes (JPEG ou PNG), com limite de 10 MB e nome gerado pelo servidor.
- O repositório **não contém dados de pacientes**, e a pasta `uploads/` fica fora do Git. Em uso real, dados de saúde são dados pessoais sensíveis (LGPD) e exigem os cuidados e as aprovações correspondentes.

## Resultados e limitações

- O modelo (MobileNetV2 com transferência de aprendizado) foi treinado com **119 imagens** do repositório público Medetec, em 4 classes (Estágios 2, 3, 4 e Não Classificável). A avaliação usou **22 imagens**: acurácia de **32%** (IC 95%: 16 a 53%), abaixo da proporção da classe majoritária (45%), sem nenhum acerto no Estágio 2.
- Os rótulos foram derivados de descritores textuais por script, **sem validação de enfermeiro estomaterapeuta**, e **não houve conjunto de teste independente**.
- **Estágio 1 e lesão tissular profunda não foram modelados** (limitação do conjunto de dados), e não existe classe "fora do escopo": qualquer imagem recebe uma das 4 classes.
- O valor de confiança exibido vem do softmax e **não é uma probabilidade calibrada**.
- A **medição pela foto não foi validada** contra medidas manuais em lesões reais. A **profundidade não é estimada**.
- Conclusão do artigo: a arquitetura de software é viável, mas o classificador **não é adequado ao uso clínico**. O trabalho deve ser lido como uma linha de base técnica.

## Estrutura do repositório

```
.
├── backend/                 # Spring Boot (controller, dto, model, repository, security, service)
├── eye-of-health-front/     # React + Vite
├── ia/                      # API FastAPI, medição, testes e marcador_aruco_3cm_A4.png
├── .gitignore
└── README.md
```

## Solução de problemas

- **`Could not resolve placeholder 'DB_PASSWORD'` (ou `JWT_SECRET`):** a variável não foi definida **no mesmo terminal** em que o backend foi iniciado.
- **`password authentication failed`:** senha do PostgreSQL incorreta em `DB_PASSWORD`.
- **`Modelo não encontrado`:** confira se o arquivo está em `ia/modelo/modelo.keras` e se a API foi iniciada de dentro da pasta `ia`.
- **Erro ao carregar o modelo:** a versão do TensorFlow/Keras deve ser a mesma usada no treinamento (veja `ia/requirements.txt`).
- **Mensagem "Motor de IA indisponível":** a API Python não está rodando, ou `IA_API_URL` / a chave estão diferentes.
- **Erro de CORS no navegador:** se o front não abrir na porta 5173, defina `CORS_ORIGINS` com o endereço usado e reinicie o backend.
- **"Marcador de escala não encontrado":** confira a margem branca em volta do marcador, a nitidez da foto e se ele aparece inteiro.

## Autoria, dados e licença

**Autor:** Breno Oliveira Moreno, Bacharelado em Ciência da Computação, Centro Universitário Jorge Amado (Unijorge), Salvador, BA. A orientação consta no artigo.

**Dados:** as imagens do repositório Medetec (<http://www.medetec.co.uk/files/medetec-image-databases.html>) usadas no treinamento **não estão incluídas** neste repositório. Nenhum dado de paciente foi coletado.

**Licença:** projeto acadêmico, disponibilizado para avaliação. Não há licença de reutilização definida.
