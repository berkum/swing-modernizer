# Décisions d'architecture

Chaque décision indique son contexte, ce qui a été choisi et pourquoi. Une décision remplacée reste listée avec son remplaçant.

## D1 — Un outil générique, piloté par configuration (2026-11-27)

L'énoncé d'origine demandait de migrer ProjectLibre ; il a été remplacé le jour même par la construction d'un **outil** qui migre n'importe quelle application Swing.
- Rien dans `tool/` n'est propre à une application. Ce qui diffère (racines des sources, code à exclure, classpath, licence, modèle IA, hypothèses d'estimation) vient d'un fichier YAML par application : `corpus/<application>.modernize.yaml`.
- Les harnais propres à une application seront **générés** par l'outil en phase 2. Le harnais ProjectLibre écrit à la main en phase 0 est déplacé dans `spikes/projectlibre-headless`, comme preuve de faisabilité et référence de ce que le harnais généré devra savoir faire. Il ne fait pas partie de l'outil.

## D2 — Langage et build : Java 21, Gradle multi-projets (2026-11-27)

Java 21 (LTS), Gradle 9.9.1 en Kotlin DSL avec wrapper. Choix demandé par le responsable : tout le dépôt est un projet Gradle.

Sous-projets :
- `tool` : le CLI ;
- `tool-tests` : les tests de l'outil, séparés de son code comme le propose l'énoncé ;
- `spikes/projectlibre-headless/*`.

L'outil analyse des applications compilées pour d'autres JDK (uniCenta exige le JDK 11). La version de Java d'une application sera donc un paramètre de sa configuration quand l'outil devra l'exécuter (phase 2), pas une hypothèse de l'outil.

## D3 — CLI : picocli, une commande par étape, idempotente (2026-11-27)

- Commandes : `modernize analyze | map | characterize | extract | generate | verify | estimate | approve | metrics <config>`.
- Chaque étape écrit dans `runs/<application>/<NN-étape>/` ses sorties et un `manifest.json` : statut, version de l'outil, empreinte SHA-256 des entrées.
- Les entrées d'une étape sont la version de l'outil, la configuration sans chemins absolus, et soit les sources (étape 1), soit le manifeste de l'étape précédente.
- Une étape dont les entrées n'ont pas changé depuis son dernier succès n'est pas rejouée (`--force` pour la rejouer).
- Une étape refuse de partir si la précédente n'a pas réussi.

## D4 — Artefacts intermédiaires : JSON sur disque (2026-11-27)

- Chaque étape lit et écrit des fichiers JSON indentés, lisibles, comparables entre exécutions et versionnables : la reprise et les tests isolés en découlent.
- Les métriques forment un journal JSON Lines en ajout seul (`runs/<application>/metrics.jsonl`) : une ligne par commande exécutée, avec durée, compteurs déterministes, appels IA, jetons, coût et approbation.
- Jackson 3.2.4 est utilisé pour le JSON et le YAML.

## D5 — Analyse : Spoon (2026-11-27, mise en œuvre en phase 1)

Spoon 11.5.0 (INRIA) pour l'AST Java, la résolution des types et le graphe d'appels :
- il s'appuie sur le compilateur Eclipse JDT, qui résout les types sur de grosses bases de code ;
- son mode *noclasspath* tolère les dépendances manquantes, fréquentes sur du code ancien ;
- il offre aussi des transformations de code.

JavaParser avec son *symbol solver* était l'alternative. Il est plus léger, mais sa résolution des types est moins fiable sur des bases de la taille de ProjectLibre (224 000 lignes). L'étape d'analyse de la phase 0 se limite à un inventaire textuel des sources (fichiers, lignes, imports Swing/AWT et JDBC).

## D6 — Refactoring : OpenRewrite (2026-11-27, mise en œuvre en phase 3)

OpenRewrite 8.90.4 pour les transformations déterministes de l'étape 4. Ses recettes sont testables, composables et rejouables, et il préserve la mise en forme du code. L'IA n'intervient que sur les cas que les recettes ne savent pas traiter.

## D7 — IA : API Anthropic, SDK Java officiel, en option (2026-11-27)

- L'IA est **une option désactivée par défaut** (voir D11). Quand une application l'active, l'outil passe par le SDK `com.anthropic:anthropic-java` 3.8.0 (choix du responsable), avec le modèle `claude-opus-5-5` par défaut, modifiable par application.
- L'API rend l'usage exact de chaque appel, ce que demande le rapport de métriques.
- Tous les appels passent par `MeteredAiGateway`, qui enregistre jetons et coût, et refuse l'appel suivant une fois le budget approuvé atteint.
- Les identifiants viennent de l'environnement (`ANTHROPIC_API_KEY` ou un profil `ant auth login`).

