# 🏎️ KARTING PROJECT - Documentation d'Installation Complète

Bienvenue sur le projet **KARTING_PROJECT**. Ce guide détaille étape par étape comment installer, configurer et lancer l'application (Backend + Frontend) sur une machine vierge.

---

## Merci à Louis GAUTHIER pour la V1 de l'application qui m'a bien aidé !

## 📋 Prérequis

Avant de commencer, assurez-vous d'avoir les outils suivants installés sur votre machine.

### 1. Java Development Kit (JDK) 25
Le backend utilise **Java 25**.
- **Télécharger :** [Eclipse Temurin 25](https://adoptium.net/temurin/releases/?version=25).
- **Vérification :** Ouvrez un terminal et tapez :
  ```bash
  java -version
  ```
  *Vous devez voir une version indiquant "25".*

### 2. Node.js & npm (via NVM recommandé)
Le frontend utilise **Angular 21**. Il est **fortement recommandé** d'utiliser **NVM (Node Version Manager)** pour installer Node.js.

#### Pourquoi utiliser NVM ?
**NVM** permet de gérer plusieurs versions de Node.js sur la même machine.
- **Cohérence :** Cela garantit que tous les développeurs du projet utilisent exactement la même version de Node.
- **Flexibilité :** Vous pouvez changer de version instantanément sans désinstaller/réinstaller Node manuellement.
- **Stabilité :** Évite les bugs subtils liés aux différences de versions ("ça marche chez moi").

#### Installation de NVM :
- **Windows :** Téléchargez [nvm-windows](https://github.com/coreybutler/nvm-windows/releases).
- **Mac/Linux :** Utilisez [nvm-sh](https://github.com/nvm-sh/nvm).

#### Une fois NVM installé :
Ouvrez un nouveau terminal (pour charger nvm) et installez la version requise (ex: NodeJS 22 LTS) :
```bash
nvm install 22
nvm use 22
```

**Vérification :**
```bash
node -v
npm -v
```

---

## ⚡ Démarrage Rapide (Windows)

Le projet contient un fichier **`START.bat`** à la racine qui automatise le lancement de l'application.

Ce script va :
1. Demander le **mot de passe d'administration**, sauf si la variable `ADMIN_PASSWORD` est déjà définie.
2. Construire puis lancer l'API sur le port **8081**, et attendre qu'elle réponde.
3. Installer les dépendances du site puis le lancer sur le port **4200**, ouvert au réseau local.

Les téléphones du même Wi-Fi ouvrent `http://ADRESSE-IP-DU-PC:4200`, l'adresse contenue dans le QR code de la page Admin.
Le pare-feu Windows peut demander l'autorisation au premier lancement : l'accepter pour le réseau privé.

### Mot de passe d'administration
- Il n'a **aucune valeur par défaut** : sans lui, l'API refuse de démarrer et dit quoi faire (8 caractères au moins).
- Il est demandé sur le site pour saisir les scores, gérer les joueurs et ouvrir la page Admin.
- Sans lui, seuls le classement, son export et les images sont lisibles. L'âge et l'adresse électronique ne le sont jamais.
- Le trafic n'est pas chiffré (http) : ne pas réutiliser un mot de passe personnel, et préférer un Wi-Fi protégé.

### Avec Docker
Copier `.env.example` en `.env`, remplir `ADMIN_PASSWORD` (et `POSTGRES_PASSWORD` avec PostgreSQL), indiquer l'adresse du PC
dans `FRONTEND_URL` pour le QR code, puis lancer `docker-start.bat` ou `./docker-start.sh`.

---

## 📂 Structure du Projet

Le projet est divisé en deux dossiers principaux :
- **`nat-kart-api/`** : Le Backend (Spring Boot 4 + Java 25).
- **`nat-kart/`** : Le Frontend (Angular 21 + PrimeNG).

---

## 🛠️ Installation & Lancement du Backend (`nat-kart-api`)

Le backend est une API REST Spring Boot qui gère la logique métier et la base de données.

### Étape 1 : Ouvrir le dossier Backend
Ouvrez votre terminal et naviguez vers le dossier de l'API :
```bash
cd /chemin/vers/KARTING_PROJECT/nat-kart-api
```

### Étape 2 : Lancer l'application
Le projet inclut un wrapper Maven (`mvnw`), vous n'avez donc pas besoin d'installer Maven manuellement.

**Sous Windows :**
```powershell
$env:ADMIN_PASSWORD = "votre mot de passe"
.\mvnw.cmd spring-boot:run
```

**Sous Mac/Linux :**
```bash
ADMIN_PASSWORD="votre mot de passe" ./mvnw spring-boot:run
```

> **Note :** La première exécution peut prendre quelques minutes pour télécharger toutes les dépendances.

### Étape 3 : Vérifier le fonctionnement
Une fois l'application démarrée, vous verrez des logs défiler. Le backend est accessible sur le port **8081** (le service en direct des consoles garde le 8080).

- **URL de l'API :** `http://localhost:8081`
- **Documentation Swagger (API) :** `http://localhost:8081/swagger-ui/index.html` (bouton « Authorize », utilisateur `admin`)

### ⚙️ Configuration du Backend
Le fichier de configuration principal se trouve dans :
`src/main/resources/application.yml` (`application-postgres.yml` ne change que la base de données)

**Détails importants :**
- **Port Serveur :** `8081` (variable `SERVER_PORT`)
- **Base de Données :** H2 (Fichier local)
  - **Chemin :** `./data/natkart` (la DB sera créée dans un dossier `data` à la racine de l'API)
  - **URL JDBC :** `jdbc:h2:file:./data/natkart`
  - **User :** `sa`
  - **Password :** *(vide)*
- **Site et API :** le site appelle `/api` et `/images` sur sa propre adresse ; `nat-kart/proxy.conf.mjs` (ou nginx avec Docker) les transmet à l'API.

### Résultats des jeux
La page « Résultats des jeux » reprend les coupes lues par le service en direct des consoles :
1. Lancer le service en direct. Le poste s'annonce et apparaît dans la page ; cliquer « Connecter ce poste ».
2. Pour chaque coupe, choisir qui tenait J1 à J4. Le jeu connaît les manettes, pas les personnes : rien n'est deviné.
3. Cliquer « Enregistrer cette coupe ». Une coupe ne compte qu'une fois, même après un redémarrage.

- **Service sur un autre PC :** mettre `"host": "0.0.0.0"` dans son `config.json`, sur un réseau fermé seulement.
- **Après un redémarrage de l'API :** reconnecter le poste ; les coupes déjà enregistrées restent signalées.
- **Erreur de joueur :** supprimer les lignes dans l'historique de « Score Management », puis saisir les points à la main.

### Règle des égalités
Plus de points, puis plus de victoires, puis meilleur dernier résultat, puis **rang partagé** (1, 1, 3). Elle est écrite à un seul
endroit : `RankingOrder.java`.

---

## 🎨 Installation & Lancement du Frontend (`nat-kart`)

Le frontend est une application Angular utilisant PrimeNG pour l'interface utilisateur.

### Étape 1 : Ouvrir le dossier Frontend
Ouvrez un **nouveau** terminal (gardez celui du backend ouvert) et naviguez vers le dossier :
```bash
cd /chemin/vers/KARTING_PROJECT/nat-kart
```

### Étape 2 : Installer les dépendances
Installez les librairies nécessaires (Angular, PrimeNG, etc.) via npm :
```bash
npm install
```

### Étape 3 : Lancer le serveur de développement
Démarrez l'application Angular :
```bash
npm start
```
*Cette commande est un alias pour `ng serve`.*

### Étape 4 : Accéder à l'application
Ouvrez votre navigateur (Chrome, Firefox, Edge) et allez à l'adresse :
👉 **http://localhost:4200**

---

## 🗄️ Base de Données

Le projet utilise **H2 Database** en mode fichier. Cela signifie que :
1. Vous n'avez **pas besoin d'installer** de serveur de base de données (comme MySQL ou PostgreSQL).
2. Les données sont stockées localement dans le dossier `nat-kart-api/data/`.
3. La console H2 est coupée : elle donnerait accès à toute la base depuis le réseau.

### Sauvegarde
Toutes les 10 minutes, l'API copie la base dans `nat-kart-api/data/backups/natkart-DATE-HEURE.zip` et garde les 100 dernières copies.

Pour restaurer : arrêter l'API, mettre de côté `nat-kart-api/data/natkart.mv.db`, extraire le zip choisi dans `nat-kart-api/data/`, relancer.
Copier aussi un zip sur une clé avant et après le tournoi : ces copies sont sur le même disque que la base.
Avec PostgreSQL, l'API ne fait pas cette copie : utiliser `pg_dump`.

---

## 🚀 Résumé des Commandes

| Action | Dossier | Commande |
| :--- | :--- | :--- |
| **Lancer Back** | `nat-kart-api/` | `.\mvnw.cmd spring-boot:run` |
| **Install Front** | `nat-kart/` | `npm install` (une seule fois) |
| **Lancer Front** | `nat-kart/` | `npm start` |

Si vous rencontrez des erreurs de port (ex: "Address already in use"), vérifiez qu'aucun autre processus n'utilise les ports **8081** ou **4200**, ou modifiez les configurations respectives.

Bon développement ! 
