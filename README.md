# AutoLoc API

API REST de location de véhicules — Java 17, Spring Boot 3.3, Spring Data JPA / Hibernate, MySQL, Lombok, MapStruct, Bean Validation, Swagger UI (SpringDoc).

## Lancer le projet
1. Démarrer MySQL (utilisateur `root`, mot de passe vide par défaut : voir `src/main/resources/application.properties`).
2. Lancer `AutolocApiApplication` (la base `autoloc` est créée automatiquement, `ddl-auto=update`).
3. Swagger UI : http://localhost:8081/swagger-ui.html

## Organisation en couches (`tn.esprit.autoloc`)
| Package | Contenu |
|---|---|
| `domain` | Entités JPA |
| `enums` | Énumérations |
| `dto` | DTO (records) |
| `repository` | Interfaces Spring Data JPA (`I…Repository`) |
| `service` / `service.impl` | Couche métier |
| `web.controller` | Contrôleurs REST |
| `web.mapper` | Mappers MapStruct |
| `web.handler` | Gestion centralisée des erreurs |
| `exception` | Exceptions métier |

---

## TP Vehicule — DTO, MapStruct, Keywords, jointures et validation

### Ce qui a été réalisé
- **DTO** : `VehiculeResponseDTO` (attributs, nom de l'agence, libellés des équipements), `VehiculeRequestDTO` (création, validée), `VehiculeResumeDTO` (listes), `NbVehiculesAgenceDTO` (requête J8).
- **MapStruct** : `VehiculeMapper` (`toDto`, `toResumeDto`, `toResumeDtoList`, `toEntity`).
- **Validation** : Bean Validation sur `VehiculeRequestDTO`, erreurs regroupées par champ (`erreurs`) par `GlobalExceptionHandler`.
- **Keywords K1 à K10** et **jointures JPQL J1 à J8** dans `IVehiculeRepository`, exposées sous `/api/vehicules`.
- `GET /api/vehicules/{id}` utilise la requête J7 (`LEFT JOIN FETCH`) : véhicule, agence et équipements en une seule requête SQL.

### Réponses aux questions

**Question 1 — `VehiculeResponseDTO` contient l'`id` et le `statut`, alors que `VehiculeRequestDTO` ne les contient pas. Pourquoi ?**

L'`id` est généré par la base de données (stratégie `IDENTITY`) et le `statut` est fixé par une règle métier : un véhicule créé est toujours `DISPONIBLE`. Le client de l'API ne doit pas pouvoir les imposer : accepter un `id` permettrait d'écraser un véhicule existant, et accepter un `statut` permettrait de créer directement un véhicule « LOUE » ou « MAINTENANCE ». Le DTO de requête ne contient donc que les données saisissables.
À l'inverse, la réponse doit renvoyer l'`id` (pour identifier la ressource créée) et le `statut` (pour afficher l'état du véhicule).

**Question 2 — Pourquoi la conversion `toDto` doit-elle s'exécuter dans la méthode `@Transactional` du service et pas dans le contrôleur ?**

Dans l'entité `Vehicule`, `agence` et `equipements` sont chargés en `LAZY` (et `spring.jpa.open-in-view=false`). Ces données ne sont lues en base qu'au premier accès, et seulement tant que la session Hibernate est ouverte, c'est-à-dire pendant la transaction du service. Une fois la méthode du service terminée, la session est fermée : lire `getAgence().getNom()` ou parcourir `getEquipements()` dans le contrôleur lèverait une `LazyInitializationException`.
En convertissant dans le service, le mapper lit ces associations pendant que la session est ouverte, et le contrôleur ne reçoit qu'un DTO déjà complet. Cela respecte aussi l'architecture en couches : le contrôleur ne manipule jamais d'entité.

**Question 3 — Pourquoi place-t-on les contraintes de validation sur le DTO de requête plutôt que sur l'entité `Vehicule` ?**

Le DTO de requête représente le contrat de l'API : valider à cet endroit permet de rejeter une donnée invalide dès l'entrée, avec une réponse `400` claire (une erreur par champ), avant toute logique métier et toute requête SQL.
Sur l'entité, la validation se déclenche tardivement, au flush/commit de la transaction, et l'erreur est encapsulée dans une `TransactionSystemException`, ce qui est plus difficile à exploiter. De plus, l'entité est un modèle de persistance partagé par plusieurs cas d'usage : placer les règles de l'API dessus mélange les responsabilités, alors qu'avec des DTO chaque cas d'usage (création, modification…) peut avoir ses propres règles sans toucher à l'entité.

### Endpoints principaux (`/api/vehicules`)
| Méthode et route | Rôle | Réponse |
|---|---|---|
| `GET /` | Liste des véhicules | `VehiculeResumeDTO` |
| `GET /{id}` | Détail d'un véhicule | `VehiculeResponseDTO` |
| `POST /` | Création (validée) | 201, 400, 404 (agence), 409 (immatriculation) |
| `GET /recherche/...` | Recherches par Keywords K1 à K10 | `VehiculeResumeDTO` |
| `GET /ville/{ville}`, `/equipement/{libelle}`, `/equipements/au-moins/{n}`, `/reserves-par-client/{id}`, `/jamais-reserves`, `/en-maintenance/{date}` | Jointures J1 à J6 | `VehiculeResumeDTO` |
| `GET /nombre-par-agence` | Jointure J8 | `NbVehiculesAgenceDTO` |

### Tests réalisés dans Swagger UI
| Appel | Résultat |
|---|---|
| `GET /api/vehicules/{id}` | attributs, nom de l'agence et libellés des équipements |
| `GET /api/vehicules` | format résumé |
| `POST` valide | 201, statut `DISPONIBLE` |
| `POST` avec agence inexistante | 404 |
| `POST` avec immatriculation déjà utilisée | 409 |
| `POST` avec immatriculation vide ou au mauvais format | 400, message sur `immatriculation` |
| `POST` avec tarif négatif et catégorie absente | 400, deux erreurs (une par champ) |
| `POST` sans `agenceId` | 400, message sur `agenceId` |
