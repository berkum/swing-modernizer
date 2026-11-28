# Temps et coût de développement par phase

Ce que coûte la construction de l'outil par les agents Claude Code, relevé dans leurs transcriptions par `collect_tokens.py`.
- Le détail par agent est dans `tokens.json`.
- Ce sont des coûts en équivalent API ; les hypothèses sont dans `pricing.json`.
- Le temps calendrier va du début à la fin de la phase et inclut les attentes de réponse du responsable.

| Phase | Début (UTC) | Fin (UTC) | Calendrier | Jetons de sortie | Coût (USD) | Remarque |
|---|---|---|---|---:|---:|---|
| 0, premier énoncé | 2026-11-27 17:14 | 17:42 | 28 min | 61 438 | 4,54 | migration manuelle de ProjectLibre ; énoncé remplacé. Les acquis (compilation, harnais de faisabilité, mesures) sont repris |
| 0. Cadrage de l'outil | 17:42 | 18:04 | 22 min | 129 460 | 7,10 | agent principal 5,20 $ ; agent de cadrage d'uniCenta 1,90 $, en parallèle |
| 0, décision sur le mode sans IA | 18:04 | 20:53 | 2 h 49 | 38 546 | 5,63 | surtout des attentes de réponse ; implémentation de l'option « déterministe par défaut » |
| 1. Analyse et cartographie | 20:53 | 21:39 | 46 min | 192 056 | 13,17 | Spoon, cartographie, cinq tours de relecture d'échantillons, 135 tests |
| 2. Caractérisation | 21:54 | 22:19 | 25 min | 101 644 | 7,49 | lanceur isolé, JaCoCo, scénarios ProjectLibre |
| 3–4. Extraction, génération, vérification | 22:19 | 2026-11-28 00:53 | 2 h 34 | 174 410 | 23,35 | inclut environ 1 h 10 d'une vérification bloquée (rejeu sur un serveur gardé ouvert), puis les corrections génériques sur uniCenta |
| **Total** | | | | **697 554** | **61,28** | |
