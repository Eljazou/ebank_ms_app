# ebank — Spring Boot microservices with an AI assistant

A small online bank built with **Spring Boot**, **Spring Cloud** and **Spring AI**.
The bank is split into microservices (customers, bank accounts, discovery, gateway), and an **AI agent** can answer questions about customers and accounts by calling the services through **MCP tools**. You can talk to that agent from a web page, from **Discord** or from **Telegram**. An **Angular** frontend gives a dashboard over everything.

![Dashboard](docs/screenshots/dashboard.png)

---

## Architecture

```mermaid
flowchart LR
    subgraph Clients
        FE["Angular front<br/>:4200"]
        DC["Discord"]
        TG["Telegram"]
    end

    GW["gateway-service<br/>:9999"]
    EU["discovery-service<br/>Eureka :8761"]
    CS["customer_service<br/>:8056 · H2"]
    ES["ebank_service<br/>:8057 · H2"]
    BOT["ebank-bot<br/>:8058 · Spring AI"]
    LLM["LLM<br/>(OpenRouter)"]

    FE -- "REST /customers, /bankaccounts" --> GW
    FE -- "GET /chat" --> BOT
    DC <--> BOT
    TG <--> BOT
    GW --> CS
    GW --> ES
    ES -- "Feign + circuit breaker" --> CS
    BOT -- "MCP /mcp" --> CS
    BOT -- "MCP /mcp" --> ES
    BOT <--> LLM
    CS -. register .-> EU
    ES -. register .-> EU
    GW -. discover .-> EU
```

| Service | Port | Role |
|---|---|---|
| `discovery-service` | 8761 | Eureka server: every service registers here |
| `gateway-service` | 9999 | Spring Cloud Gateway, routes are created from Eureka (`/CUSTOMER-SERVICE/**`, `/EBANK-SERVICE/**`) |
| `customer_service` | 8056 | Customers (id, name, email): REST API + MCP server |
| `ebank_service` | 8057 | Bank accounts (balance, type, owner): REST API + MCP server, calls `customer_service` with OpenFeign and a Resilience4j circuit breaker |
| `ebank-bot` | 8058 | AI agent (Spring AI `ChatClient`, chat memory, MCP client). Exposed over HTTP (`/chat`), Discord and Telegram |
| `ebank-front` | 4200 | Angular 21 web app |

**Tech stack:** Java 17 · Spring Boot 4 · Spring Cloud 2025 · Spring AI 2 (MCP) · Spring Data JPA · H2 · OpenFeign · Resilience4j · JDA (Discord) · TelegramBots · Angular 21

---

## How the AI assistant works

1. A message arrives from the web page, Discord or Telegram.
2. `EbankAiAgent` sends it to the LLM with a system prompt (only bank questions, always use the tools, never invent data, answer in French) and the conversation history.
3. The LLM picks a tool, for example `getAllCustomers`, `findCustomerById`, `saveCustomer`, `getAllBankAccounts`, `getBankAccountById` or `save`.
4. Spring AI calls that tool on `customer_service` or `ebank_service` over **MCP** (`/mcp`, streamable HTTP). These tools are just the service methods annotated with `@McpTool`.
5. The LLM writes the final answer from the real data.

Each conversation keeps its own memory (last 20 messages): one per browser tab, per Discord user and per Telegram chat.

---

## The frontend

### Dashboard
Number of customers and accounts, total balance, latest accounts and the current/saving split.

![Dashboard](docs/screenshots/dashboard.png)

### Customers
List with search, and a form to add a customer (`POST /customers`).

![Customers](docs/screenshots/customers.png)

### Bank accounts
Filter by customer and type, create an account, and click an account to see its details. The owner in the detail panel comes from `ebank_service`, which fetches it from `customer_service` through Feign.

![Accounts](docs/screenshots/accounts.png)

### AI assistant
Chat with `ebank-bot` directly from the app. Suggested questions help you start.

![Assistant](docs/screenshots/assistant.png)

The sidebar also has shortcuts to the Discord channel and the Telegram bot.

---

## Chat with the bank from Discord and Telegram

The same AI agent also runs as a **Discord bot** and a **Telegram bot**, inside `ebank-bot`. Each bot passes the user's message to `EbankAiAgent`, which calls the MCP tools and sends back the answer. Every Discord user and every Telegram chat gets its own conversation memory.

