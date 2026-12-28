# JobBoard : microservices (Eureka + Actuator + API Gateway + OpenFeign + RabbitMQ + Keycloak + Docker)

Ateliers « Implémentation Eureka server » (partie 1) et « Observabilité avec Spring Boot Actuator » (partie 2).
Module Architecture Web Distribuée, ESPRIT, 2026-2027.

**Équipe :** Yosr Thabet, Sarra Ben Othmen, Yassmine Ben Naceur, Moemen Samaali, Mohamed Mehdi Ferjani, Ahmed El Arbi

| Microservice | Technologie | Port | Nom dans Eureka | Test rapide |
|---|---|---|---|---|
| eureka | Spring Boot | 8761 | (serveur) | http://localhost:8761 |
| gateway | Spring Cloud Gateway | 8086 | GATEWAY | `/api/candidates` (token requis) |
| candidat | Spring Boot + H2 | 8081 | CANDIDAT | `/api/candidates` (token requis) |
| job | Spring Boot + MySQL | 8082 | JOB | `/api/jobs` |
| candidature | Spring Boot + MySQL | 8085 | CANDIDATURE | `/mic3/candidature/applications` |
| meeting | Node.js / Express | 8083 | MEETING | `/api/meetings/hello` |
| notification | Python / FastAPI | 8084 | NOTIFICATION | `/api/notifications/hello` |

## Démarrage (PowerShell, depuis ce dossier)

1. Démarrer **MySQL** (XAMPP), puis importer dans phpMyAdmin `job/database/job_db.sql` et
   `candidature/database/candidature_db.sql`. Ces scripts suppriment et recréent leurs tables.
   Si MySQL n'utilise pas le port 3306, taper d'abord `$env:MYSQL_PORT = "3307"` dans les terminaux de job et candidature.
2. Lancer **eureka en premier**, puis chaque service dans son propre terminal :

```powershell
.\mvnw.cmd -f eureka/pom.xml spring-boot:run
.\mvnw.cmd -f candidat/pom.xml spring-boot:run
.\mvnw.cmd -f job/pom.xml spring-boot:run
.\mvnw.cmd -f candidature/pom.xml spring-boot:run
.\mvnw.cmd -f gateway/pom.xml spring-boot:run
```
```powershell
cd meeting
npm install
npm start
```
```powershell
cd notification
python -m venv venv
.\venv\Scripts\python -m pip install -r requirements.txt
.\venv\Scripts\python -m app.main
```

### Plusieurs instances
```powershell
.\mvnw.cmd -f candidat/pom.xml spring-boot:run "-Dspring-boot.run.arguments=--server.port=8091"
$env:PORT = "8093"; npm start                              # dans meeting
$env:PORT = "8094"; .\venv\Scripts\python -m app.main      # dans notification
```

## Atelier 1 : Eureka

Serveur démarré, aucune instance :

![Eureka vide](docs/captures/1-eureka-vide.png)

Les cinq services enregistrés, avec deux instances de CANDIDAT, MEETING et NOTIFICATION :

![Toutes les instances](docs/captures/2-eureka-toutes-les-instances.png)

- **Spring Boot** : dépendance `spring-cloud-starter-netflix-eureka-client`, `@EnableDiscoveryClient` et `eureka.*` dans `application.properties`.
- **Meeting** : `eureka-js-client`, configuré dans `meeting/src/config/eureka.js`.
- **Notification** : `py-eureka-client`, démarré et arrêté dans le `lifespan` de `notification/app/main.py`.

## Atelier 2 : Actuator

| Endpoint | Rôle |
|---|---|
| `/actuator/health` | Santé du service et de ses composants (`db`, `diskSpace`, `ping`...) |
| `/actuator/info` | Nom, version, description, équipe |
| `/actuator/metrics` | Mesures (mémoire, requêtes HTTP...) |
| `/actuator/loggers` | Lire ou changer le niveau des logs sans redémarrer |

Meeting et Notification exposent `/health` et `/info`, déclarés dans Eureka :

