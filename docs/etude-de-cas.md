# Étude de cas — sortir la logique d'affaires de deux applications Swing, sans IA

Établie le 2026-11-28. Tous les chiffres viennent des rapports produits par l'outil, dans `runs/`, et des transcriptions de développement, dans `scripts/dev-metrics/`.

## La question

Peut-on prendre une application Java Swing de bureau, en extraire automatiquement la logique d'affaires vers un back-end Spring Boot avec un front-end React, et **prouver** que le comportement est conservé ? Et quelle part peut-on en faire sans modèle d'IA ?

L'outil, `modernize`, a été écrit pour une application principale et vérifié sur une seconde sans code propre à celle-ci :
- **ProjectLibre**, un logiciel de gestion de projet (CPAL-1.0) : environ 1 000 fichiers Java, avec ordonnancement, chemin critique, calendriers, ressources et coûts ;
- **uniCenta oPOS**, un logiciel de point de vente (GPL-3.0), écrit pour le JDK 11 : environ 600 fichiers Java.

## Le pipeline

| Étape | Ce qu'elle produit | ProjectLibre | uniCenta |
|---|---|---:|---:|
| 1. `analyze` | faits sur chaque méthode : interface, décisions, calculs, SQL, fichiers | 20 s | 24 s |
| 2. `map` | inventaire des règles d'affaires et de leur enchevêtrement avec l'interface | 1 s | 1 s |
| 3. `characterize` | cas de référence exécutés sur le code d'origine, scénarios, couverture | 47 s | 11 s |
| 4. `extract` | la logique d'affaires et ce dont elle a besoin, compilée seule | 55 s | 40 s |
| 5. `generate` | back-end Spring Boot 4.1 et front-end React 19 | 4 s | 3 s |
| 6. `verify` | construction, démarrage, rejeu de chaque référence par HTTP | 66 s | 21 s |
| **Total** | | **≈ 5 min** | **≈ 2 min** |

Sans IA, le résultat est le même à chaque exécution, ne coûte rien et ne quitte pas la machine.

## Les résultats

| | ProjectLibre | uniCenta oPOS |
|---|---:|---:|
| Règles d'affaires inventoriées | 1 230 | 602 |
| … mêlées à l'interface | 6,7 % | 22,8 % |
| Précision du classement, sur un échantillon relu à la main | 89 % | 97 % |
| Règles couvertes par une référence | 68,9 % | 20,4 % |
| Fichiers extraits, dont types d'interface encore tirés | 1 005, dont 347 | 563, dont 205 |
| Back-end et front-end construits et démarrés | oui | oui |
| **Références reproduites par le back-end généré** | **1 797 / 1 797 (100 %), 3 / 3 scénarios** | **324 / 329 (98,5 %)** |
| Appels à un modèle, coût d'exécution | 0, 0 $ | 0, 0 $ |

Pour ProjectLibre, les trois scénarios ouvrent chacun un projet exemple `.mpp`, recalculent l'échéancier et comparent toutes les dates, durées, marges, chemins critiques et coûts. Le back-end généré les reproduit à l'identique.

## Ce qui a marché

- **La preuve d'équivalence est stricte et automatique.** Aucune tolérance : chaque résultat doit être identique au caractère près. Le premier rejeu en a trouvé 99,6 %, et chaque écart venait de l'outil : état statique, classes chargées par réflexion, informations de débogage, chargeur de classes. Les corrections sont générales, et la dernière exécution donne 100 %.
- **L'outil est générique.** Pour uniCenta, la configuration suffit (Lombok en est le seul élément propre). Les problèmes de démarrage qu'uniCenta a révélés ont été corrigés de façon générale : vieilles versions de Spring et de logback dans ses bibliothèques, SLF4J embarqué dans une autre, JDK 11.
- **Déterministe d'abord.** Analyse, inventaire, extraction, génération et vérification tournent sans IA, en quelques minutes.

## Ce qui n'a pas marché, ou pas complètement

- **Le couplage n'est pas défait.** Les types métier dépendent de centaines de classes d'interface : listeners, modèles de tables, fabriques de vues. L'extraction les emporte donc et prend 98 % des fichiers de ProjectLibre. Le back-end fonctionne et expose les règles, mais le code métier n'est pas encore séparé de ces dépendances. `extraction.md` les liste : c'est la dette de couplage. C'est la principale limite du mode sans IA.
- **La couverture est partielle.** 31 % des règles de ProjectLibre n'ont pas de référence : souvent des classes qui ne se construisent pas sans paramètre et que les scénarios n'empruntent pas. Elles ne sont pas vérifiées. Pour uniCenta, sans scénario et avec beaucoup d'accès aux données, la couverture n'est que de 20 %.
- **uniCenta s'arrête à 98,5 %.** Spring Boot 4 exige Java 17 ou plus. Les messages de quatre exceptions du JDK ont changé depuis Java 11, et une règle lit le classpath comme un répertoire. L'outil montre ces écarts au lieu de les masquer.
- **L'API expose le code tel qu'il est** : une règle est une méthode, avec un identifiant d'inventaire. Ce ne sont pas des services nommés d'après le métier.

## Le mode IA

L'outil sait **estimer** puis **plafonner** l'usage d'un modèle :
- `modernize estimate` compte les jetons et le coût sans rien dépenser ;
- `modernize approve` fixe un budget ;
- une étape assistée refuse de démarrer sans estimation approuvée, et s'arrête au plafond.

Pour la cartographie assistée, première étape estimable, l'estimation donne environ 1,1 M de jetons et **7,91 $** pour ProjectLibre, 0,6 M de jetons et 4,34 $ pour uniCenta. L'heuristique n'est pas encore calibrée.

**État réel** : l'infrastructure IA est en place et testée : passerelle Anthropic, comptage, budget, estimation, approbation. En revanche, aucune étape n'exploite encore le modèle. Le démêlage des méthodes mêlées, le nommage des services et la description des règles restent à écrire. Tous les résultats ci-dessus sont ceux du mode par défaut.

## Ce qu'a coûté la construction de l'outil

L'outil a été développé par des agents Claude Code, du cadrage à la vérification :

| | |
|---|---:|
| Temps calendrier | environ 7 h 40, dont de longues attentes de décision |
| Jetons de sortie | 697 554 |
| Coût en équivalent API | **61,28 $** |
| Tests de l'outil | 201 ; couverture 95,4 % des lignes, 90,0 % des branches |

Le détail par phase est dans [`scripts/dev-metrics/time.md`](../scripts/dev-metrics/time.md).

## Reproduire

```bash
./gradlew check :tool:installDist
modernize analyze corpus/projectlibre.modernize.yaml
modernize map corpus/projectlibre.modernize.yaml
modernize characterize corpus/projectlibre.modernize.yaml
modernize extract corpus/projectlibre.modernize.yaml
modernize generate corpus/projectlibre.modernize.yaml
modernize verify corpus/projectlibre.modernize.yaml     # → runs/projectlibre/06-verify/verification.md
modernize metrics corpus/projectlibre.modernize.yaml
```

Le code généré conserve la licence et l'attribution de l'application d'origine. L'outil est sous licence Apache 2.0.