### Discord

`DiscordBot` (package `discord`) uses `spring-boot-starter-discord` (JDA). It listens to every message in the server, ignores messages from bots, and replies in the same channel. The bot needs its token (`discord.token`) and the **Message Content Intent**, enabled both in the Discord Developer Portal and with `discord.gateway-intents=MESSAGE_CONTENT`.

Here the bot answers "donne moi la liste des clients" with the 3 customers it got from `customer_service`:

![Discord bot](docs/screenshots/discord-bot.png)

### Telegram

`TelegramBot` (package `telegram`) uses `telegrambots-springboot-longpolling-starter`. The bot was created with BotFather, and its token is read from `Telegram_Token`. If the token is missing, the Telegram bot simply doesn't start and the rest of the app keeps working.

Here the bot lists the customers, then all 18 bank accounts it got from `ebank_service`:

![Telegram bot](docs/screenshots/telegram-bot.png)

---

## Run it locally

### 1. Secrets

`ebank-bot` reads its keys from environment variables, or from a local file that git ignores:
`ebank-bot/src/main/resources/secrets.properties`

```properties
OPENROUTER_API_KEY=your-openrouter-key
Discord_Token=your-discord-bot-token
Telegram_Token=your-telegram-bot-token   # optional: without it the Telegram bot is simply not started
```

For Discord, use the **bot token** (Developer Portal → Bot → Reset Token) and turn on **Message Content Intent**.

### 2. Start the services (in this order)

```bash
cd discovery-service && ./mvnw spring-boot:run
cd customer_service  && ./mvnw spring-boot:run
cd ebank_service     && ./mvnw spring-boot:run
cd gateway-service   && ./mvnw spring-boot:run
cd ebank-bot         && ./mvnw spring-boot:run
```

### 3. Start the frontend

```bash
cd ebank-front
npm install
npm start
```

Open http://localhost:4200. The Angular dev proxy (`proxy.conf.json`) forwards `/api/customers` and `/api/bankaccounts` to the gateway and `/api/chat` to the bot, so no CORS setup is needed.

### Useful URLs

| What | URL |
|---|---|
| Eureka dashboard | http://localhost:8761 |
| Customers through the gateway | http://localhost:9999/CUSTOMER-SERVICE/customers |
| Accounts through the gateway | http://localhost:9999/EBANK-SERVICE/bankaccounts |
| Swagger UI | http://localhost:8056/swagger-ui.html · http://localhost:8057/swagger-ui.html |
| H2 console | http://localhost:8056/h2-console · http://localhost:8057/h2-console |
| Chatbot (HTTP) | http://localhost:8058/chat?query=Bonjour |

The databases are in memory (H2). At startup, `customer_service` creates 3 customers and `ebank_service` creates 6 accounts for each of them.

---

## Suite V2 : crédits, Keycloak, Kafka

Cette partie ajoute les demandes de crédit (dépôt depuis Angular **et** depuis Telegram via MCP), la sécurité
Keycloak, l'analyse des opérations bancaires en temps réel avec Kafka, et l'extension « suivi des demandes via
Telegram ». Contrats détaillés : [docs/suite-contracts.md](docs/suite-contracts.md) ·
bot : [docs/bot-credit.md](docs/bot-credit.md) · Kafka : [docs/analytics.md](docs/analytics.md).

### Schéma d'architecture

```mermaid
flowchart LR
    subgraph Utilisateurs
        CL["Client<br/>(navigateur)"]
        CO["Conseiller<br/>(navigateur)"]
        TGU["Client<br/>(Telegram)"]
    end

    KC["Keycloak :8080<br/>realm ebank<br/>rôles CLIENT · CONSEILLER · BOT"]
    FE["Angular :4200"]
    GW["gateway :9999<br/>vérifie le jeton + rôle"]
    CR["credit-service :8059<br/>H2 propre · REST + serveur MCP"]
    ES["ebank_service :8057"]
    K[("Kafka :9092<br/>topic bank-operations")]
    AN["analytics-service :8060<br/>Kafka Streams"]
    BOT["ebank-bot :8058<br/>Telegram + agent IA"]
    EU["Eureka :8761"]

    CL & CO -- "1. connexion OIDC (code + PKCE)" --> KC
    CL & CO --> FE
    FE -- "2. REST + Bearer JWT" --> GW
    GW -- "/CREDIT-SERVICE/**" --> CR
    GW -- "/ANALYTICS-SERVICE/** (CONSEILLER)" --> AN
    GW -- "/EBANK-SERVICE/** (CONSEILLER)" --> ES
    TGU -- "/lier CODE · /credit · OUI · /mesdemandes" --> BOT
    BOT -- "jeton client-credentials (rôle BOT)" --> KC
    BOT -- "3. MCP /mcp : submitCreditRequest(chatId…)<br/>seulement après OUI" --> CR
    ES -- "opération enregistrée" --> K --> AN
    CR & AN & ES & GW -. Eureka .-> EU
```