![Registre NOTIFICATION](docs/captures/5-registre-notification.png)

### Panne de la base de données
MySQL arrêté, `/actuator/health` de Job répond **503** avec `db` DOWN. Après 39 secondes dans notre essai,
Eureka affiche **DOWN** pour JOB et CANDIDATURE, qui utilisent MySQL. CANDIDAT (H2) reste UP.
Les deux services repassent UP seuls après le redémarrage de MySQL.

![MySQL arrêté](docs/captures/3-eureka-mysql-arrete.png)

### HealthIndicator personnalisé
`job/.../health/OffresHealthIndicator.java` ajoute le composant `offres` : il lit la table `job` et affiche le nombre
d'offres. Il détecte une table absente, alors que `db` vérifie seulement la connexion.

### Niveau des logs à chaud
```powershell
Invoke-RestMethod -Method Post -ContentType "application/json" -Body '{"configuredLevel":"DEBUG"}' http://localhost:8081/actuator/loggers/com.awd.candidat
```

### Question : métriques HTTP de Candidat
Mesures relevées après 10 lectures de la liste des candidats et une demande d'un candidat inexistant :

- **COUNT = 13** requêtes traitées (dont 11 sur `/api/candidates`, 1 sur `/actuator/info` et 1 en erreur 404).
- **MAX = 0,336 s** pour la requête la plus lente. MAX porte sur une fenêtre récente, il redescend donc avec le temps.
- **`?tag=status:200`** ne garde que les requêtes réussies. Il donne aussi 13 : la requête 404 est exclue, mais la
  consultation précédente de `/actuator/metrics` s'est ajoutée entre-temps.

La capture a été prise juste après : COUNT y vaut 19, car les consultations de `/actuator/metrics` comptent aussi.

![Métriques](docs/captures/4-metrics-candidat.png)

## Atelier 6 : API Gateway

La Gateway est le point d'entrée unique pour Candidat et Job. Elle trouve leurs adresses dans Eureka (`lb://`).

| Chemin sur `http://localhost:8086` | Service | Load balancing |
|---|---|---|
| `/api/candidates/**`, `/api/addresses/**` | CANDIDAT | Random |
| `/api/jobs/**`, `/api/categories/**` | JOB | Round Robin (par défaut) |
| `/swagger-ui.html` | Documentation de Candidat et Job | |

Depuis l'[atelier Keycloak](#atelier-keycloak--sécurisation-de-lapi-gateway), ces chemins exigent un token.

- **Tests Postman** : importer `docs/Atelier_API_Gateway.postman_collection.json`. La requête « Candidat par id »
  demande un candidat d'id 1 dans chaque instance de Candidat (base H2 vide au démarrage).
- **Rapport** : [`docs/Atelier6_API_Gateway_Rapport.docx`](../docs/Atelier6_API_Gateway_Rapport.docx)

## Atelier 3 : communication synchrone (OpenFeign)

Une candidature relie un candidat et une offre, stockés par CANDIDAT et JOB. Candidature les demande par HTTP avec
OpenFeign, en utilisant leur nom Eureka : aucune URL ni port dans le code.

```mermaid
sequenceDiagram
    participant C as Client
    participant A as candidature :8085
    participant E as Eureka :8761
    participant K as candidat :8081
    participant J as job :8082
    A-->>E: copie du registre (toutes les 30 s)
    C->>A: POST /mic3/candidature/applications
    A->>K: GET http://CANDIDAT/api/candidates/{id}
    K-->>A: candidat (JSON vers Candidate)
    A->>J: GET http://JOB/api/jobs/{id}
    J-->>A: offre (JSON vers JobDto)
    A-->>C: 201 Created
```

- **Clients Feign** : `CandidatClient` et `JobClient`, dans `candidature/.../client`.
- **Délais** : 2 s pour se connecter, 5 s pour lire la réponse, puis 503.
- **Logs** : chaque appel apparaît dans la console de candidature (`---> GET http://CANDIDAT/...`).