## D8 — Aucun appel IA sans estimation approuvée (2026-11-27)

Exigence du responsable : un estimé du nombre de jetons est fourni avant toute migration. Avec l'IA désactivée, l'estimé vaut zéro et aucune approbation n'est demandée. Ce qui suit s'applique aux applications qui activent l'IA.
- `modernize estimate` chiffre les étapes IA à partir de l'analyse, sans appeler de modèle, et écrit `estimate.json`.
- `modernize approve` fixe un plafond de jetons et de dollars : l'estimé plus une marge configurable (20 % par défaut), ou les limites données.
- Une étape IA refuse de démarrer :
  - sans approbation ;
  - si l'approbation porte sur une analyse antérieure, c'est-à-dire si les sources ou la configuration ont changé ;
  - si l'étape n'était pas estimable au moment de l'approbation ;
  - si le budget est déjà consommé par des exécutions précédentes.
- Pendant l'étape, l'appel qui suivrait l'épuisement du budget est refusé.
- Une étape dont la taille dépend des sorties d'une étape antérieure n'est estimable qu'une fois celle-ci exécutée : l'estimation se fait donc par paliers.
- En phase 0, l'estimation est une heuristique (octets ÷ 3,5 par jeton, sortie = 25 % de l'entrée). En phase 1, elle utilisera l'API de comptage des jetons sur les requêtes réellement prévues, et le rapport de métriques comparera chaque estimé au consommé pour la calibrer.

## D9 — Licences (2026-11-27)

- **L'outil** est sous Apache 2.0 (choix du responsable). Il ne contient aucun code du corpus.
- **Les sorties de l'outil** pour une application portent la licence et l'attribution déclarées dans sa configuration : CPAL 1.0 pour ProjectLibre, GPL v3 pour uniCenta.
- Cette décision remplace celle prise sous le premier énoncé, qui plaçait tout le dépôt sous CPAL.

## D10 — Corpus (2026-11-27)

- **ProjectLibre 1.9.8** : sous-module git épinglé, `corpus/projectlibre`.
- **uniCenta oPOS 5.0** (choix du responsable comme cas secondaire) : archive source officielle, vérifiée par SHA-256 et extraite sans modification dans `corpus/unicenta-opos`. Le projet n'a pas de dépôt git public. L'archive n'est pas versionnée ici ; la fiche de cadrage donne la procédure et les sommes de contrôle.
- Les sources du corpus ne sont jamais modifiées. Ce qu'une application demande en plus pour compiler (JDK, dépendance absente des dépôts Maven) est apporté à côté, dans `tools/`, et documenté.

## D11 — Déterministe par défaut, IA en option (2026-11-27)

Décision du responsable, qui précise l'énoncé (« déterministe d'abord, IA ensuite ») : **l'outil convertit une application sans appeler aucune IA**.
- Chaque étape produit ses sorties complètes par analyse statique, recettes de refactoring et gabarits.
- Ce que l'analyse statique ne sait pas trancher est signalé explicitement dans les sorties, par exemple une logique trop enchevêtrée pour être extraite automatiquement. Ce n'est ni deviné, ni laissé de côté en silence.
- `ai.enabled: true` dans la configuration d'une application active l'assistance d'un modèle sur les étapes 2 à 5 (cartographie, caractérisation, extraction, génération), dans la limite d'une estimation approuvée (D8).
- Le modèle améliore alors ce que l'analyse statique a produit : descriptions des règles, noms, cas de test supplémentaires, cas enchevêtrés. Il n'est jamais nécessaire au fonctionnement d'une étape.
- Conséquences :
  - les résultats sont reproductibles à l'identique ;
  - une migration ne coûte rien ;
  - aucun code n'est envoyé à un service externe ;
  - le rapport de métriques mesure la part du résultat due à l'IA quand elle est activée.

### Ce que promet chaque mode (précision du 2026-11-27)

« Sans IA » est le **mode par défaut, pas la promesse** (décision du responsable) :

| Mode | Promesse |
|---|---|
| Sans IA (par défaut) | Analyse complète. Inventaire des règles avec leur emplacement et leur degré d'enchevêtrement. Caractérisation. Extraction de tout ce qui suit un motif connu. Génération par gabarits. Vérification. **Et une liste précise et chiffrée de ce qui reste à traiter à la main** |
| Avec IA (`ai.enabled: true`) | Conversion complète, sans intervention manuelle, avec preuve d'équivalence. C'est la définition de « terminé » de l'énoncé, et le mode de la démonstration sur ProjectLibre |

