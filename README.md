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
- **Avec IA** (`ai.enabled: true`, par application) : conversion complète avec preuve d'équivalence. Un modèle démêle les cas enchevêtrés, nomme les services et décrit les règles, toujours dans la limite d'une estimation de jetons approuvée. Il ne convertit pas Swing vers un autre framework d'interface : il **sort la logique d'affaires dans des services indépendants**.

## État d'avancement

| Phase | Statut |
|---|---|
| 0. Cadrage | **terminée** : [docs/phase-0-cadrage.md](docs/phase-0-cadrage.md) |
| 1. Analyse et cartographie | à faire |
| 2. Caractérisation | à faire |
| 3. Extraction et génération | à faire |
| 4. Vérification | à faire |
| 5. Publication | à faire |

## Utilisation

Prérequis : JDK 21. Le wrapper Gradle télécharge Gradle.

```bash
./gradlew check                      # outil + tests (couverture minimale : 95 % lignes, 90 % branches)
./gradlew :tool:installDist          # → tool/build/install/modernize/bin/modernize

modernize analyze  corpus/projectlibre.modernize.yaml   # 1. analyse
modernize map      corpus/projectlibre.modernize.yaml   # 2. cartographie
modernize metrics  corpus/projectlibre.modernize.yaml   # 7. rapport de métriques

# Seulement pour une application qui active l'IA (ai.enabled: true) :
modernize estimate corpus/projectlibre.modernize.yaml   # jetons et coût prévus ; rien n'est dépensé
modernize approve  corpus/projectlibre.modernize.yaml   # plafond : l'estimé + 20 %, ou --max-tokens / --max-usd
```

- **Idempotence** : chaque étape écrit ses sorties et un manifeste dans `runs/<application>/<NN-étape>/`. Elle n'est pas rejouée si ses entrées n'ont pas changé.
- **IA en option** : avec `ai.enabled: true`, une étape assistée ne démarre pas sans estimation approuvée, et elle s'arrête une fois le plafond atteint. Les identifiants de l'API Anthropic viennent de l'environnement (`ANTHROPIC_API_KEY`).

## Configuration d'une application

```yaml
name: projectlibre                     # nom du dossier de sortie dans runs/
sourceRoots: [projectlibre/projectlibre_core/src, ...]
excludes: ["net/sf/mpxj/**"]           # code qui n'est pas celui de l'application
classpath: [projectlibre/projectlibre_contrib/lib/**/*.jar]
license:                               # recopiée dans tout ce qui est généré
  spdx: CPAL-1.0
  attribution: "ProjectLibre, open source project management software. ..."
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