| Méthode | URL sur `http://localhost:8085` | Description |
|---|---|---|
| GET | `/mic3/candidature/candidat/{id}` | Démonstration : un candidat lu dans CANDIDAT |
| GET | `/mic3/candidature/applications?candidateId=&jobId=` | Liste (filtres optionnels) |
| GET | `/mic3/candidature/applications/{id}` | Une candidature avec son candidat et son offre (2 appels Feign) |
| POST | `/mic3/candidature/applications` | Postuler |
| PUT | `/mic3/candidature/applications/{id}` | Modifier la motivation ou la date |
| DELETE | `/mic3/candidature/applications/{id}` | Retirer une candidature |

| Situation | Réponse |
|---|---|
| Motivation absente, ou `applicationDate` dans le futur | 400 |
| Candidat ou offre introuvable (`FeignException.NotFound`) | 404 |
| Offre fermée, ou candidat ayant déjà postulé à cette offre | 409 |
| Réponse JSON illisible (`DecodeException`) | 502 |
| Service arrêté ou absent d'Eureka (`RetryableException`, `FeignException`) | 503 |

**Tester** : réimporter `candidature/database/candidature_db.sql` (la motivation est devenue obligatoire), démarrer
Eureka, candidat et job, puis candidature. Quand CANDIDAT et JOB sont visibles dans Eureka, importer
`docs/Atelier_OpenFeign.postman_collection.json` dans Postman et lancer les requêtes dans l'ordre.
La base H2 de Candidat est vide au démarrage : la première requête crée un candidat.
Pour le cas 503, arrêter candidat et lancer la dernière requête.
Depuis l'[atelier Keycloak 2](#atelier-keycloak-2--sécurisation-du-microservice-candidat), la variable `access_token` de la
collection doit contenir un token de `ahmed` (admin).

### Résultats
Scénarios exécutés avec les vrais services, sur la base MySQL :

| Scénario | Résultat |
|---|---|
| Postuler avec un candidat et une offre existants | 201 |
| Postuler une deuxième fois à la même offre | 409 |
| Fermer l'offre 3, puis postuler | 409 |
| Postuler avec un candidat inexistant | 404 |
| Arrêter candidat, puis postuler | 503 |

CANDIDAT, JOB et CANDIDATURE enregistrés dans Eureka :

![Eureka](docs/captures/6-eureka-openfeign.png)

Candidature créée (201) :

![POST 201](docs/captures/7-candidature-201.png)

Deuxième candidature à la même offre (409) :

![POST 409](docs/captures/8-candidature-409.png)

Appels Feign visibles dans la console de candidature :

![Appels Feign](docs/captures/9-appels-feign.png)

## Atelier RabbitMQ : communication asynchrone

À la création d'une offre, Job publie un message texte dans la queue `jobQueue`. Candidat le consomme et affiche une
notification dans sa console. Les deux services ne s'appellent pas directement.

```mermaid
sequenceDiagram
    participant C as Client
    participant J as job :8082
    participant R as RabbitMQ :5672
    participant K as candidat :8081
    C->>J: POST /api/jobs
    J->>J: enregistrement dans MySQL
    J->>R: message dans jobQueue
    J-->>C: 201 Created
    R-->>K: message (tout de suite, ou au redémarrage de candidat)
    K->>K: notification dans la console
```

| Classe | Service | Rôle |
|---|---|---|
| `producer/JobProducer` | job | Publie dans `jobQueue` avec `RabbitTemplate` |
| `service/JobService` | job | `create()` enregistre l'offre, puis appelle le producteur |
| `config/RabbitMQConfig` | candidat | Déclare la queue durable `jobQueue` |
| `consumer/JobConsumer` | candidat | Écoute la queue avec `@RabbitListener` |

**Installer RabbitMQ (Windows)** : installer Erlang, puis RabbitMQ. Ensuite, dans une invite de commande ouverte en
administrateur, depuis le dossier `sbin` de RabbitMQ :
```powershell
.\rabbitmq-plugins.bat enable rabbitmq_management
.\rabbitmq-service.bat start
```
Ou avec Docker, sans installer Erlang :
```powershell
docker run -d --name rabbitmq -p 127.0.0.1:5672:5672 -p 127.0.0.1:15672:15672 rabbitmq:4.3.9-management
```
Interface web : http://localhost:15672 (guest / guest).