Pourquoi :
- le déterministe ne traite que les motifs prévus ;
- démêler la logique mêlée à l'interface, découper les services et décrire les règles en termes métier demande du jugement ;
- l'énoncé réserve précisément ce jugement à l'IA.

La part réellement atteignable sans IA est mesurée sur le corpus dès la phase 1 : classement des méthodes en interface pure, délégation propre ou logique mêlée. Ce chiffre est publié dans les métriques et dans l'étude de cas.

## D12 — Règles de la cartographie déterministe (2026-11-27)

- Une méthode est classée **domaine**, **déplaçable**, **délégation**, **interface** ou **mêlée**, selon trois questions : touche-t-elle l'interface ? vit-elle dans une classe d'interface ? porte-t-elle de la logique métier en propre ?
- La part des méthodes « mêlées » est ce que le mode sans IA ne sait pas extraire seul. Elle est publiée pour chaque application.
- Les règles qui séparent logique métier et logique d'interface ont été établies par cinq tours de relecture d'échantillons. Elles sont décrites, avec leur historique, dans [phase-1-analyse-cartographie.md](phase-1-analyse-cartographie.md).
- Les particularités d'une application passent par sa configuration :
  - `analysis.uiPackages` (boîtes à outils tierces) ;
  - `analysis.uiApplicationPackages` (code d'interface de l'application) ;
  - `domains` (où vit le métier) ;
  - `excludes` (bibliothèques embarquées).

## D13 — L'analyse n'exécute jamais le code analysé (2026-11-27)

Le chargeur de classes de Spoon est limité au JDK. Les bibliothèques de l'application sont lues par le parseur, jamais chargées. L'outil tourne en mode `headless`.

## D14 — Sorties reproductibles (2026-11-27)

- Les sorties des étapes ne contiennent ni date ni identifiant aléatoire : des sources inchangées donnent des fichiers identiques.
- Le tirage de l'échantillon de validation se fait par hachage des identifiants de méthode.
- L'empreinte d'une étape inclut l'empreinte du code de l'outil lui-même : une nouvelle version de l'outil rejoue les étapes.

## D15 — Caractérisation par exécution isolée du code d'origine (2026-11-27)

- Les cas sont générés de façon déterministe pour les règles exécutables seules. Des scénarios propres à chaque application, écrits comme des pilotes déclarés dans sa configuration, couvrent les cas d'usage complets.
- Tout s'exécute dans une JVM séparée, avec le JDK et le classpath de l'application et un répertoire personnel isolé. L'agent JaCoCo mesure ce qui est exécuté.
- Seuls les résultats identiques sur deux exécutions sont gardés comme référence.
- Le lanceur (`tool-runner`) est un module sans dépendance compilé pour Java 11. Il partage le classpath de l'application sans risque de conflit, et tourne sur le JDK qu'elle exige.
- L'empreinte des étapes inclut le code du lanceur : il façonne les références.
- Le critère « chaque règle prioritaire couverte » n'est atteint qu'à 65,9 % pour ProjectLibre. Le périmètre de la vérification est réduit aux références obtenues ; voir [phase-2-caracterisation.md](phase-2-caracterisation.md).

## D16 — Extraction : le code métier tel quel, et ce dont il a besoin (2026-11-27)

- Les classes qui ne sont pas du code d'interface sont le point de départ. La fermeture suit leurs références de types, puis les classes nommées en toutes lettres dans les ressources texte (XML, `.properties`…) et dans les chaînes du code : ce sont celles que l'application charge par réflexion.
- Les fichiers source sont copiés sans modification, en-têtes de licence compris. Les classes d'interface ainsi tirées sont listées : c'est la dette de couplage, que le mode IA est chargé de réduire.
- Le résultat est compilé seul, avec le `javac` du JDK de l'application : preuve qu'il tient sans le reste.

## D17 — Génération par gabarits, et un seul chemin d'exécution (2026-11-27)

- Le back-end Spring Boot et le front-end React sont produits par des gabarits fixes de l'outil ; seules les valeurs viennent de la configuration et des étapes précédentes.
- L'API exécute les règles par le même lanceur que la caractérisation (`tool-runner`) : la conversion des arguments et l'écriture des résultats sont les mêmes des deux côtés. Ce qui est comparé est donc le code métier, pas deux sérialisations.
- Le back-end est compilé comme les classes d'origine : avec les noms de variables seulement si elles en portent (`LocalVariableTable`), car ces noms apparaissent dans les messages d'exception.
- Les objets de l'environnement (chargeur de classes, fil d'exécution) sont écrits par leur nature, pas par leur classe : ils dépendent de la façon de lancer le programme, pas des règles.

