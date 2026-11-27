# Modernisation de ProjectLibre Desktop : Swing → Spring Boot + React

Démonstration de méthode : extraire les règles d'affaires d'une application Java Swing et les migrer vers un back-end Spring Boot et un front-end React. Des tests de caractérisation (golden master) prouvent que les résultats sont préservés.

Seules les fonctions existantes de la version de bureau open source sont migrées. Le projet ne s'appuie en rien sur la version web commerciale de l'éditeur.

> **ProjectLibre, open source project management software.** — Copyright © 2012-2025, ProjectLibre, Inc. — http://www.projectlibre.com
> Ce dépôt, comme le code d'origine, est distribué sous la Common Public Attribution License 1.0 : voir [LICENSE](LICENSE) et [NOTICE.md](NOTICE.md).

## État d'avancement

| Phase | Statut | Livrable |
|---|---|---|
| 0. Cadrage technique | **terminée** | [docs/phase-0-fiche.md](docs/phase-0-fiche.md) |
| 1. Cartographie des règles | à faire | `docs/inventaire-regles.md` |
| 2. Golden master | à faire | `golden/` |
| 3. Back-end Spring Boot | à faire | `backend/` |
| 4. Interface React | à faire | `frontend/` |
| 5. Publication | à faire | |

## Structure

```
legacy/projectlibre   code d'origine 1.9.8 (sous-module git, jamais modifié)
legacy/engine         build Gradle du code d'origine
legacy/harness        exécution du moteur d'origine sans interface → JSON
docs/                 fiches de phase, inventaire des règles, décisions
metrics/              jetons, coûts et temps par phase et par agent
```

## Démarrage

Prérequis : JDK 21, git. Le wrapper Gradle télécharge Gradle 9.9.1.

```bash
git clone --recurse-submodules <ce dépôt>
./gradlew check                                   # compile le code d'origine et lance les tests du harnais
./gradlew :legacy:harness:installDist
legacy/harness/build/install/harness/bin/harness "chemin/vers/projet.mpp" sortie.json
```

## Métriques

```bash
python metrics/collect_tokens.py --phases metrics/phases.json --out metrics/tokens.json
```

Le script additionne les jetons de chaque réponse dans les transcriptions de Claude Code (agent principal et sous-agents), par phase et par agent. Il les valorise avec `metrics/pricing.json`. Ce sont des coûts en équivalent API, hypothèses comprises.