- **Parcours Angular** : le client se connecte via Keycloak, saisit montant et durée, confirme ; Angular appelle
  `POST /credits` avec son jeton. Le credit-service prend l'identité dans le jeton vérifié (`sub`), jamais dans la requête.
- **Parcours Telegram** : dans Angular, le client génère un code de liaison à usage unique ; il l'envoie au bot
  (`/lier CODE`), ce qui lie son chat à son identité. Le bot recueille montant et durée, affiche un récapitulatif et
  attend **OUI**. Seulement alors il appelle l'outil MCP `submitCreditRequest` avec l'id du chat ; le credit-service
  retrouve le client lié et renvoie la référence. Sans OUI, rien n'est créé.
- **Keycloak** émet les jetons ; le gateway **et** chaque service revérifient le jeton et appliquent les rôles.

### Lancement

Prérequis : Java 17, Node 22, Docker Desktop.

```bash
docker compose up -d                       # Keycloak (realm importé) + Kafka
cd discovery-service && ./mvnw spring-boot:run
cd customer_service  && ./mvnw spring-boot:run
cd ebank_service     && ./mvnw spring-boot:run
cd credit-service    && ./mvnw spring-boot:run
cd analytics-service && ./mvnw spring-boot:run
cd gateway-service   && ./mvnw spring-boot:run
cd ebank-bot         && ./mvnw spring-boot:run   # avec Telegram_Token dans secrets.properties
cd ebank-front && npm install && npm start       # http://localhost:4200
```

Console Keycloak : http://localhost:8080 (admin / admin).

### Comptes de démonstration

| Utilisateur | Mot de passe | Rôle |
|---|---|---|
| `client1` (Sara Alaoui) | `client1` | CLIENT |
| `client2` (Youssef Bennani) | `client2` | CLIENT |
| `conseiller` (Nadia Idrissi) | `conseiller` | CONSEILLER |
| client `ebank-bot` | secret `ebank-bot-secret` | BOT (compte de service du chatbot) |

Ce sont des comptes fictifs de démonstration, définis dans `infra/keycloak/ebank-realm.json`.

### Droits appliqués côté serveur

| Action | CLIENT | CONSEILLER |
|---|---|---|
| Déposer une demande (`POST /credits`) | oui | non (403) |
| Voir ses demandes (`GET /credits/mine`) | les siennes | — |
| Voir une demande (`GET /credits/{ref}`) | la sienne seulement, sinon 403 | toutes |
| Lister toutes les demandes, accepter, refuser | 403 | oui (motif obligatoire, 409 si déjà traitée) |
| Tableau de bord crédits (`GET /credits/stats`) et analytics Kafka | 403 | oui |

### Scénarios à tester

1. **Dépôt Angular** : `client1` → « Demander un crédit » → 50 000 MAD, 24 mois → Continuer → Confirmer :
   la référence (ex. `CR-2026-7KQ4XM`) s'affiche, statut « En attente ».
2. **Dépôt Telegram** : `client1` → « Lier Telegram » → Générer un code → sur Telegram `/lier CODE`, puis
   `/credit`, montant, durée, `OUI` : le bot renvoie la référence. Les deux demandes apparaissent dans « Mes demandes ».
