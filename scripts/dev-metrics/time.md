# Temps et coût de développement par phase

Ce que coûte la construction de l'outil par les agents Claude Code, relevé dans leurs transcriptions par `collect_tokens.py`. Le détail par agent est dans `tokens.json`. Ce sont des coûts en équivalent API ; les hypothèses sont dans `pricing.json`. Le temps calendrier va du début à la fin de la phase.

| Phase | Début (UTC) | Fin (UTC) | Calendrier | Jetons de sortie | Coût (USD) | Remarque |
|---|---|---|---|---:|---:|---|
| 0, premier énoncé | 2026-11-27 17:14 | 2026-11-27 17:42 | 28 min | 61 438 | 4,54 | migration manuelle de ProjectLibre ; énoncé remplacé. Les acquis (compilation, harnais de faisabilité, mesures) sont repris |
| 0. Cadrage de l'outil | 2026-11-27 17:42 | 2026-11-27 18:04 | 22 min | 129 460 | 7,10 | agent principal 5,20 $ ; agent de cadrage d'uniCenta 1,90 $, en parallèle |
