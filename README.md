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
- des **virements** sécurisés entre comptes E-Bank ;
- une **analyse en temps réel** des opérations bancaires avec **Kafka Streams** ;
- des **relevés de compte mensuels** générés par **Spring Batch**, consultables et téléchargeables en PDF sur le web, et consultables sur Telegram.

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
    statement[("Statement-Service :8086<br/>Spring Batch + BD relevés")]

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
    gateway -->|"relevés (REST)"| statement
    gateway -. "valide les jetons" .-> keycloak

    ebank -->|"OpenFeign + Circuit Breaker"| customer
    credit -->|"OpenFeign (e-mail du jeton)"| customer
    ebank -->|"événement par opération"| kafka
    credit -->|"événement par dépôt / décision"| kafka
    kafka --> analytics
    statement -->|"OpenFeign : comptes et opérations<br/>(planification mensuelle)"| ebank
    statement -->|"OpenFeign (e-mail du jeton)"| customer

    telegramUser --> telegramApi --> agent
    agent <--> llm
    agent -->|"jeton client credentials"| keycloak
    agent -->|"MCP via /mcp/*"| gateway
    gateway -->|"parcours 2 : MCP (rôle AGENT)"| credit
    agent -->|"consultation des relevés<br/>REST via la Gateway (rôle AGENT)"| gateway

    credit -. "valide les jetons" .-> keycloak
    analytics -. "valide les jetons" .-> keycloak
    statement -. "valide les jetons" .-> keycloak
    customer -.-> eureka
    ebank -.-> eureka
    credit -.-> eureka
    analytics -.-> eureka
    statement -.-> eureka
    gateway -.-> eureka
    agent -.-> eureka

    config -. "configuration au démarrage" .-> customer
    config -.-> ebank
    config -.-> credit
    config -.-> analytics
    config -.-> statement
    config -.-> gateway
    config -.-> agent
```

**Les deux parcours de dépôt d'une demande de crédit :**

```mermaid
sequenceDiagram
    autonumber
    actor C as Client
    participant A as Angular
    participant K as Keycloak
    participant G as Gateway
    participant CR as Credit-Service
    participant T as Bot Telegram
    participant AG as AI-Agent (LLM)

    rect rgb(234, 240, 255)
    Note over C,CR: Parcours 1 : dépôt depuis Angular
    C->>A: Connexion
    A->>K: OIDC (code + PKCE)
    K-->>A: Jeton JWT (rôle CLIENT)
    C->>A: Montant + durée, puis Confirmer
    A->>G: POST /api/credits + jeton
    G->>K: Vérifie la signature du jeton
    G->>CR: Demande transmise
    CR-->>A: Référence CR-… (statut En attente)
    end

    rect rgb(225, 248, 239)
    Note over C,CR: Parcours 2 : dépôt depuis Telegram via MCP
    C->>A: Générer un code de liaison (session authentifiée)
    C->>T: /lier CODE
    T->>AG: Liaison du chat
    AG->>G: MCP linkTelegramAccount + jeton AGENT
    G->>CR: Chat rattaché à l'identité E-Bank
    C->>T: « Je veux 50 000 MAD sur 24 mois »
    T->>AG: Message
    AG-->>T: Récapitulatif + boutons Confirmer / Annuler
    C->>T: Confirmer
    AG->>K: Jeton client credentials (rôle AGENT)
    AG->>G: MCP submitCreditRequest(chatId, montant, durée)
    G->>CR: Demande canal TELEGRAM
    CR-->>T: Référence CR-…
    end