## D18 — Vérification par HTTP, dans les conditions de l'enregistrement (2026-11-27)

- Le front-end et le back-end générés sont construits (`npm`, `gradlew bootJar`), puis le back-end est démarré avec les options de JVM de l'application.
- Les cas de référence sont rejoués par l'API dans leur ordre d'enregistrement. Le serveur est redémarré aux points où la JVM d'origine l'avait été (délai dépassé, plantage) : l'état statique accumulé est le même.
- Chaque scénario est rejoué sur un serveur neuf, comme il avait tourné dans une JVM neuve.
- L'équivalence exige des résultats identiques au caractère près, une fois écrits de la même façon, pour 100 % des références. L'étape échoue sinon, et le rapport liste les écarts.
- Les bibliothèques de framework et de journalisation que Spring Boot apporte (Spring, SLF4J, logback, commons-logging, annotations Jackson) ne sont pas copiées depuis l'application : une ancienne version masquerait la sienne et le back-end ne démarrerait pas. Le rapport de génération les liste. La journalisation reste celle du code d'origine (`LoggingSystem=none`).
- Le back-end est démarré par `java @jvm.options`. Ce fichier contient les options de JVM de l'application et celles qui reproduisent le comportement de son JDK : avant Java 15, pas de détail dans les messages de `NullPointerException`.
- Spring Boot 4 exige Java 17 ou plus. Une application d'origine plus ancienne (uniCenta, JDK 11) garde donc les différences de son JDK que les options ne compensent pas, comme le texte de certaines exceptions du JDK. Le rapport d'équivalence les montre au lieu de les tolérer.

## D19 — Ce qui faussait la mesure, corrigé sur OpenRocket (2026-11-28)

- **Disposition extraite du back-end.** Dans le JAR unique de Spring Boot, le code et les bibliothèques sont des JAR imbriqués (URL `jar:nested:`). Du vieux code qui cherche son propre fichier JAR pour lire ses ressources y échoue (OpenRocket : ses bases de moteurs et de composants), et nulle part ailleurs. `verify` démarre donc le back-end dans la disposition extraite de Spring Boot (`-Djarmode=tools extract`) : un JAR d'application et `lib/`, de vrais fichiers sur le disque, comme l'application d'origine. Le paquet de démonstration fait de même.
- **Références sans instrumentation.** L'agent JaCoCo ajoute des variables locales à chaque méthode, ce qui change les messages de `NullPointerException` du code d'origine (`<local5>` au lieu de `<local3>`). La couverture vient désormais d'une exécution à part, sous l'agent. Les références viennent de deux exécutions sans lui, dont la comparaison sert de contrôle de stabilité. Les cas coûtent ainsi une exécution de plus.
- **Tous les cas sont rejoués, dans l'ordre.** Un cas sans référence change aussi l'état de la JVM : un initialiseur statique qui échoue, un cache, un singleton. `verify` rejoue donc tous les cas dans l'ordre d'origine, et ne compare que les références. Ne sont pas rejoués : les cas sans référence qui avaient terminé la JVM (délai, `System.exit`), et ceux qui ont appelé un service distant.
- **Isolement du réseau.** Pendant la caractérisation, le lanceur coupe le code de tout hôte autre que la machine locale : sa connexion échoue tout de suite, toujours de la même façon. Un cas qui a tenté de joindre un hôte distant est marqué puis écarté, puisque son résultat est celui du service (OpenRocket interrogeait thrustcurve.org, qui répondait `429`). Ses règles forment une catégorie à part du taux de conversion, « dépendant d'un service distant », car il faut un double de test du service pour les caractériser. Limite : un `HttpClient` construit sans sélecteur de proxy n'est pas vu, et les scénarios ne sont pas isolés.- **Le JIT hors de la mesure.** Une JVM lève une exception préallouée, sans message, depuis du code que le compilateur JIT a rendu chaud. Le même appel donne donc un message ou pas selon ce qui a tourné avant. `-XX:-OmitStackTraceInFastThrow` est ajouté aux exécutions du code d'origine comme au back-end (`jvm.options`).
- **Les fils d'exécution écrits par leur nature.** Depuis Java 19, `Thread[#1866,…]` porte un compteur des fils de la JVM, qui dépend de la façon de lancer le programme. Le lanceur le remplace par `#*` dans les messages d'exception, des deux côtés.