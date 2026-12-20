# RetourStop

> Plateforme SaaS full-stack de scoring de risque et de blacklist partagée pour les sociétés de livraison en paiement à la livraison (COD) au Maroc.

![React](https://img.shields.io/badge/React-19-61DAFB?logo=react&logoColor=white)
![Spring Boot](https://img.shields.io/badge/Spring%20Boot-3.4-6DB33F?logo=springboot&logoColor=white)
![Java](https://img.shields.io/badge/Java-17-ED8B00?logo=openjdk&logoColor=white)
![MySQL](https://img.shields.io/badge/MySQL-8-4479A1?logo=mysql&logoColor=white)
![JWT](https://img.shields.io/badge/Auth-JWT-000000?logo=jsonwebtokens&logoColor=white)

---

## Contexte

Au Maroc, le e-commerce repose largement sur le paiement à la livraison. Ce modèle génère un volume important de retours : refus de réception, colis ouverts, adresses fictives, clients injoignables. Chaque retour coûte au transporteur et au marchand, et aucune société ne voit l'historique des autres.

**RetourStop** mutualise ces informations. Les sociétés partenaires signalent les incidents dans une base commune. Chaque numéro de téléphone reçoit alors un **score de risque** calculé à chaque nouveau signalement, que l'on consulte avant d'expédier.

---

## Fonctionnalités

- **Vérification client** : recherche par numéro de téléphone, score de risque, niveau, historique des incidents toutes sociétés confondues
- **Signalement d'incident** : type, valeur, ville, date, photo justificative
- **Blacklist partagée** : recherche paginée, filtres par niveau et par wilaya
- **Dashboard analytique** : KPIs, graphiques (Chart.js), activité récente
- **Statistiques** : répartition par wilaya, statistiques de la société
- **Notifications** : alerte quand un client signalé change de niveau de risque
- **Plans d'abonnement** : quota quotidien de vérifications appliqué côté serveur
- **Paramètres société** : profil, clé API, abonnement
- **UX** : thème clair / sombre, interface responsive, mode hors ligne sur les données déjà consultées, interface en français adaptée au contexte marocain (MAD, wilayas, numéros 06/07)

---

## Architecture

```
┌──────────────────────┐   REST / JSON + JWT   ┌──────────────────────────────┐        ┌──────────┐
│  React 19 SPA (Vite) │ ────────────────────▶ │  Spring Boot 3.4 API         │ ─JPA─▶ │ MySQL 8  │
│  React Router 7      │ ◀──────────────────── │  Controller → Service → Repo │        └──────────┘
│  Cache localStorage  │                       │  Spring Security (stateless) │
└──────────────────────┘                       └──────────────────────────────┘
```

**Backend** : architecture en couches (controller → service → repository) avec des DTOs de requête et de réponse séparés des entités JPA. Les erreurs sont centralisées dans un `@RestControllerAdvice`, et la validation des entrées passe par Bean Validation (`@Valid`, `@Pattern`, `@Email`).

**Frontend** : un client HTTP unique (`src/utils/api.js`) attache le JWT et renouvelle la session de manière transparente en cas de `401`. Une seule requête de refresh est partagée entre les appels concurrents. Les réponses GET sont mises en cache 5 minutes et servent de repli hors ligne. L'état global (auth, thème, modales, filtres) passe par un Context React.

### Règles métier

| Règle | Implémentation |
|-------|----------------|
| **Score de risque** | `15 + 5 × retours + ⌊valeur totale signalée / 200⌋`, borné entre 0 et 100, recalculé à chaque signalement |
| **Niveaux** | ≥ 75 `BLACKLISTÉ` · ≥ 50 `RISQUÉ` · ≥ 25 `ATTENTION` · sinon `FIABLE` |
| **Quotas** | Vérifications par jour : Starter 50 · Pro 200 · Enterprise illimité |
| **Traçabilité** | Chaque vérification et chaque connexion est journalisée |

---

## Sécurité

- **Authentification stateless par JWT** (jjwt 0.12, HMAC-SHA) avec un **access token** (24 h) et un **refresh token** (7 jours). `/api/auth/refresh` émet une nouvelle paire de tokens.
- **Typage des tokens** : le claim `type` est vérifié. Un refresh token est refusé comme Bearer et un access token est refusé sur `/refresh`.
- **Mots de passe** hachés avec **BCrypt**. Le même message d'erreur est renvoyé pour un email inconnu et pour un mauvais mot de passe, ce qui évite l'énumération de comptes.
- **Contrôle d'accès** : toutes les routes exigent un JWT sauf `/api/auth/**`, `/api/public/**` et `/uploads/**`. Sans token valide, l'API répond `401`. La société authentifiée vient toujours du token, jamais du corps de la requête.
- **Vérification de propriété** : une société ne peut modifier que ses propres signalements et notifications.
- **Upload sécurisé** : seuls les formats JPEG, PNG et WebP sont acceptés. Le fichier est enregistré sous un nom généré (UUID), et le nom fourni par le client n'est jamais utilisé, ce qui empêche le path traversal et l'upload de HTML ou de scripts.
- **CORS** limité à l'origine du frontend.
- **Configuration externalisée** : secret JWT et accès à la base surchargeables par variables d'environnement.

---

## Stack technique

| Couche | Technologies |
|--------|--------------|
| **Frontend** | React 19, Vite 6, React Router 7, Chart.js, Lucide Icons |
| **Backend** | Java 17, Spring Boot 3.4, Spring Web, Spring Data JPA, Spring Security, Bean Validation |
| **Base de données** | MySQL 8, Hibernate |
| **Authentification** | JWT (jjwt 0.12), BCrypt |
| **Tests** | JUnit 5, Spring Boot Test, MockMvc, H2 (en mémoire) |

---

## Installation

### Prérequis

Java 17+, Maven 3.9+, Node.js 18+, MySQL 8+

### 1. Cloner

```bash
git clone https://github.com/medbousselham99/retour-stop.git
cd retour-stop
```

### 2. Base de données

```bash
mysql -u root -e "CREATE DATABASE retourstop CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;"
```

Hibernate crée le schéma au premier démarrage. Des sociétés et des clients de démonstration sont insérés automatiquement.

### 3. Backend (port 8080)

```bash
cd backend
mvn spring-boot:run
```

### 4. Frontend (port 5173)

```bash
npm install
npm run dev
```

Ouvrir [http://localhost:5173](http://localhost:5173).

### Variables d'environnement

Elles sont toutes optionnelles. Les valeurs par défaut conviennent au développement local.

| Variable | Défaut | Rôle |
|----------|--------|------|
| `DB_URL` | `jdbc:mysql://localhost:3306/retourstop…` | URL JDBC |
| `DB_USERNAME` | `root` | Utilisateur MySQL |
| `DB_PASSWORD` | *(vide)* | Mot de passe MySQL |
| `JWT_SECRET` | clé de développement | Clé de signature JWT (encodée en Base64, ≥ 256 bits). **À définir en production.** |

---

## Tests

```bash
cd backend
mvn test
```

Les tests d'intégration (`AuthSecurityTest`) démarrent l'application complète sur une base H2 en mémoire et vérifient les points suivants :

- connexion valide (access et refresh tokens) et mot de passe invalide
- `401` sans token ou avec un token falsifié
- refus d'un refresh token utilisé comme access token, et inversement
- renouvellement des tokens via `/api/auth/refresh`
- upload de photo : refusé à une autre société, refusé pour un fichier non image, nom de fichier généré côté serveur

---

## Comptes de démonstration

| Email | Mot de passe | Société | Plan |
|-------|--------------|---------|------|
| `ops@amana.ma` | `password123` | Amana Express | Pro |
| `contact@livo.ma` | `password123` | Livo Logistics | Starter |
| `admin@swiftylogix.ma` | `password123` | Swiftylogix | Enterprise |

Numéros clients à vérifier : `0612345678`, `0678901234`, `0655123491`, `0698765432`

---

## API REST

| Méthode | Endpoint | Auth | Description |
|---------|----------|------|-------------|
| `POST` | `/api/auth/register` | — | Inscription d'une société (plan Starter) |
| `POST` | `/api/auth/login` | — | Connexion : access et refresh tokens |
| `POST` | `/api/auth/refresh` | — | Renouvellement des tokens |
| `GET` | `/api/clients/{phone}` | JWT | Vérification d'un client (soumise au quota du plan) |
| `POST` | `/api/reports` | JWT | Créer un signalement |
| `POST` | `/api/reports/{id}/photo` | JWT | Joindre une photo (propriétaire uniquement) |
| `GET` | `/api/reports` | JWT | Signalements de la société |
| `GET` | `/api/blacklist` | JWT | Blacklist paginée (`search`, `level`, `wilaya`) |
| `GET` | `/api/dashboard` | JWT | KPIs, graphique, activité récente |
| `GET` | `/api/stats/wilaya` | JWT | Statistiques par wilaya |
| `GET` | `/api/company/stats` | JWT | Statistiques de la société |
| `GET` | `/api/notifications` | JWT | Liste des notifications |
| `GET` | `/api/notifications/count` | JWT | Nombre de notifications non lues |
| `PUT` | `/api/notifications/{id}/read` | JWT | Marquer comme lue |
| `PUT` | `/api/notifications/read-all` | JWT | Tout marquer comme lu |
| `GET` | `/api/settings/profile` | JWT | Profil de la société |
| `PUT` | `/api/settings/profile` | JWT | Modifier le profil |

---

## Structure du projet

```
retour-stop/
├── src/                            # Frontend React
│   ├── components/                 # Composants réutilisables
│   │   └── layout/                 # AppShell, Sidebar, Topbar, PublicNav
│   ├── context/AppContext.jsx      # État global (auth, thème, modales)
│   ├── pages/                      # Dashboard, Vérification, Signalement, Blacklist…
│   ├── utils/api.js                # Client HTTP (JWT, refresh, cache)
│   ├── utils/helpers.js            # Badges, couleurs, format téléphone
│   └── data/mockData.js            # Référentiels statiques (wilayas, villes)
├── backend/
│   └── src/
│       ├── main/java/com/retourstop/
│       │   ├── config/             # Security, JWT, CORS, données de démo
│       │   ├── controller/         # Endpoints REST
│       │   ├── service/            # Logique métier
│       │   ├── repository/         # Spring Data JPA
│       │   ├── model/              # Entités JPA
│       │   ├── dto/                # DTOs requête / réponse
│       │   └── exception/          # Gestion globale des erreurs
│       └── test/                   # Tests d'intégration (MockMvc + H2)
├── package.json
└── vite.config.js
```

---

## Commandes

```bash
# Frontend
npm run dev          # Serveur de développement
npm run build        # Build de production → dist/
npm run preview      # Prévisualiser le build

# Backend
cd backend
mvn spring-boot:run  # Lancer l'API
mvn test             # Lancer les tests
mvn package          # Générer le JAR
```

---

## Pistes d'évolution

- Rate limiting sur `/api/auth/login`
- Révocation des refresh tokens (stockage côté serveur)
- Conteneurisation (Docker Compose : API, base, frontend)
- Pipeline CI (build et tests à chaque push)
