# Sistema Delivery — Domínio de Logística (Equipe 4)

Domínio de **Logística** do sistema de delivery desenvolvido na disciplina de **Integração de Sistemas — 2026.2**.

Este repositório concentra **3 microsserviços independentes**, cada um com seu próprio projeto Spring Boot, `Dockerfile` e banco de dados, integrados aos demais domínios exclusivamente via **HTTP**.

---

## Links do Projeto

| Item | Link |
|------|------|
| Documento de requisitos, integração e diagrama de interação | [Google Docs](https://docs.google.com/document/d/1cTmyvEhYWWtLpTlg_qPy8_X4fBsfC15etOM6hV-Cf4g/edit?usp=drivesdk) |
| Repositório | https://github.com/Glauco-Siq/IS_delivery_logistica |
| **Swagger — Despacho** (o que as outras equipes chamam) | https://logistica-despacho.onrender.com/swagger-ui.html (local: http://localhost:8012/swagger-ui.html) |
| Swagger — Frota | https://logistica-frota.onrender.com/swagger-ui.html (local: http://localhost:8010/swagger-ui.html) |
| Swagger — Tracking | https://logistica-tracking.onrender.com/swagger-ui.html (local: http://localhost:8011/swagger-ui.html) |
| Front da Logística | https://logistica-front.onrender.com |

As outras equipes só precisam chamar o **Despacho**: o Swagger dele separa as rotas por quem chama
(Pedidos, fronts e uso interno), com exemplos de corpo e as respostas de erro. No Render os serviços
dormem quando ficam parados: a primeira chamada pode levar até 1 minuto.

---

## Serviços do Domínio

| Serviço | Porta | Responsabilidade |
|---------|-------|------------------|
| **Frota** | 8010 | Cadastro e gestão de entregadores, status de disponibilidade (disponivel/ocupado/inativo) |
| **Tracking** | 8011 | Rastreamento da entrega, registro e consulta de coordenadas, histórico de posições |
| **Despacho** | 8012 | Cálculo de frete e alocação do entregador ao pedido aprovado |

> As portas acima são a reserva da Equipe 4 na faixa `80xx`. Ajuste conforme o alinhamento final da turma.

### Fluxo de integração

```text
Checkout (Eq. 3) ──POST /despachos──▶ Despacho ──reserva entregador──▶ Frota
                                         │
                                         ├──endereço do restaurante──▶ Restaurantes (Eq. 2)
                                         │
                                         └──abre rastreio──▶ Tracking ──status──▶ Pedidos (Eq. 3)
                                                                     └──aviso───▶ Notificações (Eq. 5)

Todos os serviços validam o JWT emitido pela Autenticação (Eq. 1).
```

**Dependências de entrada (quem nos chama):**
- Equipe 3 (Checkout/Pedidos) → solicita cálculo de frete e despacho, mandando o endereço do
  cliente (em coordenadas ou em texto).

**Dependências de saída (quem chamamos):**
- Equipe 1 (Autenticação/Autorização) → validação de token JWT e permissões.
- Equipe 2 (Catálogo/Restaurantes) → endereço de origem do restaurante.
- Equipe 3 (Pedidos) → atualização de status da entrega.
- Equipe 5 (Notificações) → aviso de "entregador a caminho" / "pedido entregue".

---

## Padrões de Integração

Seguimos os padrões combinados com a turma:

- Rotas e JSON em português, sem acento; rotas no plural com prefixo `/api/v1`; campos em `snake_case`
- Erros sempre no formato `{"erro": true, "mensagem": "..."}` com o status HTTP correto
- Datas em ISO 8601 UTC (`2026-11-20T14:30:00Z`); dinheiro em centavos inteiros (`2590`)
- JWT no header `Authorization: Bearer <token>`
- Header `X-Correlation-Id` repassado em toda chamada entre serviços
- Toda chamada entre serviços tem tempo limite (no Despacho: 3 s para conectar e 10 s para responder, ajustáveis com `HTTP_TIMEOUT_CONEXAO` e `HTTP_TIMEOUT_LEITURA`) e aparece no console com o `correlationId` (RNF-06)
- CORS: os 3 serviços aceitam chamadas do navegador vindas das origens em `CORS_ORIGENS` (separadas por vírgula; aceita padrões como `https://*.onrender.com`). O padrão é o front local, `http://localhost:5173`

| HTTP | Quando usar |
|------|-------------|
| 400 | JSON malformado ou campo com tipo/formato inválido |
| 401 | Token ausente, inválido ou expirado |
| 403 | Token válido, mas sem permissão (RBAC) |
| 404 | Recurso inexistente |
| 409 | Conflito de estado (ex.: entregador já está em entrega) |
| 422 | Regra de negócio violada (ex.: nenhum entregador disponível) |
| 500 | Erro interno |
| 503 | Serviço de outra equipe fora do ar |
| 504 | Serviço de outra equipe não respondeu a tempo |

---

## Endpoints Principais

Todas as rotas abaixo têm o prefixo `/api/v1`.

### Frota — `:8010`
| Método | Rota | Descrição |
|--------|------|-----------|
| Método | Rota | Quem pode (com token) | Descrição |
|--------|------|-----------------------|-----------|
| GET | `/entregadores` | ADMIN, Despacho | Lista entregadores (filtro opcional `?status=disponivel`) |
| GET | `/entregadores/{id}` | ADMIN, o próprio entregador | Detalha entregador; se o id ainda não está na Frota, importa da Identidade |
| PATCH | `/entregadores/{id}/status` | ADMIN, Despacho, o próprio entregador | Altera status: corpo `{"status": "disponivel"}` ou só `"disponivel"` |
| POST | `/entregadores` | ADMIN | Cadastro manual (normalmente desnecessário: ver importação abaixo) |
| PUT | `/entregadores/{id}` | ADMIN | Atualiza dados (`nome`, `telefone`, `veiculo`; `placa` opcional) |
| DELETE | `/entregadores/{id}` | ADMIN | Inativa o entregador (exclusão lógica, mantém o histórico) |
| GET | `/saude` | público | Saúde do serviço e do banco (sem prefixo `/api/v1`) |

#### Integração com a Identidade (Equipe 1)

- **Token de usuário:** a Frota valida online o `Authorization: Bearer <token>` em
  `POST /v1/tokens/validar` do RBAC e usa `conta_id` e `role`. Token recusado → 401;
  papel sem permissão → 403; RBAC/Auth fora do ar → 503 (falha fechada).
  - `ENTREGADOR`: só o próprio cadastro (`conta_id` = id do entregador) e só pode se colocar
    como `disponivel` ou `inativo` (`ocupado` é do Despacho).
  - `ADMIN`: todas as rotas. `CLIENTE` e `LOJA`: 403.
- **Dados do entregador (M2M):** o cadastro é da Identidade. Na primeira vez que a Frota vê um
  id (GET ou PATCH de status), ela pega um token M2M no Auth (cliente `logistica_frota`, escopo
  `entregadores:ler_integracao`), consulta `GET /v1/integracoes/logistica/entregadores/{id}` no Perfis
  e guarda só `id`, `nome`, `telefone`, `veiculo`, `placa` e `criadoEm` (data de criação do perfil).
  O entregador nasce `inativo` e entra na fila do Despacho quando fica `disponivel`.
  Não existe na Identidade → 404; Perfis/Auth fora do ar → 503.
- **Status operacional** (`disponivel`/`ocupado`/`inativo`) é só da Frota, separado da situação
  cadastral da conta na Identidade.

| Variável | Padrão | Uso |
|----------|--------|-----|
| `IDENTIDADE_M2M_CLIENT_SECRET` | vazio | Segredo do `logistica_frota`. **Só no `.env` ou no ambiente, nunca no Git.** Vazio = importação desligada |
| `FROTA_EXIGIR_TOKEN` | `true` (`false` no compose) | `true`: toda rota `/api/**` exige token. `false`: aceita chamadas sem token (o Despacho ainda chama assim), mas quem manda token é validado |
| `IDENTIDADE_AUTH_URL`, `IDENTIDADE_RBAC_URL`, `IDENTIDADE_PERFIS_URL` | URLs de staging no Render | Endereços da Identidade |
| `IDENTIDADE_TIMEOUT_CONEXAO`, `IDENTIDADE_TIMEOUT_LEITURA` | `5s`, `40s` | Tempo limite das chamadas (o Render demora para acordar) |

Status do entregador: `disponivel`, `ocupado`, `inativo` (a entrada aceita maiúsculas).
O `PATCH .../status` devolve **409** quando a transição é proibida: ocupar quem já está
`ocupado` (o Despacho tenta o próximo), ocupar um `inativo` ou inativar quem está em entrega.

### Tracking — `:8011`
| Método | Rota | Quem pode | Descrição |
|--------|------|-----------|-----------|
| POST | `/rastreios` | sem token (Despacho) | Abre o rastreio quando o entregador é alocado |
| POST | `/entregas/{despachoId}/localizacoes` | ENTREGADOR | Registra a posição do entregador (a hora é a do servidor) |
| GET | `/entregas/{despachoId}/localizacao` | CLIENTE, LOJA, ADMIN | Última posição |
| GET | `/entregas/{despachoId}/rastreamento` | CLIENTE, LOJA, ADMIN | Histórico de posições, da mais antiga para a mais nova |
| GET | `/saude` | sem token | Saúde do serviço e do banco (sem prefixo `/api/v1`) |

As rotas de `/entregas` validam o token no RBAC da Identidade (`IDENTIDADE_RBAC_URL`) e
conferem a role: sem token → 401; role errada → 403. `TRACKING_EXIGIR_TOKEN` liga a regra:
`true` no Render, `false` no `docker compose` (como `FROTA_EXIGIR_TOKEN` na Frota), para a
demonstração e a coleção do Postman rodarem sem login.

Quem chama com token:
- **Front da Logística**: o entregador manda a posição com o próprio token; no acompanhamento,
  o front manda o token de quem está logado para o Despacho.
- **Despacho**: no `GET /despachos/rastreio`, repassa o `Authorization` que recebeu **só para o
  Tracking** (última posição). A Frota é chamada sem ele: com o token de um CLIENTE ela
  responderia 403 e o nome do entregador sumiria.

### Despacho — `:8012`
| Método | Rota | Descrição |
|--------|------|-----------|
| POST | `/fretes/calcular` | Calcula frete (retorno em centavos), por endereços ou coordenadas |
| POST | `/despachos` | Aloca entregador para um pedido aprovado, por endereços ou coordenadas (`pedido_id` em texto; `cliente_id` opcional) |
| GET | `/despachos/{id}` | Consulta despacho |
| GET | `/despachos?pedido_id=` | Consulta despacho pelo pedido |
| GET | `/despachos/rastreio?pedido_id=` | Resumo para o front: entregador, posição, progresso (0 a 1) e tempo estimado |
| GET | `/despachos/atual?entregador_id=` | Entrega em andamento do entregador (alocado, coletado ou em rota); 404 se ele estiver livre |
| PATCH | `/despachos/{id}/status` | Avança o status: `{"status": "coletado" \| "em_rota" \| "entregue"}` |
| PATCH | `/despachos/{id}/cancelar` | Cancela e libera o entregador |
| GET | `/saude` | Saúde do serviço e do banco (sem prefixo `/api/v1`) |

Ao chegar em `entregue`, o Despacho libera o entregador na Frota e publica `entrega.concluida`
em Notificações (Equipe 5, `POST /v1/eventos`), que manda o e-mail para o cliente. O evento só
sai se o despacho tiver `cliente_id`. Variáveis: `NOTIFICACOES_SERVICE_URL` (padrão
`http://localhost:8014`), `IDENTIDADE_SERVICE_URL` (padrão `http://localhost:8001`, de onde vem
o token) e `NOTIFICACOES_HABILITADO` (`false` desliga o envio).

### Contrato com Pedidos (Equipe 3)

Pedidos chama o Despacho em dois momentos. Não precisa de token. Em produção (staging):
`https://logistica-despacho.onrender.com`.

**1. No checkout**: calcular o frete para mostrar ao cliente.

```http
POST /api/v1/fretes/calcular
{
  "restauranteId": "7",
  "enderecoDestino": "Rua Dom José, 100, Centro, Garanhuns, PE"
}
```

Resposta `200`: `{"distanciaMetros": 1840, "freteCentavos": 776}`.

**2. Quando o pedido for aprovado**: criar a entrega.

```http
POST /api/v1/despachos
{
  "pedidoId": "PED-123",
  "clienteId": "<sub do token do cliente>",
  "restauranteId": "7",
  "enderecoDestino": "Rua Dom José, 100, Centro, Garanhuns, PE"
}
```

Resposta `201` com `id`, `entregadorId`, `status` (`alocado`), coordenadas, distância e frete.

- **Loja (origem)**: como combinado com Pedidos, basta o `restauranteId`. O Despacho busca no
  Catálogo (Equipe 2) onde fica o restaurante (coordenadas ou endereço). Ainda dá para mandar
  `enderecoOrigem` ou as coordenadas; nesse caso o Catálogo não é consultado.
- **Cliente (destino)**: texto com rua, número, bairro, cidade e UF, **sem complemento**, ou
  coordenadas (`latitudeDestino`/`longitudeDestino`); se vierem os dois, valem as coordenadas.
- Os nomes em snake_case (`pedido_id`, `cliente_id`, `restaurante_id`, `endereco_origem`,
  `endereco_destino`) também são aceitos.
- **Idempotência**: mandar de novo o mesmo `pedidoId` devolve o despacho que já existe, sem
  alocar outro entregador.
- **`clienteId`**: é o que permite avisar o cliente quando a entrega é concluída (Notificações,
  Equipe 5). Sem ele a entrega funciona, mas o e-mail não sai.
- **Geocoding**: o texto vira latitude e longitude no [Nominatim](https://nominatim.org/)
  (OpenStreetMap), procurando só no Brasil (`GEOCODING_PAISES`, padrão `br`). Só o texto do
  endereço sai do Despacho (nem nome, nem id do cliente, nem pedido), e o endereço e as
  coordenadas achadas não vão para o log. O Nominatim público aceita 1 consulta por segundo: o
  Despacho espera a vez e guarda em memória os últimos 500 endereços achados, então o frete e o
  despacho do mesmo pedido fazem uma busca só.
- **Distância**: em linha reta (Haversine) entre os dois pontos, não pelo trajeto nas ruas.

| Status | Quando | O que Pedidos faz |
|--------|--------|-------------------|
| 400 | Faltou o `pedidoId`, ou um ponto sem coordenadas nem endereço | Corrigir a chamada |
| 422 | `Não foi possível localizar o endereço de origem/destino` | Pedir para o cliente (ou a loja) corrigir o endereço |
| 422 | `Restaurante não encontrado no Catálogo` ou `O Catálogo não informou o endereço do restaurante` | Conferir o `restauranteId` / avisar o Catálogo |
| 422 | `Nenhum entregador disponível no momento` | Tentar de novo depois |
| 503 | A Frota ou o Catálogo não responderam | Tentar de novo depois; nada foi gravado |

O Despacho consulta o serviço de **Restaurantes** do Catálogo
([CatalogosDelivery](https://github.com/MarcusV4/CatalogosDelivery)): `GET /api/restaurantes/{id}`,
público (sem token). O endereço vem nos campos `logradouro`, `numero`, `bairro`, `cidade` e `estado`
e vai para o geocoding (sem complemento e sem CEP). URL em `CATALOGO_SERVICE_URL`: o Despacho
rodando direto na máquina usa `http://localhost:8004`; o `docker-compose.yml` e o `render.yaml`
apontam para o staging, `https://catalogo-restaurantes.onrender.com`. Com o Catálogo rodando na
sua máquina, ponha `CATALOGO_SERVICE_URL=http://host.docker.internal:8004` no `.env`. Sem um
Catálogo acessível, pedido que vem só com `restauranteId` recebe 503.

Em aberto com a Equipe 3: em que momento exato o despacho é chamado (quando o pedido vira `pago`?)
e de onde vem o endereço de entrega do cliente, que hoje não existe no pedido nem no checkout.

### Integração com as outras equipes

| Equipe | Repositório | Como a Logística participa |
|--------|-------------|----------------------------|
| 2 Catálogo | [CatalogosDelivery](https://github.com/MarcusV4/CatalogosDelivery) | Despacho busca o endereço da loja em `GET /api/restaurantes/{id}` (Restaurantes, porta 8004) |
| 3 Pedidos | [Checkout](https://github.com/LKS-16/Checkout) | Chama `POST /fretes/calcular` no checkout e `POST /despachos` na aprovação (contrato acima) |
| 5 Financeiro | [delivery-financeiro](https://github.com/OcimarSchroederJR/delivery-financeiro) | Despacho publica `entrega.concluida` em Notificações |
| Front (Zeppel) | [delivery-front](https://github.com/joaogabrielarj/delivery-front) | Tela do pedido usa `GET /despachos/rastreio` |
| Front da Logística | repositório próprio (`logistica-front`) | Telas do entregador, do acompanhamento do cliente e do admin da frota, com login pela Identidade |

Para rodar junto com o Financeiro, suba o deles com os mocks e **pare o mock da Logística**, que
também usa a porta 8010: `docker compose --profile mocks up -d --build` e depois
`docker compose stop mock-logistica`. Os mocks de Identidade (8001) e Pedidos (8008) continuam no ar.

---

## Como Rodar

Pré-requisito: Docker instalado.

```bash
# uma vez por máquina: rede compartilhada com as outras equipes
docker network create delivery-net

# segredo M2M da Frota (recebido por canal privado) no .env, que fica fora do Git
cp .env.example .env   # e preencha IDENTIDADE_M2M_CLIENT_SECRET

# sobe os 3 serviços + bancos
docker compose up --build
```

Health check: `GET /saude` em cada serviço (`http://localhost:8010/saude`, `:8011/saude`, `:8012/saude`).
Responde `{"servico": "...", "status": "UP", "banco": "UP", ...}`, ou **503** se o banco estiver fora do ar.

Para ver as chamadas entre os serviços durante a demonstração (RNF-06):

```bash
docker compose logs -f despacho frota tracking
```

Cada chamada aparece nos dois lados com o mesmo `correlationId`: no Despacho como
`Despacho consultando API de Frota: PATCH /api/v1/entregadores/{id}/status [correlationId=...]`
e na Frota como `Frota recebeu PATCH /api/v1/entregadores/{id}/status`. Para testar a resiliência,
`docker compose stop frota`: o `POST /despachos` responde **503** `Frota indisponível no momento`
em cerca de 3 s e o Despacho continua no ar.

### Demonstração com o Postman

A coleção [`docs/postman/logistica.postman_collection.json`](docs/postman/logistica.postman_collection.json)
reproduz o fluxo da seção 10 do documento, com testes automáticos em cada requisição.

1. Suba a stack (`docker compose up -d --build`) e espere o `/saude` dos 3 serviços.
2. No Postman: **Import** → escolha o arquivo. As URLs ficam nas variáveis da coleção
   (`frotaUrl`, `trackingUrl`, `despachoUrl`, por padrão `localhost:8010/8011/8012`).
3. Clique com o botão direito na coleção → **Run collection** → **Run**.

| Pasta | O que mostra |
|---|---|
| 1. Saúde | `GET /saude` dos 3 serviços |
| 2. Fluxo da entrega | entregador na Frota → frete → despacho (Frota marca ocupado, Tracking abre o rastreio) → reenvio idempotente → coletado → em rota → posições no Tracking → tela de acompanhamento → entregue (entregador volta a disponível) |
| 3. Cancelamento e ordem dos status | voltar status dá 409, cancelar libera o entregador, cancelar de novo dá 409 |
| 4. Erros de validação | JSON inválido, campos ausentes, id inexistente, latitude fora da faixa, telefone repetido |
| 5. Resiliência | só roda com um serviço parado (senão é pulada): Frota parada → 503 em ~3 s; Tracking parado → despacho criado mesmo assim |
| 6. Contrato com Pedidos | as chamadas da Equipe 3 com endereços em texto: frete no checkout, endereço não localizado → 422, despacho na aprovação e reenvio sem duplicar (precisa de internet para o OpenStreetMap) |

Ids, telefones e `pedidoId` são gerados a cada execução, então a coleção pode rodar várias vezes
no mesmo banco. Cada requisição manda um `X-Correlation-Id` novo (`postman-...`), que aparece no
console do Postman e nos logs (`docker compose logs despacho frota | grep postman-...`).

A coleção é feita para o `docker compose`, onde Frota e Tracking aceitam chamadas sem token. No
Render o Tracking exige token: lá as requisições de posição da pasta 2 e a de latitude fora da
faixa da pasta 4 respondem 401. É a autenticação funcionando, não um erro.

Pela linha de comando, com o [newman](https://www.npmjs.com/package/newman):

```bash
npx newman run docs/postman/logistica.postman_collection.json
```

Para a pasta 5, pare o serviço antes (`docker compose stop frota`), rode só ela com
`--folder "5. Resiliência (pare um serviço antes)"` e depois `docker compose start frota`.
O newman lista a checagem de saúde do serviço parado como `Error`: é esperado, é ela que decide
se a requisição roda.

Para rodar contra o Render, troque as três URLs nas variáveis da coleção (ou crie um ambiente no
Postman com `frotaUrl`, `trackingUrl` e `despachoUrl`). No newman:
`--env-var frotaUrl=https://logistica-frota.onrender.com` (e o mesmo para as outras duas).

### Deploy no Render

O [`render.yaml`](render.yaml) na raiz é um *Blueprint*: cria de uma vez os 3 serviços (Docker) e
um Postgres, todos no plano gratuito, na região `virginia`.

1. Escolha a branch que vai para o ar: a `develop` (a `main` está desatualizada). Todo push nela
   refaz o deploy do serviço que mudou (`buildFilter` por pasta).
2. Crie a conta no [Render](https://render.com) entrando com o GitHub. O Render precisa enxergar
   o repositório: se ele não aparecer na lista, o dono (Glauco) autoriza o app do Render no GitHub
   ou cria o Blueprint e adiciona vocês ao *workspace*.
3. **New → Blueprint**, escolha o repositório e a branch. O Render mostra o banco `logistica-db`
   e os serviços `logistica-frota`, `logistica-tracking` e `logistica-despacho`.
4. O Render pede o valor de `IDENTIDADE_M2M_CLIENT_SECRET`: cole o segredo M2M que a Identidade
   passou por canal privado. Ele fica só no Render, nunca no Git.
5. **Apply**. O primeiro build de cada serviço leva alguns minutos (o Maven roda dentro do Docker).
6. Confira os endereços dos serviços no painel. Se a Frota ou o Tracking não ficaram em
   `https://logistica-frota.onrender.com` e `https://logistica-tracking.onrender.com` (o Render
   acrescenta um sufixo quando o nome já existe), corrija `FROTA_SERVICE_URL` e
   `TRACKING_SERVICE_URL` em **logistica-despacho → Environment**.
7. Teste o `/saude` dos três e rode a coleção do Postman com as URLs do Render.

O que muda no Render (perfil Spring `render`, em `application-render.properties`):

| Limite do plano gratuito | Como foi resolvido |
|---|---|
| Só 1 Postgres gratuito por conta | Os 3 serviços usam o mesmo banco, cada um no seu schema (`frota`, `tracking`, `despacho`), criado sozinho na primeira conexão |
| Serviço gratuito não recebe tráfego da rede interna | O Despacho chama a Frota e o Tracking pelas URLs públicas |
| O front fica em outro endereço | `CORS_ORIGENS` libera `https://logistica-front.onrender.com` nos 3 serviços (corrija se o front ganhar outro endereço) |
| A porta é definida pelo Render | `server.port=${PORT}` |
| 512 MB de RAM e 0,1 CPU | `JAVA_TOOL_OPTIONS` ajusta a JVM; cada serviço usa perto de 230 MB |
| Sem acesso por 15 min o serviço dorme e leva ~2 min para subir | O Despacho espera até 120 s pela Frota e pelo Tracking (`HTTP_TIMEOUT_LEITURA`); o padrão local continua 10 s |

**Antes da demonstração**, acorde tudo (inclusive a Identidade, que também está no Render) e
espere os três responderem `UP`:

```bash
for s in frota tracking despacho; do curl -s -m 180 https://logistica-$s.onrender.com/saude; echo; done
```

- **Logs (RNF-06):** aba *Logs* de cada serviço no painel; procure por `Despacho consultando API de Frota`.
- **Resiliência:** em *logistica-frota → Settings → Suspend*, o `POST /despachos` responde 503
  `Frota indisponível no momento`; depois *Resume*.
- **Validade do banco:** o Postgres gratuito expira 30 dias depois de criado (depois disso o
  Render dá 14 dias para fazer upgrade e então apaga os dados). Crie perto da apresentação.
- **Notificações:** desligado no Render (`NOTIFICACOES_HABILITADO=false`) até a Equipe 5
  publicar um endereço; aí basta configurar `NOTIFICACOES_SERVICE_URL` e ligar.

### Rodando um serviço fora do Docker

```bash
cd frota
./mvnw spring-boot:run
```

---

## Testes

Cobertura mínima exigida: **75%** (unitários + integração), medida com JaCoCo.

```bash
cd frota
./mvnw verify
# relatório em frota/target/site/jacoco/index.html
```

O CI do GitHub Actions roda os testes dos 3 serviços a cada Pull Request.

---

## Estrutura do Repositório

```text
IS_delivery_logistica/
├── frota/
│   ├── src/main/java/br/com/delivery/frota/   # código
│   ├── src/test/java/br/com/delivery/frota/   # testes
│   ├── pom.xml
│   └── Dockerfile
├── tracking/
│   ├── src/main/java/br/com/delivery/tracking/
│   ├── src/test/java/br/com/delivery/tracking/
│   ├── pom.xml
│   └── Dockerfile
├── despacho/
│   ├── src/main/java/br/com/delivery/despacho/
│   ├── src/test/java/br/com/delivery/despacho/
│   ├── pom.xml
│   └── Dockerfile
├── docs/                 # contratos OpenAPI, diagramas, requisitos, coleção do Postman
├── .github/              # CI e templates de PR e issue
├── docker-compose.yml
├── render.yaml           # deploy no Render (Blueprint)
├── .env.example
├── CONTRIBUTING.md       # regras de branch, commit e PR
└── README.md
```

---

## Equipe

| Nome | Responsabilidade |
|------|------------------|
| Letícia | Frota |
| Glauco | Tracking |
| Gabriela | Despacho |

Como trabalhamos (branches, commits, Pull Requests): [CONTRIBUTING.md](CONTRIBUTING.md).

---

## Stack

- Linguagem/Framework: Java 21 + Spring Boot 4.1
- Build: Maven
- Banco de dados: PostgreSQL
- Documentação: OpenAPI / Swagger (springdoc)
- Testes: JUnit 5 + JaCoCo
- Conteinerização: Docker + Docker Compose
- CI: GitHub Actions
