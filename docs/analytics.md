# Analytique temps réel des opérations (Kafka + Kafka Streams)

## Principe

1. `ebank_service` enregistre une opération (débit ou crédit) sur un compte, met à jour le solde, puis,
   **après le commit** de la transaction, publie un événement JSON sur le topic Kafka `bank-operations`
   (clé = id du compte) :
   `{operationId, accountId, type: "DEBIT"|"CREDIT", amount, occurredAt (ISO-8601)}`.
   Kafka est optionnel : si le broker est arrêté, l'opération est quand même enregistrée et un avertissement est journalisé.
2. `analytics-service` (port 8060) lit ce topic avec Kafka Streams, regroupe par compte et calcule, au fil de l'eau,
   le nombre d'opérations, le cumul des débits et le cumul des crédits :
   - depuis le début (store `account-stats-all-time`) ;
   - par fenêtre de temps fixe (store `account-stats-windowed`, fenêtre de 1 minute par défaut,
     propriété `analytics.window-size`), calculée sur la date de l'opération (`occurredAt`).
   Les stores sont interrogés directement (interactive queries) par l'API REST.
3. La page Angular « Analytique des opérations » affiche les totaux et le détail par compte, et se met à jour
   en direct grâce au flux SSE `/analytics/stream` (repli automatique sur un rafraîchissement toutes les 5 s).

## Lancement

```bash
docker compose up -d kafka keycloak          # Kafka KRaft sur localhost:9092, Keycloak sur 8080
cd discovery-service && ./mvnw spring-boot:run
cd ebank_service      && ./mvnw spring-boot:run   # 8057
cd analytics-service  && ./mvnw spring-boot:run   # 8060
cd gateway-service    && ./mvnw spring-boot:run   # 9999
cd ebank-front        && npx ng serve             # 4200, se connecter avec conseiller/conseiller
```

Le topic `bank-operations` est créé automatiquement au démarrage d'analytics-service.
Pour un test local sans Keycloak ni Eureka :
`./mvnw spring-boot:run -Dspring-boot.run.arguments="--eureka.client.enabled=false --analytics.security.enabled=false"`.

## Endpoints

ebank_service (via le gateway : `/EBANK-SERVICE/...`) :

| Méthode | Chemin | Effet |
|---|---|---|
| POST | `/bankaccounts/{id}/operations` `{type, amount, description}` | 201 ; 400 montant ≤ 0 ou type invalide ; 404 compte inconnu ; 422 solde insuffisant |
| GET | `/bankaccounts/{id}/operations` | historique du compte (plus récentes d'abord) |
| POST | `/operations/simulate?count=N` | génère N opérations aléatoires (1 à 100) sur des comptes existants |

analytics-service (rôle `CONSEILLER` obligatoire, via le gateway : `/ANALYTICS-SERVICE/...`) :

| Méthode | Chemin | Réponse |
|---|---|---|
| GET | `/analytics/accounts` | par compte : `count`, `totalDebit`, `totalCredit`, `net`, `latestWindow` |
| GET | `/analytics/accounts/{id}/windows?from=&to=` | fenêtres du compte entre deux instants ISO-8601 (par défaut : la dernière heure) |
| GET | `/analytics/summary` | totaux globaux : comptes, opérations, débits, crédits, net |
| GET | `/analytics/stream` | `text/event-stream`, événement `snapshot` `{summary, accounts, generatedAt}` à chaque lot d'opérations traité |

`/actuator/health` reste public. 503 si les stores Kafka Streams ne sont pas encore prêts.

## Scénario de démonstration

1. Se connecter sur l'application Angular en `conseiller` et ouvrir la page « Analytique des opérations » :
   l'indicateur « En direct » est vert.
2. Cliquer sur « Générer 10 opérations » : les compteurs, les cumuls et la colonne « Dernière fenêtre »
   se mettent à jour en moins d'une seconde, sans recharger la page.
3. Enregistrer une opération à la main :
   `POST /bankaccounts/{id}/operations {"type":"DEBIT","amount":150,"description":"Courses"}`,
   puis tenter un débit supérieur au solde (réponse 422, aucun événement publié).
4. Attendre une minute et générer de nouveau : une nouvelle fenêtre apparaît, les cumuls « depuis le début » continuent de croître.
5. Arrêter Kafka (`docker stop ebank-kafka`) : les opérations restent possibles côté ebank_service (avertissement dans les logs) ;
   au redémarrage, l'analytique reprend avec les nouveaux événements.
