# Driveo · Plateforme de location de voitures

Plateforme microservices de location de véhicules entre agences et clients. Le backend est en Spring Boot 3.4 / Spring Cloud 2024, le frontend en Angular 17 avec rendu serveur.

## Architecture

| Service | Port | Rôle | Base |
| --- | --- | --- | --- |
| discovery-server | 8761 | Annuaire Eureka | - |
| api-gateway | 8090 | Point d'entrée unique et routage | - |
| auth-service | 8082 | Émission des jetons JWT | - |
| user-service | 8086 | Comptes, rôles, profils, mots de passe | location_user |
| agency-service | 8083 | Fiches agences et statuts | location_agency |
| vehicle-service | 8084 | Flotte de véhicules | location_vehicle |
| reservation-service | 8085 | Réservations et cycle de vie | location_reservation |
| notification-service | 8087 | Notifications des clients et agences | location_notification |

Le frontend Angular appelle uniquement la gateway sur `http://localhost:8090/api`.

## Fonctionnalités

- Inscription et connexion avec JWT, rôles `CLIENT`, `AGENCY` et `ADMIN`.
- Gestion des agences, de leur flotte et des réservations.
- Réservations: chaque demande client transmet le prénom, le nom, l'âge, la CIN, le téléphone et l'email du conducteur. L'agence confirme, refuse, démarre, termine ou annule avec motif. L'administrateur consulte toutes les réservations et leurs statuts en lecture seule.
- Cycle de vie automatique: une réservation confirmée passe en cours le jour du départ et se termine à la date de retour, avec synchronisation du statut du véhicule.
- Maintenance: chaque véhicule peut porter ses prochaines échéances (vidange, révision, assurance, contrôle technique). L'agence reçoit un rappel 10 jours avant, le jour prévu et en cas de retard.
- Notifications unifiées pour les clients et les agences.
- Favoris: un client peut enregistrer et retirer des véhicules.
- Avis: notation de 1 à 5 et commentaire sur les véhicules et les agences, un avis par client et par cible, avec modification et suppression.
- Profil: mise à jour du nom et du téléphone, changement de mot de passe.
- Disponibilité: la recherche exclut les véhicules déjà réservés sur une période donnée.
- Indisponibilités planifiées: une agence peut bloquer un véhicule pour maintenance sur une période, ces dates sont exclues de la recherche et affichées comme occupées sur le calendrier public.
- Administration: gestion des utilisateurs et de leurs rôles, suspension des agences, suivi en lecture seule des réservations, suivi de la maintenance et modération des avis.

## Prérequis

- Java 17 ou plus
- Node.js 20 ou plus
- MySQL 8 accessible sur `localhost:3306` avec `root` / `0000`, ou Docker

## Démarrage

### 1. Base de données

Avec le service MySQL local, aucune action n'est nécessaire : les schémas sont créés au démarrage.

Avec Docker :

```powershell
docker compose up -d
```

### 2. Backend

```powershell
cd "locationVoiture back"
.\start-all.ps1
```

Le script compile les modules, démarre les huit services dans l'ordre et attend leur endpoint de santé. Les journaux sont écrits dans `logs/`.

Pour arrêter la plateforme :

```powershell
.\stop-all.ps1
```

Un test de bout en bout est disponible une fois la plateforme démarrée :

```powershell
.\smoke-test.ps1
```

Le scénario Phase 2 (favoris, avis, profil, mot de passe) est couvert par :

```powershell
.\phase2-test.ps1
```

Le scénario d'administration (rôles, agences, réservations, modération) est couvert par :

```powershell
.\admin-test.ps1
```

Le scénario de disponibilité (recherche par dates, exclusion des véhicules réservés, endpoint interne) est couvert par :

```powershell
.\availability-test.ps1
```

Le scénario des avis d'agences (publication, unicité, modification, modération) est couvert par :

```powershell
.\agency-review-test.ps1
```

Le scénario des indisponibilités planifiées (création, calendrier, recherche, chevauchement, suppression) est couvert par :

```powershell
.\vehicle-block-test.ps1
```

### 3. Frontend

```powershell
cd "locationVoiture front"
npm install
npm start
```

L'application est disponible sur `http://localhost:4200`. Si ce port est déjà utilisé, le frontend peut être servi sur `http://localhost:4201`, également autorisé par les configurations CORS.

## Comptes de démonstration

| Rôle | Email | Mot de passe |
| --- | --- | --- |
| Administrateur | admin@driveo.tn | Admin@2026 |
| Client | client@driveo.tn | Client@2026 |
| Agence | agence@driveo.tn | Agence@2026 |
| Agence | medina@driveo.tn | Agence@2026 |

Les données de démonstration (agences, véhicules, réservations) sont créées automatiquement au premier démarrage. Elles peuvent être désactivées avec `SEED_DATA=false`.

## Configuration

Toutes les valeurs ont un défaut utilisable en local et peuvent être surchargées par variable d'environnement.

| Variable | Défaut |
| --- | --- |
| `JWT_SECRET` | `change-this-secret-key-to-a-long-random-value-for-production` |
| `JWT_EXPIRATION_MS` | `86400000` |
| `INTERNAL_API_KEY` | `driveo-internal-api-key-2026-secure` |
| `DB_USERNAME` / `DB_PASSWORD` | `root` / `0000` |
| `EUREKA_URL` | `http://localhost:8761/eureka/` |
| `SEED_DATA` | `true` |

