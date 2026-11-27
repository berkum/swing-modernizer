# Phase 0 — Cadrage

Établi le 2026-11-27. Critère de sortie de l'énoncé : les deux applications cibles compilent et démarrent ; le squelette du CLI est en place, avec la journalisation des métriques.

## Bilan

| Exigence | État | Preuve |
|---|---|---|
| ProjectLibre compile tel quel | ✅ | JDK 21.0.8, Ant (`build.xml` d'origine) et Gradle (`spikes/projectlibre-headless/engine`) |
| ProjectLibre démarre | ✅ | fenêtre principale ouverte sur l'exemple `New Product.mpp` ; moteur exécuté sans interface sur les 3 exemples (`spikes/projectlibre-headless`, 6 tests) |
| uniCenta oPOS compile tel quel | ✅ avec réserve | JDK 11 + Maven, `BUILD SUCCESS`, 6 tests d'origine verts. Une dépendance absente des dépôts Maven, reprise de la version binaire officielle |
| uniCenta oPOS démarre | ✅ avec réserve | processus lancé, base Derby embarquée créée, boîte de premier lancement « Cash Register message » affichée. L'écran de caisse, derrière ce dialogue, n'a pas été atteint |
| Application secondaire choisie | ✅ | uniCenta oPOS (décision du responsable) |
| Briques techniques décidées | ✅ | [decisions.md](decisions.md) D2 à D8 |
| Squelette du CLI | ✅ | `modernize` : 6 étapes, plus `estimate`, `approve`, `metrics` ; idempotent ; 70 tests ; couverture 96,2 % lignes / 93,5 % branches |
| Journalisation des métriques | ✅ | `runs/<application>/metrics.jsonl`, rapport `modernize metrics` ; métriques de développement dans `scripts/dev-metrics` |
| Estimation des jetons avant toute étape IA | ✅ | exigence ajoutée par le responsable, [decisions.md](decisions.md) D8 |
| Fonctionnement sans IA | ✅ | décision du responsable, [decisions.md](decisions.md) D11 : l'IA est désactivée par défaut, aucune étape n'en dépend |

L'outil tourne déjà sur les deux applications **sans modification de son code** : seule la configuration diffère.

## ProjectLibre Desktop 1.9.8

| | |
|---|---|
| Source | `https://git.code.sf.net/p/projectlibre/code`, commit `0530be227f4a10c5545cce8d3db20ac5a4d76a66` (2025-04-30) |
| Emplacement | `corpus/projectlibre` (sous-module) ; configuration `corpus/projectlibre.modernize.yaml` |
| Licence | CPAL 1.0 ; attribution « ProjectLibre, open source project management software. Copyright © 2012-2025, ProjectLibre, Inc. » |
| Java | source/target 21 ; compile sans modification avec le JDK 21.0.8 |
| Build | Ant : `ant -Dbuild_contrib=false dist`. Sans ce paramètre, le build réécrit six JAR versionnés de `projectlibre_contrib` |
| Point d'entrée | `com.projectlibre1.main.Main` → `StartupFactory` |
| Dépendances | 35 JAR fournis en binaire dans `projectlibre_contrib/lib` (Groovy 2.4, XStream 1.4.10, JasperReports, POI, JAXB…) |
| Formats | `.pod` natif (sérialisation Java), `.mpp`, `.mpx` et `.xml` MS Project via MPXJ |

### Taille, mesurée par `modernize analyze`

| | Fichiers | Lignes | Octets |
|---|---:|---:|---:|
| Code de l'application | 1 180 | 224 155 | 9 116 448 |
| Exclu : MPXJ embarqué (718 fichiers) et test d'origine (1) | 719 | 326 720 | 10 573 774 |

- 418 fichiers de l'application importent `javax.swing` ou `java.awt`. Aucun n'importe JDBC : ProjectLibre persiste par sérialisation et par fichiers.
- Répartition par module (relevé manuel) : core 627 fichiers (101 049 lignes), ui 445 (103 700), exchange 92 hors MPXJ (14 092), reports 6, contrib 10.

### Constats

- **Exemples natifs illisibles** : les trois exemples `.pod` livrés ne s'ouvrent pas avec la 1.9.8 (`ClassNotFoundException: com.projity.server.data.ProjectData`). Ils ont été sérialisés sous l'ancien nom de package `com.projity`, renommé depuis en `com.projectlibre1`. Les mêmes exemples en `.mpp` s'ouvrent.
- **Moteur couplé à l'interface** : il ne s'exécute sans interface qu'après trois réglages, que le harnais de faisabilité reproduit et que le harnais généré devra reproduire :
  - le mode autonome (`Environment.setStandAlone`, avec un `DefaultUser`) ;
  - une `JobQueue`, normalement créée par l'interface ;
  - `Init.initialize()`.
- **Reproductibilité** :
  - fuseau et locale sont fixés (`UTC`, `en-US`), sinon les dates dépendent du poste ;
  - le nom du projet et les `uniqueId` sont générés par des compteurs globaux à la JVM et doivent être exclus des sorties de référence.

## uniCenta oPOS 5.0

| | |
|---|---|
| Source | `https://sourceforge.net/projects/unicentaopos/files/source/unicenta-opos-5.0.zip/download`, la plus récente des sources officielles (fichiers du 2023-03-26, mis en ligne le 2023-12-27). Le projet n'a pas de dépôt de code public |
| Sommes | SHA-256 `b403def51037b3f208c623d9a5bfaf9eeaaaaa2273c19ef678d5b3514d6f7244` ; MD5 `2b58c1598abea3b3c67afa44d4757f18`, identique à celle publiée par SourceForge ; 7 466 453 octets |
| Emplacement | extrait sans modification dans `corpus/unicenta-opos` (non versionné ici) ; configuration `corpus/unicenta-opos.modernize.yaml` |
| Licence | GPL v3 ou ultérieure (`src/other/license/license.txt`, « Copyright 2009-2023 uniCenta ») |
| Java | source/target 11. **Le JDK 21 échoue** : à la compilation, le processeur d'annotations de Lombok 1.18.6 plante ; à l'exécution, WebLaF et XStream lèvent `InaccessibleObjectException` |
| Build | Maven 3.9.16 et Temurin 11.0.33.1, dans `tools/` : `mvn -B -Dmaven.repo.local=tools/m2repo clean package` → `BUILD SUCCESS` en 1 min, 6 tests verts |
| Point d'entrée | `com.unicenta.pos.forms.StartPOS` ; lancement : `java -jar target/unicentaopos.jar` |
| Base | Derby embarquée par défaut : `jdbc:derby:${user.home}/.unicenta/unicentaopos-database;create=true`. Le README annonce MySQL obligatoire, à tort |
| Dépendances | 67 directes, 175 JAR résolus. Derby, SQLite et pilotes MySQL, MariaDB, PostgreSQL ; JasperReports, JavaFX 11, FlatLaf, WebLaF, SwingX, BeanShell, Lombok ; Spring 5.1 et Groovy 2.4 en transitif |

**Dépendance introuvable** : `uk.co.pos_apps:openbravo:1.0-SNAPSHOT` n'existe dans aucun des cinq dépôts Maven déclarés.
- Elle a été reprise de la version binaire officielle `unicentaopos-5.0_no_installer-1.zip` : MD5 `3577e3e51847d3c5c77e7695e58db07c`, identique à celle de SourceForge ; SHA-256 `0c57767b3a268540a79ad730b45cbf4d52fec221637d288f3d734dbc96c02f9c`.
- Le JAR `lib/openbravo-1.0-SNAPSHOT.jar` a été installé dans `tools/m2repo`.
- Les sources et le `pom.xml` sont intacts.

### Taille, mesurée par `modernize analyze`

| | Fichiers | Lignes | Octets |
|---|---:|---:|---:|
| Code de l'application | 618 | 133 520 | 5 010 123 |
| Exclu : exemple usb4java | 1 | 93 | 2 874 |

- 299 fichiers importent Swing/AWT et 31 importent JDBC, dont **20 qui importent les deux** : du SQL atteint depuis le code d'interface.
- Hors imports, le relevé de l'agent de cadrage montre l'ampleur du SQL :
  - 53 fichiers contiennent du SQL littéral, dont 28 qui importent aussi Swing/AWT ;
  - 261 fichiers passent par la couche JDBC maison `com.unicenta.data.loader` (`PreparedSentence`, `StaticSentence`).
- Fichiers d'interface les plus chargés en SQL : `pos/transfer/Transfer.java` (161 littéraux), `forms/DataLogicSystem.java` (38), `panels/PaymentsModel.java` (11).
- Ressources : 172 fichiers `.form` NetBeans, 70 scripts BeanShell, 67 rapports Jasper, 21 scripts SQL (création et mise à niveau pour cinq bases).

### Fichiers écrits hors du dépôt

Écrits par le build et l'exécution d'uniCenta :
- `%USERPROFILE%\.unicenta\` : journal et base Derby, environ 1,9 Mo ;
- `%USERPROFILE%\.openjfx\cache` ;
- `%TEMP%\flatlaf.temp\` ;
- un JAR temporaire de Mockito.

Le fichier de configuration `%USERPROFILE%\unicentaopos.properties` n'a pas été créé, car le dialogue de premier lancement n'a pas reçu de réponse.

## Estimation de l'assistance IA (option, phase 0, heuristique non calibrée)

Par défaut, l'outil est déterministe et l'estimation vaut **0 jeton** pour les deux applications (décision D11).

Si l'on activait l'IA (`ai.enabled: true`), `modernize estimate` prévoirait pour la seule cartographie les chiffres ci-dessous (Opus 5.5, sans cache, donc borne haute). Ils ont été mesurés avant la décision D11 :

| Application | Appels | Jetons d'entrée | Jetons de sortie | Coût estimé |
|---|---:|---:|---:|---:|
| ProjectLibre | 1 180 | 3 194 700 | 798 675 | 28,75 $ |
| uniCenta oPOS | 618 | 1 740 464 | 435 116 | 15,66 $ |

Ces chiffres reposent sur une heuristique : un appel par fichier, 3,5 octets par jeton, sortie égale à 25 % de l'entrée. En phase 1, l'estimation sera refaite avec l'API de comptage des jetons, sur les requêtes réellement prévues, avant toute approbation.
