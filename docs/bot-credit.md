# Demande de crédit depuis Telegram (ebank-bot)

## Principe

- Le bot n'envoie jamais d'identité : il transmet l'id du chat Telegram, et le credit-service retrouve le
  client grâce au lien créé depuis une session Angular authentifiée.
- Le bot appelle le credit-service (`http://localhost:8059/mcp`) sur une connexion MCP à part, avec un
  jeton Keycloak client-credentials (client `ebank-bot`, rôle `BOT`). Ces outils ne sont jamais donnés au LLM.
- Le parcours montant → durée → récapitulatif → **OUI** est géré par du code (`CreditConversation`), pas par
  le LLM. Seul un OUI (ou CONFIRMER) en réponse au récapitulatif envoie la demande. Un échange interrompu
  (`/annuler`, ANNULER, autre message, 10 minutes sans réponse) ne crée rien.
- Le LLM peut comprendre « je veux un crédit de 50000 sur 24 mois » : il prépare alors seulement le
  récapitulatif, et la confirmation reste un OUI traité par le code.

## Commandes Telegram

| Commande | Effet |
|---|---|
| `/start`, `/aide` | aide |
| `/lier CODE` | lie ce chat à votre identité E-Bank (code généré sur la page « Lier Telegram », valable 10 min) |
| `/credit` | démarre une demande : montant (1 000 à 1 000 000 MAD), durée (6 à 360 mois), récapitulatif |
| `OUI` / `CONFIRMER` | confirme le récapitulatif affiché : la demande est envoyée et sa référence est renvoyée |
| `/annuler` ou `ANNULER` | abandonne la demande en cours |
| `/mesdemandes` | vos demandes avec leur statut : En attente, Acceptée, Refusée (avec le motif) |

## Scénario de démonstration

Prérequis : Keycloak (realm `ebank`), credit-service (8059), ebank-bot (8058) avec le jeton Telegram,
Angular (4200).

1. **Lier le compte** : dans Angular, connectez-vous avec `client1`/`client1`, ouvrez « Lier Telegram »,
   générez un code. Sur Telegram : `/lier CODE` → « Votre compte Telegram est maintenant lié… ».
   Un chat non lié qui tape `/credit` reçoit les instructions pour se lier.
2. **Déposer une demande** : `/credit` → `50000` → `24` → récapitulatif « Montant 50 000 MAD sur 24 mois.
   Répondez OUI pour confirmer ou ANNULER. » → `OUI` → « Référence : … Statut : En attente ».
   Variante en langage libre : « je veux un crédit de 50000 MAD sur 24 mois » → même récapitulatif → `OUI`.
3. **Demande interrompue** : `/credit` → `20000` → `12` → au lieu de OUI, tapez `/annuler` (ou un autre message,
   ou attendez 10 minutes). Puis `OUI` → « Aucune demande en attente de confirmation ». `/mesdemandes` montre
   qu'aucune demande n'a été créée.
4. **Suivi** : un conseiller accepte ou refuse la demande dans Angular ; sur Telegram, `/mesdemandes` (ou
   « où en est ma demande ? ») affiche « Acceptée » ou « Refusée (motif : …) ». Seules les demandes du client
   lié à ce chat apparaissent.
5. **Service indisponible** : arrêtez le credit-service, puis `/credit` ou `OUI` → « Le service de crédit est
   momentanément indisponible. Votre demande n'a pas été enregistrée. Réessayez dans quelques minutes
   (réf. incident : 1a2b3c4d). » Dans les logs du bot, la même référence apparaît entre crochets
   (`[1a2b3c4d]`) avec l'erreur ; elle est aussi envoyée au credit-service dans l'en-tête `X-Correlation-Id`.

## Configuration

| Propriété | Défaut |
|---|---|
| `ebank.credit.base-url` | `http://localhost:8059` |
| `ebank.credit.token-url` | `http://localhost:8080/realms/ebank/protocol/openid-connect/token` |
| `ebank.credit.client-id` | `ebank-bot` |
| `ebank.credit.client-secret` | variable `EBANK_CREDIT_CLIENT_SECRET`, sinon `ebank-bot-secret` (realm de démo) |

Les brouillons sont en mémoire : un redémarrage du bot les efface (aucune demande n'est créée).