3. **Dépôt interrompu** : `/credit` → montant → durée → `/annuler` (ou autre message, ou 10 min d'attente) :
   `/mesdemandes` montre qu'aucune demande n'a été créée.
4. **Traitement** : `conseiller` → « Demandes de crédit » : les deux demandes, avec leur canal. Traiter celle
   venue de Telegram (refuser ou accepter avec un motif). Le « Tableau de bord » se met à jour (compteurs, délai
   moyen, filtre par période) ; côté client, « Mes demandes » et `/mesdemandes` affichent le nouveau statut.
5. **Interdictions** (curl, jetons obtenus avec le mot de passe de démo) :

   ```bash
   tok() { curl -s -d grant_type=password -d client_id=ebank-front -d username=$1 -d password=$1 \
       http://localhost:8080/realms/ebank/protocol/openid-connect/token | python -c "import sys,json;print(json.load(sys.stdin)['access_token'])"; }
   G=http://localhost:9999/CREDIT-SERVICE
   curl -i -H "Authorization: Bearer $(tok client2)" $G/credits/CR-2026-XXXXXX          # 403 : demande d'un autre client
   curl -i -H "Authorization: Bearer $(tok client1)" $G/credits/stats                   # 403 : tableau de bord
   curl -i -X POST -H "Authorization: Bearer $(tok client1)" -H "Content-Type: application/json" \
        -d '{"reason":"x"}' $G/credits/CR-2026-XXXXXX/accept                            # 403 : décision
   ```
6. **Extension, suivi via Telegram** : `/mesdemandes` (ou « où en est ma demande ? ») liste uniquement les demandes
   du client lié, avec statut et motif. Si le credit-service est arrêté, le bot répond par un message clair avec une
   référence d'incident, que l'on retrouve dans les logs du bot et du credit-service (`X-Correlation-Id`).
7. **Kafka** : `conseiller` → « Opérations live » → « Générer 10 opérations » : les compteurs et montants
   débit/crédit par compte se mettent à jour automatiquement (voir [docs/analytics.md](docs/analytics.md)).

### Tests automatisés

```bash
cd credit-service && ./mvnw test     # droits, décision immuable, parcours Telegram, statistiques
cd gateway-service && ./mvnw test    # 401/403 au gateway
cd ebank-bot && ./mvnw test          # aucune demande sans OUI, annulation, expiration, service indisponible
cd ebank_service && ./mvnw test      # opérations et publication Kafka
cd analytics-service && ./mvnw test  # topologie Kafka Streams, accès réservé au conseiller
cd customer_service && ./mvnw test   # non-régression des modules existants
cd discovery-service && ./mvnw test
cd ebank-front && npx ng build
```

![Résultats des tests](docs/screenshots/suite/tests-results.png)

### Captures d'écran

**Connexion Keycloak (OpenID Connect)**

![Connexion Keycloak](docs/screenshots/suite/keycloak-login.png)

**Espace client : dépôt d'une demande (saisie, récapitulatif, référence)**

| Saisie | Récapitulatif à confirmer | Référence reçue |
|---|---|---|
| ![Formulaire](docs/screenshots/suite/client-credit-form.png) | ![Récapitulatif](docs/screenshots/suite/client-credit-recap.png) | ![Référence](docs/screenshots/suite/client-credit-reference.png) |

**Espace client : mes demandes (application et Telegram) et liaison du compte Telegram**

![Mes demandes](docs/screenshots/suite/client-my-credits.png)

![Lier Telegram](docs/screenshots/suite/client-telegram-link.png)

**Espace conseiller : toutes les demandes, traitement avec motif obligatoire**

![Demandes de crédit](docs/screenshots/suite/advisor-credits.png)

![Décision](docs/screenshots/suite/advisor-decision.png)

**Tableau de bord conseiller (compteurs, délai moyen, filtre par période)**

![Tableau de bord](docs/screenshots/suite/advisor-dashboard.png)

**Opérations bancaires en temps réel (Kafka Streams, mise à jour automatique)**

![Opérations live](docs/screenshots/suite/advisor-operations-live.png)

**Droits appliqués côté serveur (appels réels via le gateway)**

![Droits API](docs/screenshots/suite/api-rights.png)

---

## Suite V3 : relevés mensuels (Spring Batch) et configuration centralisée

La V3 complète le socle de la V2 avec le point **e** du sujet : un **service Relevés** qui génère, avec
**Spring Batch**, un relevé mensuel pour chaque compte ayant au moins une opération sur la période, et un
**config-service** (Spring Cloud Config) présent dans le schéma d'architecture. Contrats :
[docs/suite-contracts.md](docs/suite-contracts.md#statement-service-8061).

### Schéma d'architecture (V3)

```mermaid
flowchart LR
    subgraph Angular["Angular :4200"]
        CLI["Client"]
        CON["Conseiller"]
    end
    KC["Keycloak :8080"]
    GW["API Gateway :9999"]
    DS["Discovery (Eureka) :8761"]
    CFG["Config Service :8888<br/>config-repo/"]
    CS["Customer Service :8056"]
    ES["Ebank Service :8057"]
    K[("Kafka")]
    KS["Analytics Service :8060<br/>Kafka Streams"]
    CR["Crédit Service :8059"]
    CRDB[("BD Crédit")]
    ST["Service Relevés :8061<br/>Spring Batch"]
    STDB[("BD Relevés")]
    CRON["Planification mensuelle<br/>@Scheduled 1er du mois"]
    TG["Telegram"] <--> BOT["Chatbot IA + MCP :8058"] <--> LLM["LLM"]

    Angular -- "OIDC" --> KC
    Angular -- "REST + JWT" --> GW
    KC -. "jetons" .-> GW
    GW --> CS & ES & CR & KS & ST
    ES <--> CS
    ES -- "opérations" --> K --> KS
    CR --> CRDB
    BOT -- "MCP" --> CR
    ST -- "Lecture des opérations<br/>GET /operations/monthly" --> ES
    ST -- "Écriture des relevés" --> STDB
    CRON --> ST
    CFG -. "configuration" .-> GW & ES & CR & ST & CS & KS
    DS -. "découverte" .-> GW
```

### Le job Spring Batch `monthlyStatementJob`

| Étape | Classe | Rôle |
|---|---|---|
| Lecture (`ItemReader`) | `AccountOperationsReader` (`@StepScope`, paramètre `month`) | appelle `ebank-service` (`GET /operations/monthly?month=AAAA-MM`, résolu par Eureka) et rend, compte par compte, ceux qui ont au moins une opération sur le mois, avec leurs opérations et leur solde à la fin du mois |
| Traitement (`ItemProcessor`) | `StatementProcessor` | calcule le total des débits, le total des crédits, le solde de clôture et le solde d'ouverture (clôture − crédits + débits), et prépare le relevé |
| Écriture (`ItemWriter`) | `StatementWriter` | enregistre le relevé dans la base du service ; s'il existe déjà pour ce compte et ce mois, il est mis à jour au lieu d'être dupliqué. La contrainte unique `(account_id, period)` en base est la seconde garantie |

- Le job traite les comptes par paquets de 10 (`chunk(10)`), ses métadonnées Spring Batch (`BATCH_JOB_EXECUTION`…)
  sont dans la même base H2 que les relevés (`statement-service/data/statement-db`).
- **Planification mensuelle** : `MonthlyStatementScheduler` lance le job le 1er de chaque mois à 2 h pour le mois
  écoulé (`ebank.statements.cron`, modifiable dans `config-repo/statement-service.properties`).
- **Lancement manuel** par le conseiller : page « Relevés mensuels » ou `POST /statements/jobs?month=AAAA-MM`.
  Chaque lancement a un paramètre `run.at` unique, ce qui permet de relancer un mois déjà traité.
- **Rattachement au client** : le relevé garde l'e-mail du titulaire (fourni par `customer-service`). Un client
  ne voit que les relevés dont l'e-mail est l'e-mail **vérifié** de son jeton Keycloak (`client1@ebank.local` →
  Sara Alaoui, client n° 1 ; `client2@ebank.local` → Youssef Bennani, client n° 2).
- **Données fictives** : au démarrage, `ebank-service` crée un historique de débits et de crédits sur les
  2 mois précédents pour chaque compte (`ebank.demo.history-months`, 0 pour désactiver).

### Droits (appliqués par le statement-service)

| Action | CLIENT | CONSEILLER |
|---|---|---|
| Ses relevés (`GET /statements/mine`) | les siens | — |
| Un relevé et son PDF (`GET /statements/{id}`, `/{id}/pdf`) | le sien seulement, sinon 403 | tous |
| Tous les relevés d'un mois (`GET /statements?month=`) | 403 | oui |
| Lancer le job (`POST /statements/jobs?month=`) | 403 | oui |

### Lancement (V3)

```bash
docker compose up -d                       # Keycloak (realm importé) + Kafka
cd config-service    && ./mvnw spring-boot:run   # :8888, sert config-repo/ (facultatif pour les autres)
cd discovery-service && ./mvnw spring-boot:run
cd customer_service  && ./mvnw spring-boot:run
cd ebank_service     && ./mvnw spring-boot:run   # crée l'historique fictif des 2 derniers mois
cd credit-service    && ./mvnw spring-boot:run
cd analytics-service && ./mvnw spring-boot:run
cd statement-service && ./mvnw spring-boot:run   # :8061, Spring Batch
cd gateway-service   && ./mvnw spring-boot:run
cd ebank-bot         && ./mvnw spring-boot:run
cd ebank-front && npm install && npm start       # http://localhost:4200
```

Chaque service importe `optional:configserver:http://localhost:8888` : si le config-service tourne, il lit
`config-repo/application.properties` (commun) puis `config-repo/<service>.properties` ; sinon il démarre avec sa
configuration locale. Vérification : http://localhost:8888/statement-service/default.

### Démonstration attendue

1. `conseiller` → « Relevés mensuels » → mois précédent → **Générer les relevés du mois** : le bandeau indique
   par exemple « 18 compte(s) lu(s), 18 relevé(s) créé(s), 0 mis à jour ».
2. `client1` → « Mes relevés » : ouvrir un relevé, vérifier solde d'ouverture + crédits − débits = solde de
   clôture et la liste des opérations ; **⤓ PDF** télécharge le relevé.
3. Relancer le job pour le **même mois** : « 0 relevé(s) créé(s), 18 mis à jour », le nombre de relevés du mois
   ne change pas (aucun doublon).
4. Interdictions :

   ```bash
   S=http://localhost:9999/STATEMENT-SERVICE
   curl -i -X POST -H "Authorization: Bearer $(tok client1)" "$S/statements/jobs?month=2026-11"   # 403
   curl -i -H "Authorization: Bearer $(tok client2)" $S/statements/<id d'un relevé de client1>      # 403
   ```

### Consultation des relevés depuis Telegram (MCP)

`/releves` sur Telegram : le bot appelle l'outil MCP `listMyStatements(telegramChatId)` du credit-service, qui
retrouve l'identité liée au chat (avec son e-mail vérifié, enregistré au moment de la liaison) puis consulte le
statement-service en REST (`GET /statements/customer?email=`, réservé au rôle BOT, avec le jeton du bot relayé).
Le bot n'envoie jamais d'identité. Un chat lié avant la V3 doit être relié une fois (nouveau code, `/lier CODE`).

### Captures d'écran (V3)

**Conseiller : relance du job pour le même mois, 0 relevé créé, 18 mis à jour (aucun doublon)**

![Relevés mensuels](docs/screenshots/suite/advisor-statements-rerun.png)

**Client : ses relevés, puis le détail d'un relevé (soldes, totaux, opérations du mois)**

![Mes relevés](docs/screenshots/suite/client-statements.png)

![Détail d'un relevé](docs/screenshots/suite/client-statement-detail.png)

Exemple de PDF téléchargé : [docs/releve-exemple.pdf](docs/releve-exemple.pdf).

Tests automatisés : `cd statement-service && ./mvnw test` (montants d'un relevé, relance sans doublon, droits,
PDF) et `cd ebank_service && ./mvnw test` (lecture des opérations du mois et solde de fin de mois).

---

## Project structure

```
ebank_ms_app/
├── discovery-service/   Eureka server
├── gateway-service/     Spring Cloud Gateway
├── customer_service/    customers: entity, repository, service (@McpTool), REST controller
├── ebank_service/       accounts: entity, repository, service (@McpTool), Feign client, REST controller
├── credit-service/      credit requests: REST API, MCP tools for the bot, Keycloak rights, own H2 database
├── analytics-service/   Kafka Streams indicators per account and period, SSE stream
├── statement-service/   monthly bank statements: Spring Batch job (reader/processor/writer), schedule, PDF, own H2 database
├── config-service/      Spring Cloud Config server (native), serves config-repo/
├── config-repo/         shared and per-service configuration
├── ebank-bot/           AI agent, chat memory, /chat endpoint, discord/ and telegram/ bots, credit/ flow
├── ebank-front/         Angular app (Keycloak login, client and advisor spaces, live dashboards)
├── infra/keycloak/      realm export (roles, clients, demo users)
└── docker-compose.yml   Keycloak + Kafka (KRaft)
```
