# TP5 Spring Cloud : Configuration centralisée de la « Calculatrice »
# Guerfel Nour

**Matière :** Architecture MicroServices, MPSRCC1
**Technologies :** Spring Boot 4.0.9, Spring Cloud 2025.1.2, Java 17, Spring Cloud Config, Eureka, OpenFeign, Gateway, Swagger UI

## Description

Ce TP ajoute à l'application du TP4 un **serveur de configuration** (`config-service`, port 9999). Il lit les fichiers de propriétés dans un **dépôt Git** (`calculatrice-config-repo`) et les envoie aux microservices au démarrage. Les réglages communs (Eureka, Swagger) sont écrits une seule fois. Un profil (`dev`, `prod`) change la configuration reçue, et `POST /actuator/refresh` recharge une configuration modifiée sans redémarrer le service.

| Programme | Port | Rôle |
|---|---|---|
| eureka-service | 8761 | Annuaire des services |
| config-service | 9999 | Serveur de configuration (lit le dépôt Git) |
| calcul-service | 8081 (profil dev), 8083 (profil prod) | Calculs, client du serveur de configuration |
| historique-service | 8082 | Historique des opérations, client du serveur de configuration |
| gateway-service | 8888 | Passerelle (routes dynamiques) |

Contenu du dépôt :
- `calculatrice-spring-cloud/` : le projet Maven (pom parent et 5 modules).
- `calculatrice-config-repo.zip` : le dépôt de configuration, avec son dossier `.git` (historique).
- `images/` : les captures d'écran.

**Lancement :** eureka-service, config-service, calcul-service (8081), calcul-service (8083), historique-service, puis gateway-service. Les profils se donnent en argument : `--spring.profiles.active=dev` pour 8081, et `--server.port=8083 --spring.profiles.active=prod` pour 8083. Dans `config-service/src/main/resources/application.properties`, la ligne `spring.cloud.config.server.git.uri` doit pointer vers le dossier `calculatrice-config-repo` de votre poste (chemin absolu, préfixe `file:///`).

## Historique du dépôt de configuration

```
6f917fc Limite d'historique-service abaissee a 2, nom d'equipe modifie
ac18ab6 Limite de calcul-service relevee a 2000
c96b73c Configuration initiale de la calculatrice
```

## Résultats

**1. Annuaire Eureka.** Les quatre services sont enregistrés, dont CALCUL-SERVICE avec deux instances (8081 et 8083).

![Eureka](images/eureka.png)

**2. Le serveur de configuration lit le dépôt Git.** `GET /calcul-service/dev` renvoie trois sources (calcul-service-dev, calcul-service, application). Le champ `version` est l'identifiant du commit servi.

![Config dev](images/config-dev.png)

**3. Rechargement à chaud.** Après un commit dans le dépôt, `POST /actuator/refresh` sur historique-service renvoie la liste des propriétés modifiées, sans redémarrage.

![Refresh](images/refresh.png)

**4. Profils dev et prod.** Deux instances du même service reçoivent une configuration différente : profil `dev` (8081, limite 100) et profil `prod` (8083, limite 1 000 000), vues à travers la passerelle.

![Profils](images/profils-dev-prod.png)

**5. Origine d'une propriété.** `/actuator/env/calcul.max-operande` montre que la valeur 100 vient de `calcul-service-dev.properties` et l'emporte sur `calcul-service.properties`.

![Env](images/env-dev.png)

## Réponses aux questions

**A.4.1** Le service doit lire sa configuration avant de démarrer le client Eureka, donc il ne peut pas demander l'adresse du serveur de configuration à l'annuaire. De plus, les réglages Eureka viennent eux-mêmes du serveur de configuration : son adresse doit être écrite dans le fichier local.

**A.4.2** Les calculs continuent, car les services en marche gardent leur configuration en mémoire. Si on relance calcul-service pendant la panne, il ne reçoit rien. Avec `optional:` il démarre quand même, mais échoue si un `@Value` n'a pas de valeur par défaut (« Could not resolve placeholder »), ce qui est arrivé lors d'un essai.

**A.4.3** L'instance rafraîchie renvoie la nouvelle valeur et l'autre garde l'ancienne ; à travers la passerelle, les réponses alternent. Les instances d'un même service doivent avoir la même configuration.

**B.1** Les deux instances reçoivent la même ligne, sans que le serveur remplace les `${...}`. Chacune les remplace avec ses propres valeurs : `spring.application.name` et `server.port` viennent de son fichier local ou de la ligne de commande. Elles déclarent donc `calcul-service:8081` et `calcul-service:8083`.

**C.1** Le client retient 100. Les sources sont classées du plus spécifique au plus général et la première définition l'emporte : service + profil passe avant service seul (règle 2 du tableau A.2, avant la règle 3).

**C.2** C'est à la fois un avantage et un inconvénient. Un service sans fichier propre reçoit au moins les propriétés communes. Mais une faute dans `spring.application.name` passe sans erreur et l'échec n'apparaît que plus tard (propriété introuvable), loin de la vraie cause.

**D.1** Pour `server.port`, la source est le fichier local ou la ligne de commande, pas le dépôt. Pour `spring.application.name`, c'est le fichier local. Aucun des deux ne vient du serveur de configuration.

**D.2** Config-service arrêté, calcul-service relancé avec `optional:` : il démarre, mais plante sur `calcul.max-operande` introuvable. Sans `optional:`, il refuse de démarrer avec une erreur claire « serveur de configuration injoignable ». Conclusion : un microservice dépend de son serveur de configuration au démarrage. En production, le choix sûr est de ne pas mettre `optional:` pour échouer vite.

**D.3** On peut ne pas exposer la route `config-service` dans la passerelle (filtrer les services du localisateur, ou garder des routes statiques), et protéger le serveur par une authentification. Pour les valeurs sensibles, Spring Cloud Config permet de les chiffrer avec le préfixe `{cipher}`.

**E.1** Le refresh est une demande faite au microservice, qui relit lui-même le serveur. Le serveur de configuration ne garde rien en mémoire : il relit le dépôt à chaque requête.

**E.2**

| Cas | Relu après un refresh ? |
|---|---|
| `@Value` dans un bean `@RefreshScope` | Oui (le bean est recréé) |
| `@Value` dans un bean ordinaire | Non (garde la valeur de démarrage) |
| Attribut d'un bean `@ConfigurationProperties` | Oui (re-rempli automatiquement) |

Règle : pour une configuration modifiable à chaud, utiliser `@ConfigurationProperties` ou `@RefreshScope`. Constaté ici : `equipe` est mis à jour dans calcul-service mais pas dans historique-service.

**E.3** Pendant les essais, le serveur a servi la valeur modifiée avant tout commit : la console montre qu'il lit directement les fichiers du dossier local (`file:///`). Un serveur qui clone un dépôt distant ne verrait que les modifications validées par un commit. Le commit reste nécessaire pour l'historique et le champ `version`.

**F.1** `calculatrice.equipe` et les réglages `eureka.instance.*` viennent de `application.properties` du dépôt, que tous les services reçoivent. Il ne fallait pas les recopier dans le fichier `-prod` : le serveur envoie aussi les fichiers plus généraux.

**F.2** Il faut créer `application-prod.properties` dans le dépôt avec `eureka.instance.lease-renewal-interval-in-seconds=30`. Ce fichier ne s'applique qu'au profil `prod`, sans toucher aux autres.