**Tester** : démarrer RabbitMQ, Eureka, **candidat** (il crée la queue), puis job. Importer
`docs/Atelier_RabbitMQ.postman_collection.json` dans Postman et créer une offre. Pour voir l'intérêt de la queue, arrêter
candidat, créer une autre offre : le message attend dans `jobQueue` (Ready). Il est affiché au redémarrage de candidat.

### Résultats de l'atelier RabbitMQ
Tests exécutés avec RabbitMQ 4.3.9 et MySQL 8.4 dans Docker :

| Scénario | Réponse de job | `jobQueue` | Candidat |
|---|---|---|---|
| Créer une offre, candidat démarré | 201 | Ready 0, 1 consommateur | Notification affichée |
| Créer une offre, candidat arrêté | 201 | Ready 1, 0 consommateur | (arrêté) |
| Redémarrer candidat | | Ready 0, 1 consommateur | Notification affichée |
| Créer une offre, RabbitMQ arrêté | 500 | | |

Console de job :
```
Notification envoyée à RabbitMQ : Nouvelle offre disponible : Développeur Java
```
Console de candidat :
```
===========================
   NOUVELLE NOTIFICATION   
===========================
Nouvelle offre disponible : Développeur Java
===========================
```

**Si RabbitMQ est arrêté** : les deux services restent UP et les lectures fonctionnent, mais la création d'une offre
échoue (erreur 500) et l'offre n'est pas enregistrée.

## Atelier Keycloak : sécurisation de l'API Gateway

La Gateway est un **OAuth2 Resource Server** : elle vérifie la signature, l'émetteur et l'expiration du JWT émis par
Keycloak avant de router la requête. Sans token valide, elle répond **401** et le microservice n'est pas appelé.

```mermaid
sequenceDiagram
    participant P as Postman
    participant K as Keycloak :8089
    participant G as gateway :8086
    participant C as candidat :8081
    P->>G: GET /api/candidates (sans token)
    G-->>P: 401 Unauthorized
    P->>K: POST /token (client_id, client_secret)
    K-->>P: access token (JWT)
    P->>G: GET /api/candidates + Authorization: Bearer
    G->>K: clés publiques (JWKS)
    G->>C: GET /api/candidates
    C-->>P: 200 OK (via la Gateway)
```

| Fichier de `gateway` | Ajout |
|---|---|
| `pom.xml` | `webflux`, `oauth2-resource-server` et `security` |
| `SecurityConfig.java` | `/eureka/**` ouvert, toutes les autres routes exigent un JWT |
| `application.properties` | `issuer-uri` du realm `JobBoardKeycloack` |

**Adaptations de l'énoncé à notre projet**