```

1. **Web** : le client connecté dans Angular saisit le montant et la durée, vérifie le récapitulatif, confirme. Angular appelle `POST /api/credits` par la Gateway avec son jeton. Credit-Service retrouve le client à partir de l'e-mail du jeton, jamais à partir du corps de la requête.
2. **Telegram** : le client lie d'abord son compte Telegram depuis Angular, avec un code à usage unique. Ensuite, il écrit au bot en langage naturel. Le LLM recueille le montant et la durée et prépare un récapitulatif. Le bot affiche alors les boutons **Confirmer / Annuler**. Seul le clic sur Confirmer déclenche l'appel MCP `submitCreditRequest`, qui passe par la Gateway (`/mcp/credit`) jusqu'à Credit-Service. L'identifiant du chat vient de Telegram, jamais du LLM.

**Rôle de Keycloak :**

- Angular se connecte en OIDC (code + PKCE).
- La Gateway valide les jetons à l'entrée : sans jeton valide, `/api/credits/**`, `/api/analytics/**`, `/api/statements/**` et `/mcp/credit` répondent 401 avant d'atteindre les services.
- Credit-Service, Analytics-Service et Statement-Service valident aussi les jetons (OAuth 2.0, Spring Security) et appliquent les droits par rôle côté serveur.
- L'agent IA obtient son propre jeton (client credentials, rôle `AGENT`) pour appeler le serveur MCP de Credit-Service et consulter les relevés de Statement-Service.

**Rôle de Config-Service :** au démarrage, chaque micro-service récupère sa configuration auprès de Config-Service (Spring Cloud Config Server) : une configuration commune (Eureka, Kafka, Keycloak) et une configuration propre au service. L'import est déclaré `optional`, donc un service démarre quand même avec sa configuration locale si Config-Service n'est pas lancé.

## Services

| Service | Port | Rôle |
|---|---|---|
| `Config-Service` | 9999 | Configuration centralisée (Spring Cloud Config Server, dépôt `config-repo`) |
| `Discovery-Service` | 8761 | Annuaire Eureka |
| `Gateway-Service` | 8888 | Point d'entrée unique (Spring Cloud Gateway), validation des jetons Keycloak, routes MCP, CORS |
| `Customer-Service` | 8081 | Clients (JPA + H2), API REST, Swagger, serveur MCP |
| `EBank-Service` | 8082 | Comptes, opérations et virements, OpenFeign + Circuit Breaker, publication Kafka, serveur MCP |
| `Credit-Service` | 8083 | Demandes de crédit (base H2 persistante), liaison Telegram, serveur MCP sécurisé, publication Kafka des dépôts et décisions |
| `Statement-Service` | 8086 | Relevés de compte mensuels : job Spring Batch planifié chaque mois, base H2 des relevés, consultation REST (client, conseiller, agent IA) |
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
| ![Spring Batch](https://img.shields.io/badge/-Spring_Batch_6-6DB33F?logo=spring&logoColor=white) | Spring Batch | Génération planifiée des relevés mensuels (job en chunks : lecture, calcul, écriture) |
| ![Spring AI](https://img.shields.io/badge/-Spring_AI_2.0.2-6DB33F?logo=spring&logoColor=white) | Spring AI | Agent IA, serveurs et clients MCP, mémoire de conversation |
| ![H2](https://img.shields.io/badge/-H2_Database-004088) | H2 | Base de données en mémoire de chaque service |
| ![Kafka](https://img.shields.io/badge/-Apache_Kafka_4.0-231F20?logo=apachekafka&logoColor=white) | Apache Kafka + Kafka Streams | Événements des opérations, statistiques en temps réel |
| ![Keycloak](https://img.shields.io/badge/-Keycloak_26-4D4D4D?logo=keycloak&logoColor=white) | Keycloak | Authentification OIDC, rôles CLIENT / ADVISOR / AGENT |
| ![Angular](https://img.shields.io/badge/-Angular_21-DD0031?logo=angular&logoColor=white) | Angular + keycloak-js | Espace client et espace conseiller (polices DM Sans et Manrope sous licence OFL, dans `EBank-Web/public/fonts`) |
| ![TypeScript](https://img.shields.io/badge/-TypeScript-3178C6?logo=typescript&logoColor=white) | TypeScript | Langage de l'application Angular |
| ![Node.js](https://img.shields.io/badge/-Node.js-5FA04E?logo=nodedotjs&logoColor=white) | Node.js / npm | Serveur de développement Angular |
| ![OpenAI](https://img.shields.io/badge/-OpenAI_API-412991?logo=openai&logoColor=white) | API OpenAI (ou compatible, ex. Groq) | Modèle de langage de l'agent |
| ![Telegram](https://img.shields.io/badge/-Telegram-26A5E4?logo=telegram&logoColor=white) | TelegramBots | Chatbot : dépôt et suivi des demandes de crédit |
| ![Discord](https://img.shields.io/badge/-Discord-5865F2?logo=discord&logoColor=white) | JDA | Chatbot Discord |
| ![Docker](https://img.shields.io/badge/-Docker-2496ED?logo=docker&logoColor=white) | Docker Compose | Kafka, Kafka UI, Keycloak |
| ![Swagger](https://img.shields.io/badge/-Swagger-85EA2D?logo=swagger&logoColor=black) | springdoc-openapi | Documentation Swagger UI des APIs |
| ![PDF](https://img.shields.io/badge/-OpenPDF-B30B00) | OpenPDF | Relevés de compte téléchargeables en PDF |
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

Les lectures sont publiques. Les écritures (création, modification, suppression de compte, enregistrement d'une opération) sont réservées au rôle **ADVISOR** : sans jeton, la Gateway et EBank-Service répondent 401, et avec un jeton client 403.

### Virements

| Méthode | URL | Rôle | Description |
|---|---|---|---|
| `POST` | `/api/transfers` (en-tête `Idempotency-Key`) | CLIENT | Virement vers un de ses comptes ou vers un autre compte E-Bank |
| `GET` | `/api/transfers/me` | CLIENT | Mes virements : émis, reçus, entre mes comptes |
| `GET` | `/api/transfers/limits` | CLIENT | Plafonds et montant déjà viré aujourd'hui |
| `GET` | `/api/transfers` | ADVISOR | Tous les virements |

Sécurité des virements :

- **Identité** : le client est retrouvé à partir de l'e-mail de son jeton Keycloak, jamais à partir de la requête. Le compte à débiter doit lui appartenir, sinon 403.
- **Idempotence** : chaque virement porte une clé `Idempotency-Key`. Rejouer la même requête (double clic, nouvel envoi réseau) ne débite qu'une seule fois. La même clé avec un autre contenu est refusée (409).
- **Atomicité et concurrence** : le débit et le crédit sont faits dans une seule transaction, avec un verrou pessimiste sur les deux comptes, pris toujours dans le même ordre.
- **Contrôles** : compte destinataire existant et différent, même devise, montant positif à deux décimales, solde suffisant, plafond par virement et plafond journalier (`ebank.transfers.max-amount`, `ebank.transfers.daily-limit` dans `config-repo/ebank-service.properties`).
- **Traçabilité** : chaque virement est enregistré avec sa référence `VIR-…`, les deux comptes, le montant, l'initiateur et la date. Ses deux opérations sont publiées sur Kafka, donc le tableau de bord et les relevés en tiennent compte.

### OpenFeign et Circuit Breaker

- Le client OpenFeign est `EBank-Service/.../clients/CustomerRestClient.java` (`@FeignClient(name = "customer-service")`).
- Chaque appel passe par un disjoncteur Resilience4J (`config/CircuitBreakerConfiguration.java`) :
  - décision sur les 10 derniers appels, au moins 5 appels ;
  - ouverture à partir de 50 % d'échecs, pendant 10 s ;
  - un appel de plus de 3 s compte comme un échec ;
  - un 404 (client inexistant) n'est pas une panne.
- Si Customer-Service est arrêté, le fallback (`CustomerRestClientFallbackFactory`) renvoie un client « Not available » : la liste des comptes reste disponible. La création d'un compte est refusée avec un 503, car le client ne peut pas être vérifié.

### Gateway, Discovery et Swagger

- Routes déclarées : `/api/customers`, `/api/bankAccounts`, `/api/credits`, `/api/analytics`, `/api/statements`, `/chat`, et les routes MCP `/mcp/customer`, `/mcp/ebank`, `/mcp/credit`.
- Routes dynamiques, créées pour chaque service d'Eureka : `http://localhost:8888/customer-service/api/customers`, `http://localhost:8888/ebank-service/api/bankAccounts`.
- Tableau de bord Eureka : http://localhost:8761
- Swagger UI :
  - Customer-Service : http://localhost:8081/swagger-ui.html
  - EBank-Service : http://localhost:8082/swagger-ui.html
  - Credit-Service : http://localhost:8083/swagger-ui.html
  - Statement-Service : http://localhost:8086/swagger-ui.html

## Partie 2 : agent IA et MCP

### Serveurs MCP

| Serveur MCP | URL | Outils |
|---|---|---|
| `customer-mcp-server` | http://localhost:8081/mcp | `getAllCustomers`, `getCustomerById`, `searchCustomers`, `createCustomer` |
| `ebank-mcp-server` | http://localhost:8082/mcp | `getAllBankAccounts`, `getBankAccountById`, `getBankAccountsByCustomer`, `createBankAccount` |
| `credit-mcp-server` | http://localhost:8083/mcp (rôle `AGENT`) | `linkTelegramAccount`, `isTelegramAccountLinked`, `getLinkedCustomerId`, `submitCreditRequest`, `getMyCreditRequests`, `getCreditRequestStatus` |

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
- `config-repo/<nom-du-service>.properties` contient la configuration propre à un service : `credit-service.properties`, `analytics-service.properties`, `statement-service.properties`, `ebank-service.properties`, `ai-agent-service.properties`.
- Customer, EBank, Credit, Analytics, Statement, Gateway et AI-Agent déclarent `spring.config.import=optional:configserver:${CONFIG_SERVER_URL:http://localhost:9999}`.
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

### Relevés de compte (Statement-Service)

- **Spring Batch** : le job `monthlyStatementJob` produit un relevé mensuel pour **chaque compte ayant enregistré au moins une opération sur la période**. Le mois est passé en paramètre du job (`period=2026-12`).
  - **Lecture (ItemReader)** : `MonthlyActivityReader` récupère les comptes et leurs opérations auprès d'EBank-Service (OpenFeign), et ne garde que les comptes qui ont au moins une opération dans le mois.
  - **Traitement (ItemProcessor)** : calcul du solde d'ouverture, du solde de clôture, du total des crédits, du total des débits et des lignes du mois.
  - **Écriture (ItemWriter)** : enregistrement dans la **BD relevés** (H2 persistante). L'unicité par compte et par mois est garantie par une contrainte unique et par le writer : relancer le job pour le même mois met à jour le relevé existant, sans doublon.
  - **Nettoyage** : une dernière étape supprime les relevés du mois qui ne correspondent plus à aucune opération.
- **Planification mensuelle** : `@Scheduled` lance le job le 1er de chaque mois à 2 h pour le mois précédent (`statements.cron=0 0 2 1 * *`, modifiable dans `config-repo/statement-service.properties`). Le conseiller peut aussi lancer une génération pour une période donnée.

| Méthode | URL | Rôle | Description |
|---|---|---|---|
| `POST` | `/api/statements/generate?period=2026-12` | ADVISOR | Lancer le job pour un mois |
| `GET` | `/api/statements?period=` | ADVISOR | Tous les relevés |
| `GET` | `/api/statements/me?period=` | CLIENT | Mes relevés (identité tirée de l'e-mail du jeton) |
| `GET` | `/api/statements/customer/{id}?period=` | ADVISOR, AGENT | Relevés d'un client |
| `GET` | `/api/statements/{id}` | CLIENT propriétaire ou ADVISOR | Un relevé avec ses lignes |
| `GET` | `/api/statements/{id}/pdf` | CLIENT propriétaire ou ADVISOR | Télécharger le relevé en PDF (OpenPDF) |

- **Consultation depuis Telegram** : « donne-moi mon relevé de décembre 2026 ». L'outil local `getMyStatements` de l'agent récupère d'abord le client lié au chat par l'outil MCP `getLinkedCustomerId` de Credit-Service. Il appelle ensuite `GET /api/statements/customer/{id}` à travers la Gateway, avec le jeton de l'agent (rôle `AGENT`). L'identifiant du chat vient de Telegram, jamais du LLM, donc un client ne voit que ses propres relevés.

### Sécurité Keycloak

- Le client ne peut déposer et consulter que **ses** demandes : son identité vient de l'e-mail du jeton.
- Le conseiller consulte et traite les demandes et accède aux tableaux de bord. Il ne peut pas déposer.
- Le client ne consulte que **ses** relevés ; la génération et la liste complète des relevés sont réservées au conseiller.
- Tous les droits sont vérifiés côté serveur (Spring Security), pas seulement dans Angular.

### Application Angular

Interface en thème sombre ou clair (au choix de l'utilisateur), avec une option pour masquer les montants à l'écran.

- **Espace client** :
  - **Vue d'ensemble** : solde total, entrées et sorties du mois, évolution du solde, comptes, derniers mouvements, synthèse des crédits, dernier relevé, statut Telegram, activité du mois ;
  - **Mes comptes** : solde, évolution du solde, mouvements filtrables (crédits, débits) avec le solde après chaque opération, relevés du compte ;
  - **Relevés** : consultation du relevé mensuel, **téléchargement en PDF** et impression ;
  - **Virements** : compte à débiter, destinataire (un de ses comptes ou un autre compte E-Bank), montant, libellé, récapitulatif puis confirmation, plafonds et historique des virements émis et reçus ;
  - **Crédits** : nouvelle demande (montant, durée, récapitulatif, confirmation, référence) et « Mes demandes » avec le canal, le statut et le motif ;
  - **Telegram** : liaison du compte par code à usage unique.
- **Espace conseiller** :
  - **Tableau de bord** : demandes en attente, acceptées, refusées, délai moyen de décision, répartition Web / Telegram, filtre par période de dépôt ; opérations bancaires en direct (SSE, sans recharger) et activité par minute ;
  - **Demandes de crédit** : demandes des deux canaux, filtres, acceptation ou refus avec motif ;
  - **Clients et comptes** : comptes et mouvements de chaque client, enregistrement d'une opération (crédit ou débit) ;
  - **Virements** : liste de tous les virements, avec les comptes débités et crédités ;
  - **Relevés** : génération des relevés d'un mois écoulé, liste de tous les relevés, consultation et téléchargement.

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
2. `DiscoveryServiceApplication` (8761)
3. `CustomerServiceApplication` (8081)
4. `EBankServiceApplication` (8082)
5. `CreditServiceApplication` (8083)
6. `AnalyticsServiceApplication` (8084)
7. `StatementServiceApplication` (8086)
8. `GatewayServiceApplication` (8888)
9. `AiAgentServiceApplication` (8090) : il se connecte aux serveurs MCP au démarrage, donc il faut le lancer après les autres services.
10. `DiscordBotServiceApplication` (8091), optionnel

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
| `conseiller` | ADVISOR | Sara (`conseiller@ebank.ma`) |

Clients techniques : `ebank-angular` (Angular), `ebank-cli` (Postman, mot de passe direct), `ebank-agent` (agent IA, client credentials).

## Scénarios de démo

Ces scénarios suivent la démonstration demandée. Ils utilisent tous le même client, `imane`.

1. **Dépôt depuis Angular** : `imane` se connecte, ouvre **Crédits**, demande 80 000 MAD sur 36 mois, vérifie le récapitulatif, confirme, puis reçoit la référence. La demande apparaît « En attente » dans « Mes demandes ».
2. **Liaison Telegram** : dans **Telegram**, `imane` génère un code de liaison, puis envoie `/lier CODE` au bot. La page affiche « Lié ».
3. **Dépôt depuis Telegram** : « je veux un crédit de 50000 MAD sur 24 mois ». Le bot affiche le récapitulatif, Imane clique **Confirmer**, puis reçoit la référence. La demande apparaît dans l'espace d'Imane avec le canal « Telegram ».
4. **Dépôt interrompu** : nouvelle demande sur Telegram, puis **Annuler** (ou aucun clic pendant 10 minutes). Aucune demande n'est créée.
5. **Traitement par le conseiller** : `conseiller` retrouve les deux demandes d'Imane dans **Demandes de crédit** et accepte celle venue de Telegram avec un motif. Un refus sans motif est bloqué.
6. **Mise à jour** : le tableau de bord (en attente, acceptées, délai moyen, Web / Telegram) est mis à jour, et le statut « Acceptée » apparaît chez Imane.
7. **Droits refusés par l'API** (Postman, jetons `ebank-cli`) :
   - `mohamed` qui lit la demande d'Imane (`GET /api/credits/{reference}`) : 403 ;
   - un client qui appelle le tableau de bord (`/api/analytics/credits/stats`) ou une décision (`POST /api/credits/{reference}/decision`) : 403 ;
   - un appel sans jeton : 401.
8. **Extension « suivi via Telegram »** : « où en sont mes demandes ? ». Le bot liste les demandes d'Imane avec leur statut et le motif de la décision.
9. **Temps réel** : dans **Clients et comptes**, le conseiller enregistre une opération sur un compte d'Imane. Le tableau « Opérations bancaires » du tableau de bord se met à jour sans recharger la page.
10. **Virements** : Imane ouvre **Virements**, vire 250 MAD de son compte courant vers son compte épargne, vérifie le récapitulatif et confirme. Les deux soldes et l'historique sont mis à jour. Dans Postman (dossier « 7. Virements »), rejouer la même requête ne débite pas une seconde fois, et un virement sans jeton est refusé (401).
11. **Relevés mensuels (Spring Batch)** :
    - le conseiller ouvre **Relevés**, choisit le mois et clique **Générer** : un relevé par compte ayant au moins une opération ;
    - Imane ouvre **Relevés**, vérifie les montants (ouverture, crédits, débits, clôture) et clique **Télécharger (PDF)** ;
    - le conseiller relance la génération pour le même mois : le nombre de relevés ne change pas, aucun doublon n'est créé ;
    - sur Telegram, « donne-moi mon relevé de décembre 2026 » affiche les soldes et les totaux d'Imane.

## Tests

- Tous les modules : `run-all-tests.cmd` à la racine (résultat dans `test-results.log`), ou `mvn test` depuis le POM racine (92 tests).
- Les tests MCP (`CustomerMcpServerTests`, `EBankMcpServerTests`, `CreditMcpServerTests`) démarrent le service et l'interrogent avec un vrai client MCP.
- Les tests de virement (`TransferTests`) vérifient l'atomicité, l'idempotence, le refus de débiter le compte d'un autre client, les plafonds et les contrôles d'accès.
- Les tests de Statement-Service vérifient que seuls les comptes actifs du mois reçoivent un relevé, qu'une relance du job ne crée aucun doublon, et que le PDF n'est téléchargeable que par son propriétaire ou le conseiller.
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
