<div align="center">

# Swing Modernizer

### Sortez la logique d'affaires de vos applications Java Swing, vers Spring Boot et React, avec la preuve que rien n'a changé.

[![Licence : Apache 2.0](https://img.shields.io/badge/licence-Apache%202.0-blue.svg)](LICENSE)
![Java 21](https://img.shields.io/badge/Java-21-orange.svg)
![Spring Boot 4.1](https://img.shields.io/badge/Spring%20Boot-4.1-6DB33F.svg)
![React 19](https://img.shields.io/badge/React-19-61DAFB.svg)
![Sans IA par défaut](https://img.shields.io/badge/IA-optionnelle-lightgrey.svg)

**[Résultats](#résultats-sur-de-vraies-applications)** · **[Comment ça marche](#comment-ça-marche)** · **[Essayer](#essayer-en-5-minutes)** · **[Finir la conversion avec nous](#finir-la-conversion)**

</div>

> 💼 **Services de consultation.** Vous voulez appliquer l'outil à votre application Swing ? Nous offrons des services payants pour l'implanter avec vous : diagnostic de votre code, finition de la conversion, accompagnement de vos équipes. **[Découvrez nos offres sur notre site][site]** ou **[écrivez-nous][contact]**, nous vous répondons avec une proposition de diagnostic.

---

Votre application de bureau tourne depuis quinze ans. Elle contient des années de règles d'affaires, souvent sans documentation, et mêlées aux écrans. La réécrire à la main coûte cher et comporte un risque : perdre une règle sans s'en rendre compte.

**Swing Modernizer automatise la partie mécanique de la migration et mesure le reste.** Sur votre code source, il :

1. **inventorie** chaque règle d'affaires et mesure à quel point elle est mêlée à l'interface ;
2. **fige le comportement actuel** en exécutant le code d'origine et en enregistrant ses résultats de référence ;
3. **extrait** la logique et **génère** un back-end Spring Boot (API REST) et un front-end React ;
4. **prouve l'équivalence** : chaque référence est rejouée sur le nouveau back-end et comparée au caractère près ;
5. **calcule votre taux de conversion** : la part des règles convertie et prouvée, et la liste exacte de ce qu'il reste à faire.

Tout tourne sur votre machine, sans IA, en quelques minutes. Le code ne sort jamais de chez vous.

## Résultats sur de vraies applications

Trois applications open source réelles. L'outil en a extrait la logique d'affaires vers Spring Boot et a prouvé son équivalence, sans retouche manuelle du code produit. Les écrans, eux, restent à refaire ([pourquoi](#limites-connues)).

| | **ProjectLibre** | **OpenRocket** | **uniCenta oPOS** | **Votre application** |
|---|:---:|:---:|:---:|:---:|
| Domaine | gestion de projet, ordonnancement | simulation de fusées : aérodynamique, vol | point de vente | ? |
| Taille | ~1 000 fichiers Java | ~1 100 fichiers Java | ~600 fichiers Java | |
| Règles d'affaires inventoriées | 1 230 | 2 088 | 602 | |
| Back-end Spring Boot et front-end React générés, construits, démarrés | ✅ | ✅ | ✅ | |
| Références reproduites par le nouveau back-end | **1 797 / 1 797 (100 %)** | **2 120 / 2 120 (100 %)** | 324 / 329 (98,5 %) | |
| Scénarios complets reproduits | **3 / 3** | **15 / 15** | — | |
| **Taux de conversion** | **68,9 %** | **64,5 %** | **19,6 %** | [à mesurer →](#finir-la-conversion) |
| Durée du pipeline complet | 5 min | 12 min | 2 min | |
| Coût en IA | 0 $ | 0 $ | 0 $ | |

> 📊 **Et votre application ?** Le taux dépend de votre code, et il se mesure en quelques jours sur une copie, chez vous. **[Demandez un diagnostic][contact]** : inventaire des règles d'affaires, taux de conversion mesuré, et chiffrage précis du reste à faire.

### Le taux de conversion, c'est quoi ?

C'est la part des règles d'affaires qui sont **converties automatiquement et dont l'équivalence est prouvée**. « Prouvée » veut dire : la règle a été exécutée sur l'application d'origine, par un cas de test ou au sein d'un scénario complet, et tout ce que ces exécutions ont produit est reproduit au caractère près par le back-end généré. Les autres règles se répartissent en catégories précises, chacune avec son travail à faire :

**ProjectLibre** : 68,9 % converti et prouvé

```
████████████████████████████░░░░░░░░░░░░  68,9 %
```

| Règles | Nombre | Part | Ce qu'il reste à faire |
|---|---:|---:|---|
| ✅ converties et prouvées | 848 | 68,9 % | rien |
| 🔧 à démêler de l'interface | 59 | 4,8 % | séparer la logique du code d'écran, puis la vérifier |
| 📝 extraites, sans référence | 323 | 26,3 % | écrire des cas de test métier, puis vérifier |
| ⚠️ avec un écart | 0 | 0 % | — |

**OpenRocket** : 64,5 % converti et prouvé

```
██████████████████████████░░░░░░░░░░░░░░  64,5 %
```

| Règles | Nombre | Part | Ce qu'il reste à faire |
|---|---:|---:|---|
| ✅ converties et prouvées | 1 346 | 64,5 % | rien |
| 🔧 à démêler de l'interface | 154 | 7,4 % | séparer la logique du code d'écran, puis la vérifier |
| 📝 extraites, sans référence | 583 | 27,9 % | écrire des cas de test métier, puis vérifier |
| 🌐 dépendant d'un service distant | 5 | 0,2 % | remplacer le service (thrustcurve.org) par un double de test, puis vérifier |
| ⚠️ avec un écart | 0 | 0 % | — |

**uniCenta oPOS** : 19,6 % converti et prouvé

```
████████░░░░░░░░░░░░░░░░░░░░░░░░░░░░░░░░  19,6 %
```

| Règles | Nombre | Part | Ce qu'il reste à faire |
|---|---:|---:|---|
| ✅ converties et prouvées | 118 | 19,6 % | rien |
| 🔧 à démêler de l'interface | 137 | 22,8 % | séparer la logique du code d'écran, puis la vérifier |
| 📝 extraites, sans référence | 342 | 56,8 % | écrire des cas de test métier (base de données de test), puis vérifier |
| ⚠️ avec un écart | 5 | 0,8 % | messages d'erreur du JDK 11 qui ont changé en JDK 21 |

**Pourquoi de tels écarts ?** ProjectLibre et OpenRocket sont riches en calculs purs (dates, durées, chemin critique, coûts ; aérodynamique, masses, trajectoire), que l'outil sait exécuter et figer seul. uniCenta est surtout un logiciel de formulaires et d'accès à une base de données : ses règles ont besoin de données réelles et de scénarios métier pour être vérifiées. Le taux dépend de votre application, et l'outil vous le donne en quelques minutes, chiffres à l'appui.

> **Notre engagement d'honnêteté** : l'outil ne masque aucun écart et n'applique aucune tolérance. Ce qui n'est pas prouvé est présenté comme tel. Les rapports complets sont publiés : [ProjectLibre](runs/projectlibre/06-verify/verification.md), [OpenRocket](runs/openrocket/06-verify/verification.md), [uniCenta](runs/unicenta-opos/06-verify/verification.md), [étude de cas](docs/etude-de-cas.md).

## Voir les applications converties

[![Ouvrir dans GitHub Codespaces](https://github.com/codespaces/badge.svg)](https://codespaces.new/berkum/swing-modernizer?quickstart=1)

- **En un clic, sans rien installer** : le bouton ci-dessus ouvre un Codespace où OpenRocket et ProjectLibre convertis démarrent tout seuls. Le guide [`DEMO.md`](.devcontainer/DEMO.md) s'ouvre avec. Il faut un compte GitHub, et le Codespace utilise votre quota gratuit.
- **Sur votre machine** : téléchargez un paquet de la [dernière release](https://github.com/berkum/swing-modernizer/releases/latest), dézippez-le, puis lancez `./start.sh` (ou `start.bat`) et ouvrez http://localhost:8080. Il faut Java 21. Chaque paquet contient les fichiers d'exemple, la licence d'origine et le rapport d'équivalence. La CI les reconstruit depuis les sources et refait la preuve à chaque version.

| OpenRocket : un vol rejoué sur le back-end Spring Boot | ProjectLibre : un planning recalculé |
|---|---|
| ![Scénario OpenRocket](docs/images/openrocket-scenario.png) | ![Scénario ProjectLibre](docs/images/projectlibre-scenario.png) |
| ![Règles OpenRocket](docs/images/openrocket-regles.png) | ![Règles ProjectLibre](docs/images/projectlibre-regles.png) |

Ce que vous voyez est le front-end React générique de l'outil : la liste des règles, que l'on peut exécuter une à une, et le lancement des scénarios. Les écrans d'origine ne sont pas reproduits ([pourquoi](#limites-connues)).

## Comment ça marche

```
 Code Swing ──► analyze ──► map ──► characterize ──► extract ──► generate ──► verify
                 faits     règles    références      logique     Spring Boot   preuve +
                                     d'origine       métier      + React       taux de conversion
```

| Étape | Ce que vous obtenez |
|---|---|
| `analyze` | les composants Swing, listeners, modèles, accès SQL et fichiers de chaque méthode |
| `map` | **l'inventaire des règles d'affaires** et leur degré d'enchevêtrement avec l'interface : un document lisible par le métier |
| `characterize` | des **tests de caractérisation** : le comportement actuel, figé, exécuté sur le code d'origine |
| `extract` | la logique d'affaires et ce dont elle a besoin, compilée sans le reste de l'application |
| `generate` | un **back-end Spring Boot 4.1** (API REST) et un **front-end React 19**, avec la licence et l'attribution d'origine conservées |
| `verify` | le **rapport d'équivalence** et le **taux de conversion** |
| `metrics` | le temps, les jetons et le coût de chaque étape, avec la part déterministe |

**Ce qui distingue l'outil :**

- 🔒 **Local et déterministe.** Sans IA par défaut : même résultat à chaque exécution, aucun coût, et votre code ne quitte pas votre poste.
- 🎯 **Une preuve plutôt qu'une promesse.** L'équivalence se vérifie au caractère près sur des milliers de cas, pas « à l'œil ».
- 🧭 **Un reste à faire mesuré.** Vous savez exactement quelles règles restent à traiter et pourquoi, ce qui permet de chiffrer la fin du projet.
- 🧩 **Générique.** Ce qui est propre à une application tient dans un fichier YAML ; aucune ligne de l'outil n'est écrite pour une application donnée.
- 💰 **IA sous contrôle** (en option, en cours de développement) : estimation des jetons et du coût **avant** toute dépense, approbation explicite, plafond strict.

## Essayer en 5 minutes

Prérequis : JDK 21 et Node.js. Le wrapper Gradle télécharge le reste.

```bash
git clone --recurse-submodules https://github.com/berkum/swing-modernizer.git
cd swing-modernizer
./gradlew :tool:installDist          # → tool/build/install/modernize/bin/modernize

modernize analyze      corpus/projectlibre.modernize.yaml
modernize map          corpus/projectlibre.modernize.yaml
modernize characterize corpus/projectlibre.modernize.yaml
modernize extract      corpus/projectlibre.modernize.yaml
modernize generate     corpus/projectlibre.modernize.yaml
modernize verify       corpus/projectlibre.modernize.yaml
# Conversion rate: 68,9 % of the business rules converted with a proof of equivalence (848 of 1230); ...
modernize metrics      corpus/projectlibre.modernize.yaml
```

Pour votre application, écrivez son fichier de configuration ([exemple ci-dessous](#configuration-dune-application)) et lancez les mêmes commandes. À la fin, `verify` et `metrics` affichent **votre taux de conversion**.

---

## Finir la conversion

**L'outil fait la partie mécanique. Nous pouvons faire le reste.** L'outil est libre et gratuit ; l'aide à son implantation sur votre code est un service de consultation payant, présenté sur **[notre site][site]**.

À la fin d'une exécution, vous connaissez votre taux de conversion et la liste exacte des règles restantes. Il reste en général trois types de travail, que l'outil chiffre précisément :

| Travail restant | Ce que nous faisons |
|---|---|
| 🔧 **Règles mêlées à l'interface** | nous séparons la logique du code d'écran, la plaçons dans des services métier nommés et la vérifions |
| 📝 **Règles sans référence** | avec vos experts métier, nous écrivons les scénarios et jeux de données qui les figent, puis nous prouvons l'équivalence |
| 🏗️ **Découplage et architecture cible** | nous retirons les dépendances d'interface encore tirées par le métier, nommons les services d'après votre domaine, et adaptons la persistance, la sécurité et le déploiement à votre contexte |

### Nos offres

| | **Diagnostic** | **Finition** | **Accompagnement** |
|---|---|---|---|
| Pour qui | vous évaluez la faisabilité | vous voulez un back-end complet et prouvé | vous migrez un parc d'applications |
| Livrables | inventaire des règles, taux de conversion, chiffrage du reste à faire | 100 % des règles retenues converties, avec la preuve d'équivalence | méthode, outillage et formation de vos équipes, suivi des migrations |
| Durée | quelques jours | selon le taux mesuré | sur mesure |

**Pourquoi nous ?** Nous avons conçu l'outil, et chaque chiffre de cette page vient d'une exécution réelle, publiée et reproductible. Vous payez pour le reste à faire mesuré, pas pour une estimation au doigt mouillé.

👉 **Parlons de votre application : [écrivez-nous][contact]**, en décrivant votre application (domaine, taille, version de Java, échéance). Les échanges restent confidentiels, et nous vous répondons avec une proposition de diagnostic.

Une question sur l'outil lui-même ? [Ouvrez une issue](https://github.com/berkum/swing-modernizer/issues/new) (publique).

[site]: https://www.berkum-systems.workers.dev
[contact]: mailto:berkumsystems@yahoo.ca?subject=Migration%20d%27une%20application%20Swing&body=Application%20et%20domaine%20%3A%20%0ATaille%20%28fichiers%20Java%2C%20environ%29%20%3A%20%0AVersion%20de%20Java%20%3A%20%0A%C3%89ch%C3%A9ance%20souhait%C3%A9e%20%3A%20%0A

---

## Prochaines démonstrations

Nous voulons montrer le plus de conversions possible, mesurées de la même façon. Candidats retenus :

| Application | Interface d'origine | Pourquoi |
|---|---|---|
| [Logisim-evolution](https://github.com/logisim-evolution/logisim-evolution) | Swing | simulation de circuits, déterministe |
| [Portfolio Performance](https://github.com/portfolio-performance/portfolio) | SWT / Eclipse RCP | calcul financier ; ouvrirait l'outil à SWT |
| [GanttProject](https://github.com/bardsoftware/ganttproject) | Swing, JavaFX et Kotlin | même domaine que ProjectLibre ; son cœur est passé en Kotlin : il faudra d'abord une analyse Kotlin |

Vous avez une application Swing open source à proposer ? [Ouvrez une issue](https://github.com/berkum/swing-modernizer/issues/new?title=Application%20%C3%A0%20d%C3%A9montrer&labels=demo).

---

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
```

Configurations complètes : [`corpus/projectlibre.modernize.yaml`](corpus/projectlibre.modernize.yaml), [`corpus/openrocket.modernize.yaml`](corpus/openrocket.modernize.yaml), [`corpus/unicenta-opos.modernize.yaml`](corpus/unicenta-opos.modernize.yaml).

## Pour les curieux

<details>
<summary><b>Détails techniques, limites et état du projet</b></summary>

### Les deux modes

- **Sans IA, par défaut** : analyse, inventaire, caractérisation, extraction, génération par gabarits et vérification. Reproductible, gratuit et local. Ce que l'analyse statique ne sait pas trancher est listé précisément.
- **Avec IA** (`ai.enabled: true`) : un modèle démêlera les cas enchevêtrés, nommera les services et décrira les règles, dans la limite d'une estimation de jetons approuvée (`modernize estimate`, puis `modernize approve`). **Seule l'infrastructure est faite** : estimation, approbation, budget, passerelle Anthropic. Aucune étape n'exploite encore le modèle, et tous les résultats de cette page sont ceux du mode sans IA.

### Limites connues

- Ce qui est migré et prouvé, c'est la **logique d'affaires**, appelée directement sous l'interface des deux côtés. Les parcours utilisateur (saisie, validation, affichage) ne sont pas encore rejoués sur les deux interfaces. Une recette de bout en bout, Swing contre React, est la prochaine étape de l'outil.
- L'équivalence est prouvée sur les règles qui ont une référence. Les autres sont comptées dans le reste à faire, jamais dans le taux.
- Les règles qui appellent un service distant sont isolées du réseau pendant la caractérisation, et comptées à part.
- Le couplage n'est pas défait : les types métier de ProjectLibre tirent encore 347 classes d'interface dans le back-end (la liste est dans `extraction.md`).
- L'API expose les règles telles qu'elles sont dans le code (une méthode = une règle), pas sous forme de services nommés d'après le métier.
- Le front-end React est générique (règles, scénarios) et ne reproduit pas les écrans d'origine.
- Le back-end exige Java 17 ou plus (Spring Boot 4). Les messages d'erreur du JDK ont pu changer depuis la version d'origine.
- Pour uniCenta, la première exécution a révélé des problèmes de démarrage : anciens Spring, logback et Jackson embarqués. Ils ont été corrigés de façon générale dans l'outil.

### État d'avancement

| Phase | Statut |
|---|---|
| 0. Cadrage | terminée : [docs/phase-0-cadrage.md](docs/phase-0-cadrage.md) |
| 1. Analyse et cartographie | terminée : [docs/phase-1-analyse-cartographie.md](docs/phase-1-analyse-cartographie.md) |
| 2. Caractérisation | terminée, périmètre réduit : [docs/phase-2-caracterisation.md](docs/phase-2-caracterisation.md) |
| 3. Extraction et génération | terminée : [docs/phase-3-extraction-generation.md](docs/phase-3-extraction-generation.md) |
| 4. Vérification | terminée : [docs/phase-4-verification.md](docs/phase-4-verification.md) |
| 5. Publication | [étude de cas](docs/etude-de-cas.md) rédigée |

Décisions d'architecture : [docs/decisions.md](docs/decisions.md).

### Qualité de l'outil

- `./gradlew check` : 206 tests ; la couverture minimale est imposée par le build (95 % des lignes, 90 % des branches).
- **Idempotence** : chaque étape écrit ses sorties et un manifeste dans `runs/<application>/<NN-étape>/`. Elle n'est pas rejouée si ses entrées n'ont pas changé.
- L'outil a été développé avec des agents Claude Code, pour 61,28 $ en équivalent API. Le détail est dans [scripts/dev-metrics/time.md](scripts/dev-metrics/time.md).

### Structure

```
tool/          code de l'outil (CLI et étapes du pipeline)
tool-tests/    tests de l'outil
corpus/        applications de validation, jamais modifiées, et leur configuration
runs/          sorties de l'outil par application
spikes/        prototype de faisabilité de la phase 0 (hors outil)
scripts/       métriques de développement
docs/          décisions d'architecture, fiches de phase, étude de cas
```

### Corpus

| Application | Rôle | Licence |
|---|---|---|
| [ProjectLibre](https://www.projectlibre.com) 1.9.8 | cas principal : gestion de projet, ordonnancement | CPAL 1.0 |
| [OpenRocket](https://openrocket.info) 24.12 | démonstration : simulation de fusées, calcul pur | GPL v3 |
| [uniCenta oPOS](https://unicenta.com) 5.0 | cas secondaire : point de vente, formulaires et SQL | GPL v3 |

`corpus/projectlibre` et `corpus/openrocket` sont des sous-modules git. La procédure pour obtenir uniCenta est dans la [fiche de cadrage](docs/phase-0-cadrage.md).

</details>

## Licence

L'outil est sous licence Apache 2.0 ([LICENSE](LICENSE)). Le code généré pour une application conserve la licence et l'attribution de celle-ci ([NOTICE.md](NOTICE.md)) : ProjectLibre sous CPAL 1.0, OpenRocket et uniCenta sous GPL v3.
