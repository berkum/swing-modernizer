# Phase 0 — Fiche technique de ProjectLibre Desktop

Établie le 2026-11-27 à partir du code source, sans le modifier.

## Version étudiée

| | |
|---|---|
| Produit | ProjectLibre Desktop 1.9.8 |
| Dépôt | `https://git.code.sf.net/p/projectlibre/code` (SourceForge) |
| Commit | `0530be227f4a10c5545cce8d3db20ac5a4d76a66`, 2025-04-30 — « Java and Libraries updates … New builds using jpackage supporting Java 21 » |
| Emplacement | `legacy/projectlibre` (sous-module git épinglé sur ce commit) |
| Licence | CPAL 1.0 (`projectlibre_build/license/license.txt`), Exhibit B ci-dessous |

## Version de Java

- `build.xml` compile en `source="21" target="21"`.
- Le code compile **sans modification** avec le JDK 21.0.8 : 1 888 fichiers, aucune erreur, des avertissements d'API dépréciées seulement.
- Les incompatibilités signalées par la communauté avec les JDK récents visent les versions antérieures à 1.9.8 (cibles Java 8). Cette version a été portée sur Java 21.

## Taille et modules

| Module | Rôle | Fichiers `.java` | Lignes |
|---|---|---:|---:|
| `projectlibre_core` | domaine : tâches, ressources, affectations, calendriers, coûts, ordonnancement, chemin critique | 627 | 101 049 |
| `projectlibre_ui` | interface Swing | 445 | 103 700 |
| `projectlibre_exchange` | import/export | 811 | 340 812 |
| ↳ dont `net/sf/mpxj` | bibliothèque MPXJ embarquée (lecture/écriture MS Project) | 718 | 326 626 |
| ↳ dont code ProjectLibre | adaptateurs d'import/export | 92 | 14 092 |
| `projectlibre_reports` | rapports | 6 | 1 656 |
| `projectlibre_contrib` | utilitaires | 10 | 3 658 |
| **Total** | | **1 899** | **550 875** |
| **Total hors MPXJ** | code propre à ProjectLibre | **1 181** | **224 249** |

Sous-domaines de `core/pm` : `assignment`, `availability`, `calendar`, `costing`, `criticalpath`, `dependency`, `key`, `resource`, `scheduling`, `snapshot`, `task`, `time`.

### Premier indicateur d'enchevêtrement avec l'UI

Fichiers qui importent `javax.swing` ou `java.awt` :

| Module | Fichiers |
|---|---:|
| `projectlibre_ui` | 356 |
| `projectlibre_core` | **65** |
| `projectlibre_exchange` | 33 |
| `projectlibre_reports` | 1 |
| `projectlibre_contrib` | 2 |

Le domaine lui-même (`core`) dépend de Swing dans 65 fichiers. La phase 1 qualifiera ces dépendances règle par règle.

## Dépendances

35 JAR fournis en binaire dans `projectlibre_contrib/lib`, sans gestionnaire de dépendances. Les principaux :
- Commons : beanutils, collections, collections4, digester, lang, logging-api, pool.
- Rapports : JasperReports, iText 1.3.1, jcommon, JFreeChart.
- Script : Groovy 2.4.21, BSF 2.4.0, XStream 1.4.10.
- Import/export : Apache POI, JAXB, javax.activation, rtfparserkit.
- Interface : Flamingo 6.2, Trident 6.2, JGoodies Forms, nachocalendar, l2fprod, jdnc.

Plusieurs versions sont anciennes ; XStream 1.4.10 et Groovy 2.4 ont des vulnérabilités connues. Ce n'est pas l'objet du projet, mais le back-end migré n'embarquera aucune de ces bibliothèques.

## Points d'entrée

- **Interface** : `com.projectlibre1.main.Main` (`Main-Class` du JAR). Il passe par `StartupFactory`, qui crée le `GraphicManager` (fenêtre, file de jobs) puis ouvre les fichiers passés en argument.
- **Mode autonome** : `StartupFactory` active `Environment.setStandAlone(true)` et un `DefaultUser`, sans serveur ni connexion.
- **Sans interface** (créé pour ce projet) : `legacy/harness`, voir plus bas.
- **Recalcul** : `Project.recalculate()`, qui marque toutes les tâches puis relance `schedulingAlgorithm.calculate(true)`.

## Formats de fichiers projet

| Format | Lecture | Mécanisme |
|---|---|---|
| `.pod` (natif) | oui | sérialisation Java (`ObjectInputStream`) des objets du domaine |
| `.mpp` (MS Project) | oui | MPXJ embarqué + `MicrosoftImporter` |
| `.xml` (MSPDI) | oui / écriture | MPXJ + `MSPDISerializer` |
| `.mpx` | oui | MPXJ |

