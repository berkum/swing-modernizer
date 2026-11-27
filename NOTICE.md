# Notice

## L'outil

Le code de l'outil (`tool/`, `tool-tests/`, `spikes/`, `scripts/`, `docs/`) est distribué sous la **licence Apache 2.0** ([LICENSE](LICENSE)).

Copyright 2026 berkum (https://github.com/berkum). Le code est généré par des agents IA (Claude Code) sous la direction du responsable du projet.

L'outil ne contient aucun code des applications du corpus.

## Le corpus

Les applications de validation, dans `corpus/`, gardent leur propre licence et ne sont jamais modifiées :

| Application | Emplacement | Licence |
|---|---|---|
| ProjectLibre Desktop 1.9.8 | `corpus/projectlibre` (sous-module, commit `0530be2`) | CPAL 1.0 |
| uniCenta oPOS | `corpus/unicenta-opos` | GPL v3 |

## Les sorties de l'outil

Ce que l'outil produit à partir d'une application (inventaire, tests, back-end, front-end, rapports, dans `runs/<application>/`) dérive de son code. Ces sorties sont donc distribuées sous **la licence de l'application d'origine** et portent ses mentions d'attribution. La configuration de chaque application déclare sa licence et ses mentions, et l'outil les recopie dans ce qu'il génère.

### ProjectLibre (CPAL 1.0, Exhibit B)

- Attribution Copyright Notice : Copyright © 2012-2025, ProjectLibre, Inc.
- Attribution Phrase : ProjectLibre, open source project management software.
- Attribution URL : http://www.projectlibre.com
- Graphic Image : `projectlibre-logo.png`, fourni dans le code couvert ; alternatives sur http://www.projectlibre.com/logo
- Chaque écran de l'interface générée affiche le logo ProjectLibre :
  - d'au moins 144 × 31 pixels ;
  - en haut à gauche, aligné sur la barre de menus, à côté du menu Fichier ;
  - avec un lien vers http://www.projectlibre.com.
