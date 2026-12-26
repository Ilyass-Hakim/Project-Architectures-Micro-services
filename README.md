# EBank — Architecture micro-services et agent IA

Projet « Microservices and Agentic Architecture Project » (Pr Mohamed Youssfi, EMSI), réalisé par Ilyass Hakim.

![Java](https://img.shields.io/badge/Java-21-ED8B00?logo=openjdk&logoColor=white)
![Spring Boot](https://img.shields.io/badge/Spring_Boot-4.1.1-6DB33F?logo=springboot&logoColor=white)
![Spring Cloud](https://img.shields.io/badge/Spring_Cloud-2025.1.3-6DB33F?logo=spring&logoColor=white)
![Spring AI](https://img.shields.io/badge/Spring_AI-2.0.2-6DB33F?logo=spring&logoColor=white)
![Angular](https://img.shields.io/badge/Angular-21-DD0031?logo=angular&logoColor=white)
![Keycloak](https://img.shields.io/badge/Keycloak-26-4D4D4D?logo=keycloak&logoColor=white)
![Apache Kafka](https://img.shields.io/badge/Apache_Kafka-4.0-231F20?logo=apachekafka&logoColor=white)
![Docker](https://img.shields.io/badge/Docker-Compose-2496ED?logo=docker&logoColor=white)
![Telegram](https://img.shields.io/badge/Telegram-Bot-26A5E4?logo=telegram&logoColor=white)

Une banque en ligne découpée en micro-services Spring Cloud, sécurisée par Keycloak, avec :

- une application **Angular** pour les clients et les conseillers ;
- un service de **demandes de crédit** alimenté par deux canaux : le web et **Telegram** ;
- un **agent IA** Spring AI qui utilise les micro-services par le protocole **MCP** ;
- une **analyse en temps réel** des opérations bancaires avec **Kafka Streams**.

## Sommaire

- [Architecture](#architecture)
- [Services](#services)
- [Technologies](#technologies)
- [Partie 1 : micro-services](#partie-1--micro-services)
- [Partie 2 : agent IA et MCP](#partie-2--agent-ia-et-mcp)
- [Partie 3 : E-Bank — Suite](#partie-3--e-bank--suite)
- [Lancement](#lancement)
- [Comptes de démo](#comptes-de-démo)
- [Scénarios de démo](#scénarios-de-démo)
- [Tests](#tests)
- [Démo (captures d'écran)](#démo-captures-décran)

## Architecture

```mermaid
flowchart LR
    subgraph users["Utilisateurs"]
        clientUser["Client"]
        advisorUser["Conseiller"]
        telegramUser["Client sur Telegram"]
    end

    angular["EBank-Web (Angular) :4300"]
    keycloak["Keycloak :8180<br/>realm ebank<br/>rôles CLIENT / ADVISOR / AGENT"]
    gateway["Gateway-Service :8888"]
    eureka["Discovery-Service (Eureka) :8761"]
    config["Config-Service :9999<br/>configuration centralisée"]

    customer["Customer-Service :8081"]
    ebank["EBank-Service :8082"]
    credit[("Credit-Service :8083<br/>+ base crédit")]
    analytics["Analytics-Service :8084<br/>Kafka Streams"]
    kafka[["Kafka :9092<br/>topics bank-operations, credit-events"]]

    agent["AI-Agent-Service :8090<br/>chatbot IA + client MCP"]
    llm[("LLM<br/>OpenAI / compatible")]
    telegramApi["Telegram Bot API"]

    clientUser -->|"connexion OIDC"| angular
    advisorUser -->|"connexion OIDC"| angular
    angular <-->|"OIDC + PKCE"| keycloak
    angular -->|"REST + jeton JWT"| gateway

    gateway --> customer
    gateway --> ebank
    gateway -->|"parcours 1 : dépôt web"| credit
    gateway -->|"tableau de bord (SSE)"| analytics
    gateway -. "valide les jetons" .-> keycloak

    ebank -->|"OpenFeign + Circuit Breaker"| customer
    credit -->|"OpenFeign (e-mail du jeton)"| customer
    ebank -->|"événement par opération"| kafka
    credit -->|"événement par dépôt / décision"| kafka
    kafka --> analytics

    telegramUser --> telegramApi --> agent
    agent <--> llm
    agent -->|"jeton client credentials"| keycloak
    agent -->|"MCP via /mcp/*"| gateway
    gateway -->|"parcours 2 : MCP (rôle AGENT)"| credit

    credit -. "valide les jetons" .-> keycloak
    analytics -. "valide les jetons" .-> keycloak
    customer -.-> eureka
    ebank -.-> eureka
    credit -.-> eureka
    analytics -.-> eureka
    gateway -.-> eureka
    agent -.-> eureka

    config -. "configuration au démarrage" .-> customer
    config -.-> ebank
    config -.-> credit
    config -.-> analytics
    config -.-> gateway
    config -.-> agent
```

**Les deux parcours de dépôt d'une demande de crédit :**

1. **Web** : le client connecté dans Angular saisit le montant et la durée, vérifie le récapitulatif, confirme. Angular appelle `POST /api/credits` par la Gateway avec son jeton. Credit-Service retrouve le client à partir de l'e-mail du jeton, jamais à partir du corps de la requête.
2. **Telegram** : le client lie d'abord son compte Telegram depuis Angular, avec un code à usage unique. Ensuite, il écrit au bot en langage naturel. Le LLM recueille le montant et la durée et prépare un récapitulatif. Le bot affiche alors les boutons **Confirmer / Annuler**. Seul le clic sur Confirmer déclenche l'appel MCP `submitCreditRequest`, qui passe par la Gateway (`/mcp/credit`) jusqu'à Credit-Service. L'identifiant du chat vient de Telegram, jamais du LLM.

**Rôle de Keycloak :**

- Angular se connecte en OIDC (code + PKCE).
- La Gateway valide les jetons à l'entrée : sans jeton valide, `/api/credits/**`, `/api/analytics/**` et `/mcp/credit` répondent 401 avant d'atteindre les services.
- Credit-Service et Analytics-Service valident aussi les jetons (OAuth 2.0, Spring Security) et appliquent les droits par rôle côté serveur.
- L'agent IA obtient son propre jeton (client credentials, rôle `AGENT`) pour appeler le serveur MCP de Credit-Service.

**Rôle de Config-Service :** au démarrage, chaque micro-service récupère sa configuration auprès de Config-Service (Spring Cloud Config Server) : une configuration commune (Eureka, Kafka, Keycloak) et une configuration propre au service. L'import est déclaré `optional`, donc un service démarre quand même avec sa configuration locale si Config-Service n'est pas lancé.

## Services

| Service | Port | Rôle |
|---|---|---|
| `Config-Service` | 9999 | Configuration centralisée (Spring Cloud Config Server, dépôt `config-repo`) |
| `Discovery-Service` | 8761 | Annuaire Eureka |
| `Gateway-Service` | 8888 | Point d'entrée unique (Spring Cloud Gateway), validation des jetons Keycloak, routes MCP, CORS |
| `Customer-Service` | 8081 | Clients (JPA + H2), API REST, Swagger, serveur MCP |
| `EBank-Service` | 8082 | Comptes et opérations, OpenFeign + Circuit Breaker, publication Kafka, serveur MCP |
| `Credit-Service` | 8083 | Demandes de crédit (base H2 persistante), liaison Telegram, serveur MCP sécurisé, publication Kafka des dépôts et décisions |
| `Analytics-Service` | 8084 | Statistiques en temps réel (Kafka Streams) : opérations par compte et par période, indicateurs des demandes de crédit, flux SSE |
| `AI-Agent-Service` | 8090 | Agent Spring AI, client MCP, bot Telegram |
| `Discord-Bot-Service` | 8091 | Bot Discord qui appelle l'agent par la Gateway |
| `EBank-Web` | 4300 | Application Angular (espace client, espace conseiller) |
| Keycloak (Docker) | 8180 | Fournisseur d'identité, realm `ebank` |
| Kafka (Docker) | 9092 | Bus d'événements |
| Kafka UI (Docker) | 8085 | Consultation des topics |

## Technologies

| | Outil | Utilisation dans le projet |
|---|---|---|
| ![Java](https://img.shields.io/badge/-Java_21-ED8B00?logo=openjdk&logoColor=white) | Java 21 | Langage des micro-services |
| ![Maven](https://img.shields.io/badge/-Maven-C71A36?logo=apachemaven&logoColor=white) | Maven | Build, POM racine multi-modules |
| ![Spring Boot](https://img.shields.io/badge/-Spring_Boot_4.1.1-6DB33F?logo=springboot&logoColor=white) | Spring Boot | Base de tous les services (Web MVC, Data JPA, Data REST, validation) |
| ![Spring Cloud](https://img.shields.io/badge/-Spring_Cloud_2025.1.3-6DB33F?logo=spring&logoColor=white) | Spring Cloud | Config Server, Eureka, Gateway, OpenFeign, Circuit Breaker Resilience4J |
| ![Spring Security](https://img.shields.io/badge/-Spring_Security-6DB33F?logo=springsecurity&logoColor=white) | Spring Security | APIs protégées par OAuth 2.0 (resource server JWT) |
| ![Spring AI](https://img.shields.io/badge/-Spring_AI_2.0.2-6DB33F?logo=spring&logoColor=white) | Spring AI | Agent IA, serveurs et clients MCP, mémoire de conversation |
| ![H2](https://img.shields.io/badge/-H2_Database-004088) | H2 | Base de données en mémoire de chaque service |
| ![Kafka](https://img.shields.io/badge/-Apache_Kafka_4.0-231F20?logo=apachekafka&logoColor=white) | Apache Kafka + Kafka Streams | Événements des opérations, statistiques en temps réel |
| ![Keycloak](https://img.shields.io/badge/-Keycloak_26-4D4D4D?logo=keycloak&logoColor=white) | Keycloak | Authentification OIDC, rôles CLIENT / ADVISOR / AGENT |
| ![Angular](https://img.shields.io/badge/-Angular_21-DD0031?logo=angular&logoColor=white) | Angular + keycloak-js | Espace client et espace conseiller |
| ![TypeScript](https://img.shields.io/badge/-TypeScript-3178C6?logo=typescript&logoColor=white) | TypeScript | Langage de l'application Angular |
| ![Node.js](https://img.shields.io/badge/-Node.js-5FA04E?logo=nodedotjs&logoColor=white) | Node.js / npm | Serveur de développement Angular |
| ![OpenAI](https://img.shields.io/badge/-OpenAI_API-412991?logo=openai&logoColor=white) | API OpenAI (ou compatible, ex. Groq) | Modèle de langage de l'agent |
| ![Telegram](https://img.shields.io/badge/-Telegram-26A5E4?logo=telegram&logoColor=white) | TelegramBots | Chatbot : dépôt et suivi des demandes de crédit |
| ![Discord](https://img.shields.io/badge/-Discord-5865F2?logo=discord&logoColor=white) | JDA | Chatbot Discord |
| ![Docker](https://img.shields.io/badge/-Docker-2496ED?logo=docker&logoColor=white) | Docker Compose | Kafka, Kafka UI, Keycloak |
| ![Swagger](https://img.shields.io/badge/-Swagger-85EA2D?logo=swagger&logoColor=black) | springdoc-openapi | Documentation Swagger UI des APIs |
| ![Postman](https://img.shields.io/badge/-Postman-FF6C37?logo=postman&logoColor=white) | Postman | Collection de tests des APIs |
| ![IntelliJ IDEA](https://img.shields.io/badge/-IntelliJ_IDEA-000000?logo=intellijidea&logoColor=white) | IntelliJ IDEA | Développement et lancement des services |

## Partie 1 : micro-services

### Customer-Service

| Méthode | URL | Description |
|---|---|---|
| `GET` | `/api/customers` | Liste des clients |
| `GET` | `/api/customers/{id}` | Un client |
| `GET` | `/api/customers/search?keyword=ima` | Recherche par nom |
| `GET` | `/api/customers/by-email?email=` | Client à partir de son e-mail |
| `POST` | `/api/customers` | Créer un client |
| `PUT` | `/api/customers/{id}` | Modifier un client |
| `DELETE` | `/api/customers/{id}` | Supprimer un client |

Spring Data REST expose aussi `/customers`. Trois clients sont créés au démarrage : Mohamed, Imane et Yassine.

### EBank-Service

| Méthode | URL | Description |
|---|---|---|
| `GET` | `/api/bankAccounts` | Liste des comptes, chacun avec son client (OpenFeign) |
| `GET` | `/api/bankAccounts/{id}` | Un compte |
| `GET` | `/api/bankAccounts/customer/{customerId}` | Les comptes d'un client |
| `POST` | `/api/bankAccounts` | Créer un compte (le client doit exister) |
| `PUT` / `DELETE` | `/api/bankAccounts/{id}` | Modifier / supprimer un compte |
| `POST` | `/api/bankAccounts/{id}/operations` | Crédit ou débit (`{"type":"CREDIT","amount":1500,"description":"..."}`) |
| `GET` | `/api/bankAccounts/{id}/operations` | Historique des opérations |

Spring Data REST expose aussi `/bankAccounts`.

### OpenFeign et Circuit Breaker

- Le client OpenFeign est `EBank-Service/.../clients/CustomerRestClient.java` (`@FeignClient(name = "customer-service")`).
- Chaque appel passe par un disjoncteur Resilience4J (`config/CircuitBreakerConfiguration.java`) :
  - décision sur les 10 derniers appels, au moins 5 appels ;
  - ouverture à partir de 50 % d'échecs, pendant 10 s ;
  - un appel de plus de 3 s compte comme un échec ;
  - un 404 (client inexistant) n'est pas une panne.
- Si Customer-Service est arrêté, le fallback (`CustomerRestClientFallbackFactory`) renvoie un client « Not available » : la liste des comptes reste disponible. La création d'un compte est refusée avec un 503, car le client ne peut pas être vérifié.

### Gateway, Discovery et Swagger

- Routes déclarées : `/api/customers`, `/api/bankAccounts`, `/api/credits`, `/api/analytics`, `/chat`, et les routes MCP `/mcp/customer`, `/mcp/ebank`, `/mcp/credit`.
- Routes dynamiques, créées pour chaque service d'Eureka : `http://localhost:8888/customer-service/api/customers`, `http://localhost:8888/ebank-service/api/bankAccounts`.
- Tableau de bord Eureka : http://localhost:8761
- Swagger UI :
  - Customer-Service : http://localhost:8081/swagger-ui.html
  - EBank-Service : http://localhost:8082/swagger-ui.html
  - Credit-Service : http://localhost:8083/swagger-ui.html

## Partie 2 : agent IA et MCP

### Serveurs MCP

| Serveur MCP | URL | Outils |
|---|---|---|
| `customer-mcp-server` | http://localhost:8081/mcp | `getAllCustomers`, `getCustomerById`, `searchCustomers`, `createCustomer` |
| `ebank-mcp-server` | http://localhost:8082/mcp | `getAllBankAccounts`, `getBankAccountById`, `getBankAccountsByCustomer`, `createBankAccount` |
| `credit-mcp-server` | http://localhost:8083/mcp (rôle `AGENT`) | `linkTelegramAccount`, `isTelegramAccountLinked`, `submitCreditRequest`, `getMyCreditRequests`, `getCreditRequestStatus` |

L'agent IA joint ces trois serveurs **à travers la Gateway** : `http://localhost:8888/mcp/customer`, `/mcp/ebank` et `/mcp/credit`. La Gateway exige un jeton valide pour `/mcp/credit`.

Les tests `CustomerMcpServerTests`, `EBankMcpServerTests` et `CreditMcpServerTests` jouent le rôle de client MCP : connexion, liste des outils et appels.

### Agent IA (AI-Agent-Service)

- `EbankAiAgent` : un `ChatClient` Spring AI qui reçoit les outils MCP et une mémoire de conversation (`MessageChatMemoryAdvisor`).
- API REST : `GET /chat?query=...&conversationId=...`, directement sur le port 8090 ou par la Gateway.
- Exemples :
  - http://localhost:8888/chat?query=Quels%20sont%20les%20comptes%20de%20Imane%20%3F
  - http://localhost:8888/chat?query=Ouvre%20un%20compte%20courant%20de%201000%20MAD%20pour%20Yassine

### Chatbots Telegram et Discord

- **Telegram** (`@ebank_ilyass_bot`) : intégré à AI-Agent-Service (long polling). `/start` affiche l'accueil ; chaque chat Telegram a sa propre mémoire.
- **Discord** : service séparé `Discord-Bot-Service`. Le bot répond aux messages privés et quand on le mentionne dans un salon ; il appelle l'agent par la Gateway.

## Partie 3 : E-Bank — Suite

### Config-Service (configuration centralisée)

- Spring Cloud Config Server sur le port 9999, en mode `native` : les fichiers de configuration sont dans `Config-Service/Config-Service/src/main/resources/config-repo/`. On peut pointer vers un autre dossier avec la variable `CONFIG_REPO_LOCATION`.
- `config-repo/application.properties` contient la configuration commune à tous les services : Eureka, Kafka, Keycloak, Actuator.
- `config-repo/<nom-du-service>.properties` contient la configuration propre à un service : `credit-service.properties`, `analytics-service.properties`, `ebank-service.properties`, `ai-agent-service.properties`.
- Customer, EBank, Credit, Analytics, Gateway et AI-Agent déclarent `spring.config.import=optional:configserver:${CONFIG_SERVER_URL:http://localhost:9999}`.
- Vérification :
  - http://localhost:9999/credit-service/default affiche la configuration servie à Credit-Service ;
  - http://localhost:8083/actuator/health affiche `clientConfigServer: UP` avec les sources `configserver:...`.

### Credit-Service

- Une demande a une référence (`CR-20261222-6T67HM`), un montant (1 000 à 5 000 000 MAD), une durée (6 à 360 mois), un canal (`WEB` ou `TELEGRAM`) et un statut (`PENDING`, `ACCEPTED`, `REJECTED`).
- Le conseiller accepte ou refuse avec un motif. Un refus sans motif est rejeté (400), et une demande déjà traitée garde sa décision (409).

| Méthode | URL | Rôle | Description |
|---|---|---|---|
| `POST` | `/api/credits` | CLIENT | Déposer une demande |
| `GET` | `/api/credits/me` | CLIENT | Mes demandes |
| `GET` | `/api/credits/{reference}` | CLIENT propriétaire ou ADVISOR | Une demande |
| `GET` | `/api/credits?status=&from=&to=` | ADVISOR | Toutes les demandes, filtrées |
| `POST` | `/api/credits/{reference}/decision` | ADVISOR | Accepter / refuser avec motif |
| `GET` | `/api/credits/stats?from=&to=` | ADVISOR | En attente, acceptées, refusées, délai moyen dépôt → décision |
| `POST` | `/api/credits/telegram/link-code` | CLIENT | Code de liaison Telegram (10 min, usage unique) |
| `GET` / `DELETE` | `/api/credits/telegram/link` | CLIENT | Statut de la liaison / délier |

### Telegram via MCP

- `/lier CODE` lie le chat Telegram au client qui a généré le code dans Angular.
- Les outils MCP de Credit-Service ne sont **pas** donnés au LLM. Le LLM n'a que trois outils locaux :
  - `prepareCreditRequest` prépare un brouillon et ne crée rien ;
  - `getMyCreditRequests` et `getCreditRequestStatus` assurent le suivi.
- Le bot affiche le récapitulatif avec **Confirmer / Annuler**. Au clic sur Confirmer, le code de l'agent appelle `submitCreditRequest` avec l'identifiant du chat.
- Un brouillon annulé, remplacé ou non confirmé dans les 10 minutes **ne crée aucune demande**.
- **Extension « suivi des demandes via Telegram »** : « où en sont mes demandes ? » liste les demandes du client lié, avec leur statut et leur motif.

### Analyse en temps réel (Kafka)

- EBank-Service publie un événement sur le topic `bank-operations` après chaque opération validée.
- Credit-Service publie un événement sur le topic `credit-events` à chaque dépôt et à chaque décision, quel que soit le canal. Au démarrage, il republie l'état de toutes ses demandes, pour qu'Analytics reste synchronisé.
- Analytics-Service garde le dernier état de chaque demande (Kafka Streams, table `credit-requests-store`) et calcule les indicateurs du conseiller : en attente, acceptées, refusées, délai moyen dépôt → décision, nombre par canal, filtrés par période de dépôt (`GET /api/analytics/credits/stats?from=&to=`). Chaque événement crédit est poussé au tableau de bord par SSE.
- Analytics-Service calcule avec Kafka Streams, par compte, le nombre d'opérations et les cumuls des crédits et des débits. Il le fait au total et par fenêtre d'une minute (rétention 7 jours).
- `GET /api/analytics/accounts`, `/accounts/{id}`, `/windows`, et le flux SSE `/api/analytics/stream`, réservés au conseiller.

### Sécurité Keycloak

- Le client ne peut déposer et consulter que **ses** demandes : son identité vient de l'e-mail du jeton.
- Le conseiller consulte et traite les demandes et accède aux tableaux de bord. Il ne peut pas déposer.
- Tous les droits sont vérifiés côté serveur (Spring Security), pas seulement dans Angular.

### Application Angular

- **Espace client** :
  - nouvelle demande (montant, durée, récapitulatif, confirmation, référence) ;
  - liaison Telegram ;
  - « Mes demandes » avec le canal et le statut.
- **Espace conseiller** :
  - liste des demandes des deux canaux, avec filtres et traitement ;
  - tableau de bord : indicateurs crédit filtrés par période de dépôt, et opérations bancaires en direct (SSE, sans recharger).

## Lancement

### Prérequis

- JDK 21, Node.js 20+, Docker Desktop
- Une clé d'API LLM compatible OpenAI et un token de bot Telegram (BotFather). Discord est optionnel.

### 1. Infrastructure (Docker)

```bash
docker compose up -d
```

Cette commande démarre Kafka (9092), Kafka UI (http://localhost:8085) et Keycloak (http://localhost:8180, admin `admin` / `admin`). Le realm `ebank` est importé automatiquement depuis `keycloak/ebank-realm.json`.

### 2. Variables d'environnement

Les secrets ne sont jamais dans le dépôt. Dans IntelliJ, les mettre dans **Run > Edit Configurations… > Environment variables**.

| Application | Variables |
|---|---|
| `AiAgentServiceApplication` | `OPENAI_API_KEY`, `TELEGRAM_BOT_TOKEN`, et optionnellement `OPENAI_MODEL`, `SPRING_AI_OPENAI_BASE_URL` |
| `DiscordBotServiceApplication` | `DISCORD_BOT_TOKEN` |

Sans `TELEGRAM_BOT_TOKEN` ou `DISCORD_BOT_TOKEN`, le bot correspondant ne démarre pas ; le reste fonctionne.

**Utiliser un autre fournisseur compatible OpenAI (exemple : Groq, gratuit pour les tests) :**

```
OPENAI_API_KEY=<clé Groq>
SPRING_AI_OPENAI_BASE_URL=https://api.groq.com/openai/v1
OPENAI_MODEL=openai/gpt-oss-120b
SPRING_AI_OPENAI_CHAT_OPTIONS_REPLAYREASONINGCONTENT=false
```

### 3. Micro-services (ordre de démarrage)

1. `ConfigServiceApplication` (9999)
1. `DiscoveryServiceApplication` (8761)
2. `CustomerServiceApplication` (8081)
3. `EBankServiceApplication` (8082)
4. `CreditServiceApplication` (8083)
5. `AnalyticsServiceApplication` (8084)
6. `GatewayServiceApplication` (8888)
7. `AiAgentServiceApplication` (8090) : il se connecte aux serveurs MCP au démarrage, donc il faut le lancer après les autres services.
8. `DiscordBotServiceApplication` (8091), optionnel

En ligne de commande, dans chaque module : `./mvnw spring-boot:run`.

### 4. Application Angular

```bash
cd EBank-Web
npm install
npm start
```

Puis ouvrir http://localhost:4300. Le serveur de développement redirige `/api` vers la Gateway et `/realms` vers Keycloak.

## Comptes de démo

Comptes de démonstration du realm `ebank` (mot de passe `1234`) :

| Utilisateur | Rôle | Client E-Bank |
|---|---|---|
| `mohamed` | CLIENT | Mohamed (`mohamed@gmail.com`) |
| `imane` | CLIENT | Imane (`imane@gmail.com`) |
| `yassine` | CLIENT | Yassine (`yassine@gmail.com`) |
| `conseiller` | ADVISOR | — |

Clients techniques : `ebank-angular` (Angular), `ebank-cli` (Postman, mot de passe direct), `ebank-agent` (agent IA, client credentials).

## Scénarios de démo

1. **Dépôt web** : `imane` se connecte, demande 80 000 MAD sur 36 mois, vérifie le récapitulatif, confirme, puis reçoit la référence. La demande apparaît « En attente » dans « Mes demandes ».
2. **Liaison Telegram** : dans l'espace client, `imane` clique « Générer un code de liaison », puis envoie `/lier CODE` au bot. La section Telegram affiche « Lié ».
3. **Dépôt Telegram** : « je veux un crédit de 50000 MAD sur 24 mois ». Le bot affiche le récapitulatif, Imane clique **Confirmer**, puis reçoit la référence. La demande apparaît dans l'espace d'Imane avec le canal « Telegram ».
4. **Dépôt interrompu** : nouvelle demande sur Telegram, puis **Annuler** (ou aucun clic pendant 10 minutes). Aucune demande n'est créée.
5. **Traitement par le conseiller** : `conseiller` voit les demandes des deux canaux et accepte celle venue de Telegram avec un motif. Un refus sans motif est bloqué.
6. **Mise à jour** : le tableau de bord du conseiller (compteurs, délai moyen) et le statut chez Imane sont mis à jour.
7. **Extension** : sur Telegram, « où en sont mes demandes ? ». Le bot liste les demandes d'Imane avec leur statut.
8. **Temps réel** : une opération `POST /api/bankAccounts/{id}/operations` met à jour le tableau « Opérations bancaires en temps réel » sans recharger la page.
9. **Droits refusés par l'API** (Postman, jetons `ebank-cli`) :
   - `mohamed` qui lit une demande d'Imane : 403 ;
   - un client qui appelle `/api/credits/stats` ou `/decision` : 403 ;
   - un appel sans jeton : 401 ;
   - un jeton client sur `/mcp` : 403.

## Tests

- Tous les modules : `run-all-tests.cmd` à la racine (résultat dans `test-results.log`), ou `mvn test` depuis le POM racine (69 tests).
- Les tests MCP (`CustomerMcpServerTests`, `EBankMcpServerTests`, `CreditMcpServerTests`) démarrent le service et l'interrogent avec un vrai client MCP.
- Collection Postman : `postman/EBank-Microservices.postman_collection.json`.

## Démo (captures d'écran)

### Partie 1 : micro-services

#### 1. Les micro-services démarrés dans IntelliJ
Tous les services Spring Boot tournent, chacun sur son port.

![Les micro-services démarrés dans IntelliJ](captures/01-intellij-services.png)

#### 2. Eureka : tous les services enregistrés dans l'annuaire
Chaque service est UP dans Discovery-Service. La Gateway et OpenFeign les trouvent par leur nom.

![Services enregistrés dans Eureka](captures/02-eureka.png)

#### 3. Swagger UI : documentation de l'API Customer-Service
L'API REST et l'API Spring Data REST de Customer-Service, testables depuis le navigateur.

![Swagger UI de Customer-Service](captures/03-swagger-customer-service.png)

#### 4. Gateway : accès aux clients par le point d'entrée unique
`GET http://localhost:8888/api/customers` : la Gateway route la requête vers Customer-Service trouvé dans Eureka.

![Liste des clients par la Gateway](captures/04-postman-gateway-customers.png)

#### 5. OpenFeign : chaque compte bancaire enrichi avec son client
`GET http://localhost:8888/api/bankAccounts` : EBank-Service récupère le client de chaque compte auprès de Customer-Service.

![Comptes bancaires avec leurs clients via OpenFeign](captures/05-postman-gateway-bank-accounts.png)

### Partie 2 : agent IA et MCP

#### 6. Bot Telegram : message d'accueil
La commande `/start` présente l'assistant E-Bank et ses exemples de questions.

![Message d'accueil du bot Telegram](captures/06-telegram-start.png)

#### 7. Agent IA : réponse avec les données réelles via MCP
L'agent comprend la question, appelle les outils MCP de Customer-Service et répond avec les données de la base.

![Réponse de l'agent IA via MCP sur Telegram](captures/07-telegram-agent.png)

### Partie 3 : E-Bank — Suite

#### 8. Credit-Service : API des demandes de crédit (Swagger UI)
Dépôt, consultation, décision du conseiller, statistiques et liaison Telegram.

![Swagger UI de Credit-Service](captures/08-swagger-credit-service.png)

#### 9. Kafka : les opérations bancaires publiées en événements
Le topic `bank-operations` dans Kafka UI : un message par opération validée par EBank-Service.

![Événements du topic bank-operations dans Kafka UI](captures/09-kafka-bank-operations.png)

#### 10. Espace client : dépôt d'une demande sur le web
Montant et durée, récapitulatif, confirmation, référence. La demande apparaît « En attente » dans « Mes demandes ».

![Dépôt d'une demande de crédit dans l'espace client](captures/10-espace-client-angular.png)

#### 11. Tableau de bord conseiller : indicateurs et opérations en temps réel
Demandes en attente, acceptées et refusées, délai moyen de décision, et statistiques Kafka Streams mises à jour en direct (SSE).

![Tableau de bord du conseiller en temps réel](captures/11-dashboard-conseiller-temps-reel.png)

#### 12. Telegram : dépôt d'une demande avec récapitulatif et confirmation explicite
Le chatbot recueille le montant et la durée, affiche le récapitulatif, et la demande n'est créée qu'après le clic sur « Confirmer » (appel MCP).

![Dépôt d'une demande de crédit par Telegram](captures/12-telegram-depot-confirmation.png)

#### 13. Espace client : compte Telegram lié et demandes Telegram visibles
La liaison faite depuis Angular est active, et les demandes déposées sur Telegram apparaissent avec le canal « Telegram ».

![Compte Telegram lié et demandes Telegram dans l'espace client](captures/13-espace-client-telegram-lie.png)

#### 14. Espace conseiller : les demandes des deux canaux traitées au même endroit
Le conseiller voit les demandes Web et Telegram ensemble et accepte celle venue de Telegram.

![Demandes Web et Telegram traitées par le conseiller](captures/14-conseiller-demandes-deux-canaux.png)

#### 15. Keycloak : page de connexion du realm `ebank`
L'application Angular redirige l'utilisateur vers Keycloak (OIDC, code + PKCE) avant d'afficher son espace.

![Page de connexion Keycloak du realm ebank](captures/15-keycloak-page-connexion.png)

#### 16. Keycloak : les comptes de démo du realm
Trois clients (Mohamed, Imane, Yassine), avec les mêmes e-mails que dans Customer-Service, et une conseillère.

![Utilisateurs du realm ebank dans Keycloak](captures/16-keycloak-utilisateurs.png)

#### 17. Keycloak : les rôles CLIENT, ADVISOR et AGENT
CLIENT pour les clients, ADVISOR pour le conseiller, AGENT pour l'agent IA qui appelle le serveur MCP de Credit-Service.

![Rôles du realm ebank dans Keycloak](captures/17-keycloak-roles.png)

#### 18. Liaison Telegram : génération du code dans l'espace client
Depuis sa session Angular authentifiée, le client obtient un code de liaison valable 10 minutes et utilisable une seule fois.

![Code de liaison Telegram dans l'espace client](captures/18-angular-code-liaison-telegram.png)

#### 19. Liaison Telegram : commande `/lier` envoyée au bot
Le bot rattache le chat Telegram à l'identité E-Bank vérifiée qui a généré le code.

![Commande /lier sur Telegram](captures/19-telegram-commande-lier.png)

#### 20. Telegram : un dépôt interrompu ne crée aucune demande
Le client annule le récapitulatif : aucune demande n'est enregistrée dans Credit-Service.

![Demande annulée sur Telegram](captures/20-telegram-demande-annulee.png)

#### 21. Extension : suivi des demandes depuis Telegram
« Où en sont mes demandes ? » : l'agent appelle le serveur MCP de Credit-Service et liste uniquement les demandes du client lié, avec leur statut et leur décision.

![Suivi des demandes de crédit sur Telegram](captures/21-telegram-suivi-demandes.png)

#### 22. Tableau de bord conseiller : filtre par période de dépôt
Les indicateurs ne prennent en compte que les demandes déposées entre les deux dates choisies, tous canaux confondus.

![Tableau de bord filtré par période](captures/22-dashboard-filtre-periode.png)

#### 23. Eureka : tous les services de la partie 3 enregistrés
Credit-Service et Analytics-Service rejoignent les services des parties 1 et 2 dans l'annuaire.

![Tous les services enregistrés dans Eureka](captures/23-eureka-tous-les-services.png)
