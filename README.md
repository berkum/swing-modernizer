# Swing Modernizer

Outil qui prend le code source d'une application **Java Swing** et en extrait la logique d'affaires vers un back-end **Spring Boot**, avec un front-end **React** de base. Il prouve l'équivalence de comportement par des tests de caractérisation.

Il produit :
1. un inventaire des règles d'affaires et de leur enchevêtrement avec l'interface ;
2. des tests de caractérisation qui figent le comportement actuel ;
3. un back-end Spring Boot (API REST) contenant la logique extraite ;
4. un front-end React de base ;
5. un rapport d'équivalence ;
6. un rapport de métriques : temps, jetons, coût, part déterministe et part IA.

L'outil est générique : ce qui est propre à une application passe par sa configuration. Il fonctionne en deux modes :
- **Sans IA, par défaut** : analyse, inventaire, caractérisation, extraction de tout ce qui suit un motif connu, génération par gabarits et vérification. Le résultat est reproductible et gratuit, et le code ne quitte pas la machine. Ce que l'analyse statique ne sait pas trancher est listé précisément, à traiter à la main.
- **Avec IA** (`ai.enabled: true`, par application ; **seule l'infrastructure est faite** : estimation, approbation, budget, passerelle Anthropic) : conversion complète avec preuve d'équivalence. Un modèle démêle les cas enchevêtrés, nomme les services et décrit les règles, toujours dans la limite d'une estimation de jetons approuvée. Il ne convertit pas Swing vers un autre framework d'interface : il **sort la logique d'affaires dans des services indépendants**.

## État d'avancement

| Phase | Statut |
|---|---|
| 0. Cadrage | **terminée** : [docs/phase-0-cadrage.md](docs/phase-0-cadrage.md) |
| 1. Analyse et cartographie | **terminée** : [docs/phase-1-analyse-cartographie.md](docs/phase-1-analyse-cartographie.md) ; inventaires de [ProjectLibre](runs/projectlibre/02-map/inventaire-regles.md) et d'[uniCenta](runs/unicenta-opos/02-map/inventaire-regles.md) |
| 2. Caractérisation | **terminée, périmètre réduit** : [docs/phase-2-caracterisation.md](docs/phase-2-caracterisation.md) ; 1 797 cas et 3 scénarios de référence pour ProjectLibre |
| 3. Extraction et génération | **terminée** : [docs/phase-3-extraction-generation.md](docs/phase-3-extraction-generation.md) ; back-end Spring Boot et front-end React générés pour les deux applications |
| 4. Vérification | **terminée** : [docs/phase-4-verification.md](docs/phase-4-verification.md) ; ProjectLibre **100 %** des références reproduites ([rapport](runs/projectlibre/06-verify/verification.md)), uniCenta 98,5 % ([rapport](runs/unicenta-opos/06-verify/verification.md)) |
| 5. Publication | étude de cas rédigée : [docs/etude-de-cas.md](docs/etude-de-cas.md) ; dépôt public à créer |

## Utilisation

Prérequis : JDK 21, et Node.js (npm) pour construire le front-end généré. Le wrapper Gradle télécharge Gradle.

```bash
./gradlew check                      # outil + tests (couverture minimale : 95 % lignes, 90 % branches)
./gradlew :tool:installDist          # → tool/build/install/modernize/bin/modernize

modernize analyze  corpus/projectlibre.modernize.yaml   # 1. analyse
modernize map      corpus/projectlibre.modernize.yaml   # 2. cartographie
modernize characterize corpus/projectlibre.modernize.yaml  # 3. cas et scénarios de référence
modernize extract  corpus/projectlibre.modernize.yaml   # 4. extraction de la logique d'affaires
modernize generate corpus/projectlibre.modernize.yaml   # 5. back-end Spring Boot + front-end React
modernize verify   corpus/projectlibre.modernize.yaml   # 6. construction, démarrage, rejeu : rapport d'équivalence
modernize metrics  corpus/projectlibre.modernize.yaml   # 7. rapport de métriques

# Seulement pour une application qui active l'IA (ai.enabled: true) :
modernize estimate corpus/projectlibre.modernize.yaml   # jetons et coût prévus ; rien n'est dépensé
modernize approve  corpus/projectlibre.modernize.yaml   # plafond : l'estimé + 20 %, ou --max-tokens / --max-usd
```

- **Idempotence** : chaque étape écrit ses sorties et un manifeste dans `runs/<application>/<NN-étape>/`. Elle n'est pas rejouée si ses entrées n'ont pas changé.
- **IA en option** : avec `ai.enabled: true`, une étape assistée ne démarre pas sans estimation approuvée, et elle s'arrête une fois le plafond atteint. Les identifiants de l'API Anthropic viennent de l'environnement (`ANTHROPIC_API_KEY`).

## Résultats (sans IA)

| | ProjectLibre | uniCenta oPOS |
|---|---:|---:|
| Règles d'affaires inventoriées | 1 230 | 602 |
| … mêlées à l'interface | 6,7 % | 22,8 % |
| Règles extractibles sans IA | 93,3 % | 77,2 % |
| Précision du classement (échantillon relu) | 89 % | 97 % |
| Règles couvertes par la caractérisation | 68,9 % | 20,4 % |
| Fichiers extraits / types d'interface encore tirés | 1 005 / 347 | 563 / 205 |
| Références reproduites par le back-end généré | **1 797 / 1 797 (100 %)** | 324 / 329 (98,5 %) |
| Durée du pipeline complet | 5 min | 2 min |

## Configuration d'une application

```yaml
name: projectlibre                     # nom du dossier de sortie dans runs/
sourceRoots: [projectlibre/projectlibre_core/src, ...]
excludes: ["net/sf/mpxj/**"]           # code qui n'est pas celui de l'application
classpath: [projectlibre/projectlibre_contrib/lib/**/*.jar]
license:                               # recopiée dans tout ce qui est généré
  spdx: CPAL-1.0
  attribution: "ProjectLibre, open source project management software. ..."
analysis:                              # facultatif
  sourceLevel: 21                      # niveau Java des sources
  uiPackages: [org.pushingpixels]      # boîtes à outils d'interface en plus de Swing/AWT/JavaFX
  uiApplicationPackages: ["com.projectlibre1.pm.graphic.**"]   # code d'interface de l'application
domains:                               # où vit le métier ; ordre de l'inventaire
  - name: scheduling
    priority: true
    packages: ["com.projectlibre1.pm.scheduling.**"]
ai:                                    # facultatif ; sans ce bloc, aucune IA n'est appelée
  enabled: false
  model: claude-opus-5-5
  bytesPerToken: 3.5
  outputTokensPerInput: 0.25
  approvalMargin: 0.2
```

## Structure

```
tool/          code de l'outil (CLI et étapes du pipeline)
tool-tests/    tests de l'outil
corpus/        applications de validation, jamais modifiées, et leur configuration
runs/          sorties de l'outil par application
spikes/        prototype de faisabilité de la phase 0 (hors outil)
scripts/       métriques de développement (jetons des agents qui construisent l'outil)
docs/          décisions d'architecture, fiches de phase, études de cas
```

## Corpus

| Application | Rôle | Licence |
|---|---|---|
| [ProjectLibre](https://www.projectlibre.com) 1.9.8 | cas principal : gestion de projet, ordonnancement | CPAL 1.0 |
| [uniCenta oPOS](https://unicenta.com) 5.0 | cas secondaire : point de vente, formulaires et SQL | GPL v3 |

`corpus/projectlibre` est un sous-module git (`git clone --recurse-submodules`). La procédure pour obtenir uniCenta est dans la [fiche de cadrage](docs/phase-0-cadrage.md).

## Licence

L'outil est sous licence Apache 2.0 ([LICENSE](LICENSE)). Les sorties générées pour une application portent la licence de celle-ci : voir [NOTICE.md](NOTICE.md).
