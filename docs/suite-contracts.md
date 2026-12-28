# E-Bank Suite — contrats entre modules

## Ports

| Composant | Port |
|---|---|
| Keycloak (docker) | 8080 |
| Kafka (docker, KRaft) | 9092 |
| discovery-service (Eureka) | 8761 |
| gateway-service | 9999 |
| customer_service | 8056 |
| ebank_service | 8057 |
| ebank-bot | 8058 |
| credit-service | 8059 |
| analytics-service | 8060 |
| statement-service | 8061 |
| config-service | 8888 |
| Angular (ng serve) | 4200 |

## Keycloak

- Realm `ebank`, issuer `http://localhost:8080/realms/ebank`.
- Rôles realm : `CLIENT`, `CONSEILLER`, `BOT` (lus dans le claim `realm_access.roles`, mappés en `ROLE_<nom>`).
- Clients : `ebank-front` (public, PKCE S256, Angular) et `ebank-bot` (confidentiel, secret `ebank-bot-secret`,
  client credentials, le compte de service a le rôle `BOT`).
- Comptes de démo : `client1`/`client1` (CLIENT), `client2`/`client2` (CLIENT), `conseiller`/`conseiller` (CONSEILLER).

## Gateway (:9999, routes par découverte Eureka)

| Préfixe | Service | Règle au gateway |
|---|---|---|
| `/CREDIT-SERVICE/**` | credit-service | jeton valide |
| `/ANALYTICS-SERVICE/**` | analytics-service | rôle CONSEILLER |
| `/CUSTOMER-SERVICE/**`, `/EBANK-SERVICE/**` | services existants | rôle CONSEILLER |

Chaque service protégé revalide le jeton et applique ses propres droits (le gateway n'est pas la seule barrière).

Proxy Angular : `/api/credits`, `/api/telegram` → `/CREDIT-SERVICE/...` ; `/api/analytics` → `/ANALYTICS-SERVICE/analytics...`.

## credit-service (:8059)

REST (jeton utilisateur) :

| Méthode | Chemin | Rôle | Réponse |
|---|---|---|---|
| POST | `/credits` `{amount, durationMonths}` | CLIENT | 201, la demande (référence, statut `EN_ATTENTE`, canal `ANGULAR`) |
| GET | `/credits/mine` | CLIENT | ses demandes |
| GET | `/credits/{reference}` | propriétaire ou CONSEILLER | 403 pour un autre client |
| GET | `/credits?status=&from=&to=` | CONSEILLER | toutes les demandes |
| POST | `/credits/{reference}/accept` `{reason}` | CONSEILLER | 409 si déjà traitée |
| POST | `/credits/{reference}/refuse` `{reason}` | CONSEILLER | 409 si déjà traitée |
| GET | `/credits/stats?from=&to=` | CONSEILLER | compteurs + délai moyen de décision |
| POST | `/telegram/link-code` | CLIENT | code à usage unique (10 min) à envoyer au bot : `/lier CODE` |
| GET | `/telegram/link` | CLIENT | état du lien |
| DELETE | `/telegram/link` | CLIENT | supprime le lien |

Statuts : `EN_ATTENTE`, `ACCEPTEE`, `REFUSEE` (libellés « En attente », « Acceptée », « Refusée »). Canaux : `ANGULAR`, `TELEGRAM`.

MCP (`/mcp`, streamable HTTP, jeton client-credentials du bot, rôle `BOT` obligatoire) :

| Outil | Paramètres | Effet |
|---|---|---|
| `linkTelegramAccount` | `linkCode`, `telegramChatId` | consomme le code et lie le chat à l'utilisateur qui l'a généré |
| `getLinkedIdentity` | `telegramChatId` | nom de l'utilisateur lié, ou erreur « non lié » |
| `submitCreditRequest` | `telegramChatId`, `amount`, `durationMonths` | crée une demande canal `TELEGRAM` pour l'utilisateur lié, renvoie la référence |
| `listMyCreditRequests` | `telegramChatId` | demandes de l'utilisateur lié |
| `listMyStatements` | `telegramChatId` | relevés de l'utilisateur lié (REST `GET /statements/customer?email=` du statement-service, rôle BOT) |

L'identité vient toujours du lien enregistré côté credit-service, jamais d'un nom envoyé par le bot.
Le bot ne donne jamais ces outils au LLM : il les appelle lui-même après la confirmation explicite.

## Kafka / analytics

- Topic `bank-operations`, clé = id du compte, valeur JSON
  `{operationId, accountId, type: "DEBIT"|"CREDIT", amount, occurredAt (ISO-8601)}`.
- analytics-service (:8060) : Kafka Streams, indicateurs par compte et par fenêtre de temps, API réservée au rôle CONSEILLER.

## statement-service (:8061)

Relevés mensuels générés par le job Spring Batch `monthlyStatementJob` (paramètre `month` = `AAAA-MM`).
Base propre (H2 fichier `data/statement-db`) : table `statement` (unique `account_id` + `period`) et `statement_line`.

| Méthode | Chemin | Rôle | Réponse |
|---|---|---|---|
| GET | `/statements/mine` | CLIENT | relevés dont l'e-mail du titulaire = e-mail vérifié du jeton |
| GET | `/statements?month=` | CONSEILLER | tous les relevés (d'un mois) |
| GET | `/statements/{id}` | propriétaire ou CONSEILLER | relevé + opérations, 403 pour un autre client |
| GET | `/statements/{id}/pdf` | propriétaire ou CONSEILLER | PDF (pièce jointe) |
| GET | `/statements/customer?email=` | BOT | relevés d'un client (appelé par l'outil MCP du credit-service) |
| POST | `/statements/jobs?month=` | CONSEILLER | lance le job ; `{status, accountsRead, created, updated, totalForMonth}` |

Gateway : `/STATEMENT-SERVICE/**` (jeton valide). Proxy Angular : `/api/statements` → `/STATEMENT-SERVICE/statements`.

Source des données (ebank-service, appel direct via Eureka) : `GET /operations/monthly?month=AAAA-MM` →
`[{accountId, accountType, customerId, customerName, customerEmail, month, balanceAtPeriodEnd, operations[]}]`,
uniquement les comptes ayant au moins une opération sur le mois.

## config-service (:8888)

Spring Cloud Config Server en mode `native`, dépôt `config-repo/` (`application.properties` commun +
`<spring.application.name>.properties`). Les services l'importent avec `optional:configserver:` : il est facultatif.