**Constat** : les trois exemples `.pod` livrés dans `projectlibre_build/resources/samples` ne s'ouvrent pas avec la version 1.9.8 (`ClassNotFoundException: com.projity.server.data.ProjectData`). Ils ont été sérialisés sous l'ancien nom de package `com.projity`, renommé depuis en `com.projectlibre1`, et aucune correspondance n'existe dans le code. Les mêmes exemples au format `.mpp` s'ouvrent correctement.

Conséquence : le format natif est une sérialisation Java liée aux noms de classes. Pour la migration, l'échange se fera par les formats MS Project (MSPDI XML / MPP), que l'on peut relire hors de ProjectLibre.

## Compilation

| Outil | Commande | Résultat |
|---|---|---|
| Ant 1.10.18 (build d'origine) | `ant -Dbuild_contrib=false dist` dans `projectlibre_build` | succès, 44 s |
| Gradle 9.9.1 (ce dépôt) | `gradlew :legacy:engine:jar` | succès ; sources et ressources reprises de `build.xml`, rien n'est écrit dans le sous-module |

Piège du build d'origine : par défaut (`build_contrib=true`), il recompile et **réécrit six JAR versionnés** de `projectlibre_contrib`. Il faut passer `-Dbuild_contrib=false` pour laisser l'arbre intact.

## Exécution sans interface (harnais)

Le moteur ne démarre pas tel quel sans son interface. Le harnais `legacy/harness` reproduit ce que fait `StartupFactory` en mode autonome, sans construire de fenêtre :
1. `Environment.setStandAlone(true)` et `Environment.setUser(new DefaultUser())` : sans ça, le moteur cherche une session « serveur » qui n'existe pas (`NullPointerException` dans `HasUniqueIdImpl.setLocal`).
2. Une `JobQueue`, normalement créée par le `GraphicManager`, donnée à la `SessionFactory` : sans elle, `Portfolio.addProject` échoue.
3. `Init.initialize()` pour charger la configuration.
4. Import synchrone par `MicrosoftImporter.importFile()`, comme le test d'origine `MicrosoftImporterTest`, puis `Project.recalculate()`.

Conditions de reproductibilité :
- La JVM est lancée avec `-Djava.awt.headless=true -Duser.timezone=UTC -Duser.language=en -Duser.country=US`. La machine de travail est en heure de l'Est : sans fuseau fixé, les dates dépendraient du poste.
- Le nom du projet (« Untitled N ») et les `uniqueId` sont générés par des compteurs globaux à la JVM. Ils sont exclus de la sortie neutre et les tâches sont identifiées par leur numéro de ligne et leur WBS.

## Critère de sortie

| Exigence | Preuve |
|---|---|
| L'application d'origine démarre | JAR Ant lancé : fenêtre « ProjectLibre » ouverte |
| … ouvre un projet exemple | lancée avec `New Product.mpp`, la fenêtre porte le nom du fichier |
| … recalcule un échéancier | `HarnessTest` dans `gradlew check` : les 3 exemples `.mpp` s'ouvrent et se recalculent sans interface. Le nombre de tâches est égal à celui que MPXJ lit dans le même fichier (42, 145, 322), la date de début précède la date de fin, un chemin critique existe, et deux recalculs donnent un JSON identique |

Le recalcul n'a pas été déclenché à la souris dans l'interface Swing : aucun outil de pilotage d'écran n'était disponible. Il est prouvé par le moteur d'origine exécuté sans interface, ce qui est précisément ce que les phases suivantes utilisent.

## Exigences d'attribution CPAL (Exhibit B)

- Attribution : « Copyright © 2012-2025, ProjectLibre, Inc. » d'après `license.txt` (l'en-tête de `build.xml` indique encore 2012) ; phrase : « ProjectLibre, open source project management software. » ; URL : http://www.projectlibre.com.
- Toute œuvre plus large qui combine du code couvert doit afficher ces informations.
- Chaque écran d'interface doit montrer le logo `projectlibre-logo.png`, d'au moins 144 × 31 px, en haut à gauche, aligné sur la barre de menus et à côté du menu Fichier. Un clic sur le logo mène à http://www.projectlibre.com.
- Pris en compte pour la phase 4 (React).
- Décision du responsable (2026-11-27) : le code migré est publié sous **CPAL 1.0**, sur le compte GitHub `berkum` (voir `NOTICE.md`).

## Décisions d'architecture prises en phase 0

1. **Un build Gradle multi-projets** (Kotlin DSL, wrapper 9.9.1) couvre tout le dépôt, code d'origine compris. Ant ne sert qu'à prouver que le build d'origine fonctionne.
2. **Le code d'origine est un sous-module git** épinglé : on ne peut pas le modifier par inadvertance, et sa provenance est vérifiable.
3. **Le harnais sans interface est un sous-projet séparé** (`legacy/harness`), qui n'ajoute aucune bibliothèque au classpath d'origine.
4. **Les métriques de jetons sont relevées dans les transcriptions de Claude Code** (`metrics/collect_tokens.py`), par phase et par agent.