En production, `JWT_SECRET` et `INTERNAL_API_KEY` doivent être remplacés par des valeurs propres à l'environnement.

## Sécurité

- Les mots de passe sont hachés en BCrypt et stockés uniquement dans `user-service`.
- `auth-service` ne conserve aucun utilisateur : il valide les identifiants auprès de `user-service` puis signe un JWT.
- Les appels entre services utilisent l'en-tête `X-Internal-Key` vérifié en temps constant.
- Les routes protégées sont validées par rôle : `CLIENT`, `AGENCY`, `ADMIN`.
- Les favoris et les avis sont limités aux comptes `CLIENT`. Chaque client ne peut publier qu'un avis par véhicule et par agence.
- Les routes d'administration sont réservées au rôle `ADMIN`. Un administrateur ne peut pas retirer son propre rôle.
- La disponibilité est calculée par `reservation-service` et exposée à `vehicle-service` via une route interne. La création d'une réservation revérifie le chevauchement pour éviter les doubles réservations.
- `GET /api/vehicles/{id}/availability` renvoie les périodes occupées d'un véhicule sur une fenêtre de 366 jours maximum. Seules les dates sont exposées, sans aucune donnée client. Une erreur du service de réservation renvoie `503` plutôt qu'une disponibilité supposée.
- Les indisponibilités planifiées par une agence sont stockées dans `vehicle-service` et fusionnées avec les réservations dans le calendrier public. Elles ne révèlent pas leur motif côté public.
- Les informations du conducteur (prénom, nom, âge, CIN, téléphone) sont enregistrées dans la réservation au moment de la demande. Seuls le client concerné, l'agence propriétaire et l'administrateur peuvent consulter la réservation.
- Seule l'agence propriétaire traite le cycle de vie d'une réservation et peut l'annuler avec un motif obligatoire. L'administrateur garde un accès en lecture seule aux réservations et à leurs statuts.
- Les rappels de maintenance sont envoyés par `notification-service` uniquement à l'agence propriétaire du véhicule, via une route interne protégée.

## API principale

| Méthode | Route | Accès |
| --- | --- | --- |
| POST | `/api/auth/register` | public |
| POST | `/api/auth/login` | public |
| GET / PUT | `/api/users/me` | authentifié |
| PATCH | `/api/users/me/password` | authentifié |
| GET / POST / DELETE | `/api/users/me/favorites` | client |
| GET | `/api/users` et `/api/users/{id}` | admin |
| PATCH | `/api/users/{id}/role` | admin |
| GET | `/api/agencies` et `/api/agencies/{id}` | public |
| GET | `/api/agencies/ratings` | public |
| GET | `/api/agencies/{id}/reviews` | public |
| POST | `/api/agencies/{id}/reviews` | client |
| PUT / DELETE | `/api/agencies/{id}/reviews/me` | client |
| GET | `/api/agencies/admin/reviews` | admin |
| DELETE | `/api/agencies/admin/reviews/{id}` | admin |
| GET | `/api/agencies/admin/all` | admin |
| PATCH | `/api/agencies/{id}/status` | admin |
| GET | `/api/vehicles` (filtres `city`, `category`, `startDate`, `endDate`, ...) et `/api/vehicles/{id}` | public |
| GET | `/api/vehicles/{id}/availability` (paramètres `from` et `to`) | public |
| GET / POST | `/api/vehicles/{id}/blocks` | agence |
| DELETE | `/api/vehicles/{id}/blocks/{blockId}` | agence |
| GET | `/api/vehicles/ratings` | public |
| GET | `/api/vehicles/{id}/reviews` | public |
| POST | `/api/vehicles/{id}/reviews` | client |
| PUT / DELETE | `/api/vehicles/{id}/reviews/me` | client |
| GET | `/api/vehicles/admin/all` | admin |
| GET | `/api/vehicles/admin/reviews` | admin |
| DELETE | `/api/vehicles/admin/reviews/{id}` | admin |
| GET / POST | `/api/reservations` | client |
| GET | `/api/reservations/me` | client |
| GET | `/api/reservations/agency` | agence |
| GET | `/api/reservations/{id}` | client, agence concernée ou admin |
| GET | `/api/reservations/admin/all` | admin |
| PATCH | `/api/reservations/{id}/status` | agence |
| PATCH | `/api/reservations/{id}/agency-cancel` | agence |
| PATCH | `/api/reservations/{id}/cancel` | client |
| GET | `/api/notifications/me` | authentifié |

Les routes `/api/internal/**` ne sont pas exposées par la gateway et exigent l'en-tête `X-Internal-Key`.


## Structure du dépôt

```
locationVoiture back/
  discovery-server/
  api-gateway/
  auth-service/
  user-service/
  agency-service/
  vehicle-service/
  reservation-service/
  notification-service/
  docker-compose.yml
  start-all.ps1
  stop-all.ps1
  smoke-test.ps1
  phase2-test.ps1
  admin-test.ps1
  availability-test.ps1
  agency-review-test.ps1
  vehicle-block-test.ps1
```