| Énoncé | Ici | Raison |
|---|---|---|
| Gateway sur 8093 | 8086 | Port de notre Gateway ; 8093 sert à la deuxième instance de Meeting |
| `/candidats` | `/api/candidates` | Chemin de notre microservice Candidat |
| `spring-boot-starter-security-oauth2-resource-server` | `spring-boot-starter-oauth2-resource-server` | Nom du starter avec Spring Boot 3.5 (l'autre est celui de Spring Boot 4) |
| Keycloak sur 8080 ou 8089 | 8089 | 8080 est le port du monolithe |

### 1. Démarrer Keycloak
Avec Docker :
```powershell
docker run -d --name keycloak -p 127.0.0.1:8089:8080 -e KC_BOOTSTRAP_ADMIN_USERNAME=admin -e KC_BOOTSTRAP_ADMIN_PASSWORD=admin quay.io/keycloak/keycloak:26.4.0 start-dev
```
Ou sans Docker, depuis le dossier de Keycloak :
```powershell
.\bin\kc.bat start-dev --http-port=8089
```

### 2. Configurer Keycloak (http://localhost:8089)
1. **Manage realms > Create realm** : `JobBoardKeycloack` (respecter l'orthographe, elle figure dans `issuer-uri`).
2. **Clients > Create client** : OpenID Connect, Client ID `gateway`.
3. **Capability config** : Client authentication **On**, Standard flow et **Service accounts roles** cochés.
4. **Login settings** : Root URL et Home URL `http://localhost:8086`. Admin URL (même valeur) se remplit ensuite dans
   l'onglet Settings du client.
5. **Clients > gateway > Credentials** : copier le Client Secret.

### 3. Tester
Démarrer Eureka, candidat, puis gateway. Quand CANDIDAT et GATEWAY sont visibles dans Eureka, importer
`docs/Atelier_Keycloak.postman_collection.json` dans Postman, renseigner la variable `client_secret` de la collection
et lancer les requêtes dans l'ordre. Ne pas committer le secret.

| Requête | Réponse attendue |
|---|---|
| `GET /api/candidates` sans token | 401 |
| `POST` sur le `token_endpoint` (Client Credentials) | 200 et `access_token` |
| `GET /api/candidates` avec le token | 200 |

**Conséquence** : toutes les routes de la Gateway exigent un token, y compris `/swagger-ui.html` et la collection de
l'atelier 6. Le Swagger de chaque service reste accessible sur son propre port.

## Atelier Keycloak 2 : sécurisation du microservice Candidat

Candidat vérifie maintenant lui-même le token, même quand il est appelé directement sur le port 8081. Il lit aussi les
rôles du client Keycloak `candidat-service` pour décider qui peut modifier les données.

| Requête sur `/api/candidates` et `/api/addresses` | Sans token valide | `user` (amine) | `admin` (ahmed) |
|---|---|---|---|
| GET | 401 | 200 | 200 |
| POST, PUT, DELETE | 401 | 403 | autorisé |

La lecture accepte tout token valide du realm, y compris celui du client `gateway` de l'atelier précédent, qui n'a pas de rôle.
`/actuator/**` et Swagger restent ouverts. La console H2 (`/h2`) n'est plus accessible depuis le navigateur.

| Fichier | Ajout |
|---|---|
| `candidat/pom.xml` | `security` et `oauth2-resource-server` (qui contient déjà `spring-security-oauth2-jose`) |
| `candidat/.../config/SecurityConfig.java` | Token obligatoire, lecture des rôles dans `resource_access.candidat-service.roles` |
| `candidat/.../controller/*.java` | `@PreAuthorize("hasRole('admin')")` sur les méthodes d'écriture |
| `candidat/.../application.properties` | `issuer-uri` et `jwk-set-uri` |
| `candidature/.../client/TokenRelayInterceptor.java` | Transmet le token reçu dans les appels Feign, sinon Candidat répond 401 |

**Adaptations de l'énoncé à notre projet**

| Énoncé | Ici | Raison |
|---|---|---|
| Realm `Job_Board_Realm` | `JobBoardKeycloack` | La Gateway et Candidat doivent accepter le même token, donc le même émetteur |
| Keycloak sur 8080, Candidat sur 8088 | 8089 et 8081 | Ports de notre projet |
| `jwt(Customizer.withDefaults())` | Convertisseur de rôles | Par défaut, Spring ne lit pas les rôles de Keycloak |

### 1. Configurer Keycloak
Dans le realm `JobBoardKeycloack` :
1. **Clients > Create client** : Client ID `candidat-service`. Client authentication **On** ; Standard flow,
   **Direct access grants** et Service accounts roles cochés.
2. **Clients > candidat-service > Roles** : créer `admin` et `user`.
3. **Users > Create new user** : `ahmed` et `amine`, avec email, prénom et nom (sinon Keycloak peut répondre
   « Account is not fully set up »). Onglet **Credentials** : définir un mot de passe, **Temporary** sur Off.
4. **Users > Role mapping > Assign role > Client roles** : `candidat-service admin` à ahmed, `candidat-service user` à amine.

### 2. Tester
Démarrer Eureka, candidat et gateway. Importer `docs/Atelier_Keycloak_Candidat.postman_collection.json` dans Postman,
renseigner `client_secret` (onglet Credentials du client `candidat-service`), `password_ahmed` et `password_amine`, puis
lancer les requêtes dans l'ordre. Ne pas committer ces valeurs.

Dans Swagger (http://localhost:8081/swagger-ui.html), coller le token dans **Authorize**.

## Atelier Docker 1 : dockerisation d'un microservice

Chaque service Spring Boot a son `Dockerfile`, à la racine de son dossier. Celui de Candidat :
```dockerfile
FROM eclipse-temurin:17
EXPOSE 8081
ADD target/candidat-0.0.1-SNAPSHOT.jar candidat.jar
ENTRYPOINT ["java", "-jar", "candidat.jar"]
```

| Instruction | Rôle |
|---|---|
| `FROM` | Image de base : Java 17 |
| `EXPOSE` | Port de l'application dans le conteneur (documentation, ne publie rien) |
| `ADD` | Copie le jar généré par Maven dans l'image |
| `ENTRYPOINT` | Commande exécutée au démarrage du conteneur |

### Image et conteneur en local
```powershell
.\mvnw.cmd -f candidat/pom.xml clean install
docker build -t candidat ./candidat
docker run -d -p 8083:8081 --name candidatContainer candidat
```
`8083` est le port sur la machine, `8081` celui de l'application dans le conteneur. Tester http://localhost:8083/swagger-ui.html
et http://localhost:8083/actuator/health. `/api/candidates` répond **401** : ce service exige un token depuis le chapitre 8,
et ce conteneur seul ne peut pas joindre Keycloak. Pour l'essai complet, voir l'atelier Docker 2.

L'erreur de connexion à Eureka dans `docker logs candidatContainer` est normale : le conteneur est seul.
Ensuite : `docker rm -f candidatContainer`.

### Docker Hub
Remplacer `<username>` par son nom d'utilisateur Docker Hub :
```powershell
docker login
docker tag candidat <username>/candidat:1.0
docker push <username>/candidat:1.0
```

### KillerCoda
Sur https://killercoda.com : **Playgrounds > Ubuntu**, puis :
```bash
docker pull <username>/candidat:1.0
docker run -d -p 8082:8081 --name candidat1 <username>/candidat:1.0
docker ps
curl http://localhost:8082/actuator/health
curl -i http://localhost:8082/api/candidates    # 401 : token requis
```
Dans le navigateur : menu en haut à droite > **Traffic / Ports** > port `8082` > Access, puis ajouter `/swagger-ui.html`.

## Atelier Docker 2 : application multi-conteneurs (docker-compose)

[`docker-compose.yml`](docker-compose.yml) construit les images et lance 8 conteneurs avec une seule commande.

| Conteneur | Port | Rôle |
|---|---|---|
| eureka | 8761 | Registre |
| gateway | 8086 | Point d'entrée |
| candidat, job, candidature | 8081, 8082, 8085 | Microservices |
| mysqldb | 3307 | Bases `job_db` et `candidature_db`, créées au premier démarrage |
| rabbitmq | 5672, 15672 | Queue `jobQueue` (guest / guest) |
| keycloak | 8089 | Tokens (admin / admin), realm `JobBoardKeycloack` importé au premier démarrage |

Meeting et Notification n'y sont pas : leur code cherche Eureka sur `localhost`, ce qui ne fonctionne pas dans un conteneur.

**Adaptations de l'énoncé à notre projet**

| Énoncé | Ici | Raison |
|---|---|---|
| Serveur de configuration | Absent | Notre projet n'en a pas |
| Changer `localhost` dans `application.properties` | Variables d'environnement dans `docker-compose.yml` | Les services démarrent toujours aussi sans Docker |
| `mysql:5.6` sur 3306 | `mysql:8.4` sur 3307 | 5.6 n'est plus maintenu ; 3306 est le port de XAMPP |
| `depends_on` simple | Avec `condition: service_healthy` | Job s'arrête si MySQL n'est pas encore prêt |
| Realm exporté puis importé à la main | [`JobBoardKeycloack-realm.json`](docker/keycloak/JobBoardKeycloack-realm.json) importé par `--import-realm` | Aucune étape manuelle |
| `version: '3.9'` | Absent | Obsolète, Docker Compose affiche un avertissement |

### 1. Lancer
Arrêter d'abord les services, RabbitMQ et Keycloak lancés sans Docker : ils utilisent les mêmes ports.
```powershell
foreach ($m in "eureka","candidat","job","candidature","gateway") { .\mvnw.cmd -f $m/pom.xml clean package -DskipTests }
docker compose up -d --build
docker compose ps
```
Le premier démarrage peut prendre plusieurs minutes, surtout pour Keycloak : attendre que http://localhost:8089 s'ouvre et que
CANDIDAT, JOB, CANDIDATURE et GATEWAY soient UP dans http://localhost:8761 avant de tester.

### 2. Préparer Keycloak
Le fichier du realm contient les clients, les rôles et les utilisateurs, mais **ni mot de passe ni secret**. Une seule fois,
dans http://localhost:8089 (admin / admin), realm `JobBoardKeycloack` :
1. **Users** > ahmed, puis amine > **Credentials** > Set password, **Temporary** sur Off.
2. **Clients** > gateway, puis candidat-service > **Credentials** : copier le Client Secret.

Pour utiliser son propre realm, l'exporter avec Keycloak local arrêté, puis l'importer par **Create realm > Browse**
(supprimer d'abord celui du même nom) :
```powershell
.\bin\kc.bat export --realm JobBoardKeycloack --file JobBoardKeycloack-export.json
```
Ne pas committer cet export : il contient les secrets.

### 3. Tester
Les collections Postman de `docs/` fonctionnent sans changement, car les ports sont les mêmes : `Atelier_Keycloak`,
`Atelier_Keycloak_Candidat`, `Atelier_RabbitMQ` et `Atelier_OpenFeign`. Les notifications RabbitMQ s'affichent avec
`docker compose logs candidat`.

| Commande | Effet |
|---|---|
| `docker compose logs -f job` | Logs d'un service |
| `docker compose down` | Supprime les conteneurs, garde les données |
| `docker compose down -v` | Supprime aussi les bases et le realm |

### 4. Docker Hub et KillerCoda
```powershell
docker login
$env:DOCKERHUB_USER = "<username>"
docker compose build
docker compose push
```
Sur KillerCoda, cloner le projet évite de recopier le fichier, le script SQL et le realm. `--no-build` utilise les images
de Docker Hub sans avoir à supprimer les lignes `build` :
```bash
git clone -b chapitre-9 https://github.com/yasmine-byte/webDistribu-e.git
cd webDistribu-e/microservices
export DOCKERHUB_USER=<username>
docker compose pull
docker compose up -d --no-build
docker ps
```
Ouvrir ensuite le port `8761` dans **Traffic / Ports**. Demander les tokens avec `curl` depuis le terminal
(`http://localhost:8089/...`) : par l'adresse publique, l'émetteur du token serait différent et la Gateway le refuserait.

## Tests
```powershell
.\mvnw.cmd -f job/pom.xml test     # idem pour eureka, candidat, candidature
```
Meeting : `npm test`. Notification : `pip install -r requirements-dev.txt`, puis `pytest`. Ni MySQL, ni Eureka, ni RabbitMQ, ni Keycloak ne sont nécessaires.

## Limites
- La Gateway ne route que Candidat et Job : Candidature, Meeting et Notification s'appellent encore sur leur propre port.
- Supprimer un candidat ou une offre ne supprime pas ses candidatures : lire une telle candidature répond 404.
- Seuls la Gateway et Candidat vérifient le token : les autres services, appelés directement sur leur port, restent ouverts.
- Actuator est ouvert sans authentification : acceptable en local, à protéger en production.
