# JobBoard : microservices (Eureka + Actuator + API Gateway)

Ateliers « Implémentation Eureka server » (partie 1) et « Observabilité avec Spring Boot Actuator » (partie 2).
Module Architecture Web Distribuée, ESPRIT, 2026-2027.

**Équipe :** Yosr Thabet, Sarra Ben Othmen, Yassmine Ben Naceur, Moemen Samaali, Mohamed Mehdi Ferjani, Ahmed El Arbi

| Microservice | Technologie | Port | Nom dans Eureka | Test rapide |
|---|---|---|---|---|
| eureka | Spring Boot | 8761 | (serveur) | http://localhost:8761 |
| gateway | Spring Cloud Gateway | 8086 | GATEWAY | http://localhost:8086/swagger-ui.html |
| candidat | Spring Boot + H2 | 8081 | CANDIDAT | `/api/candidates` |
| job | Spring Boot + MySQL | 8082 | JOB | `/api/jobs` |
| candidature | Spring Boot + MySQL | 8085 | CANDIDATURE | `/api/applications` |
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

- **Tests Postman** : importer `docs/Atelier_API_Gateway.postman_collection.json`. La requête « Candidat par id »
  demande un candidat d'id 1 dans chaque instance de Candidat (base H2 vide au démarrage).
- **Rapport** : [`docs/Atelier6_API_Gateway_Rapport.docx`](../docs/Atelier6_API_Gateway_Rapport.docx)

## Tests
```powershell
.\mvnw.cmd -f job/pom.xml test     # idem pour eureka, candidat, candidature
```
Meeting : `npm test`. Notification : `pip install -r requirements-dev.txt`, puis `pytest`. Ni MySQL ni Eureka ne sont nécessaires.

## Limites
- La Gateway ne route que Candidat et Job : Candidature, Meeting et Notification s'appellent encore sur leur propre port.
- Candidature ne vérifie pas encore que le candidat et l'offre existent : il faudra appeler CANDIDAT et JOB via Eureka.
- Actuator est ouvert sans authentification : acceptable en local, à protéger en production.
