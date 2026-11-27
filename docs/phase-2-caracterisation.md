# Phase 2 — Caractérisation

Établi le 2026-11-27. Critère de sortie de l'énoncé : pour ProjectLibre, chaque règle prioritaire est couverte par au moins un cas de référence généré, et le taux de couverture est mesuré.

## Bilan

| Exigence | État |
|---|---|
| Étape 3 : harnais qui exécute la logique d'origine sans interface, sorties de référence | ✅ `modernize characterize` → `runs/<app>/03-characterize/` |
| Taux de couverture des règles mesuré et publié | ✅ par JaCoCo, règle par règle et par domaine |
| Chaque règle prioritaire de ProjectLibre couverte | ⚠️ **419 sur 636 (65,9 %)** ; périmètre réduit, voir plus bas |
| Sans IA, sans intervention manuelle sur le code produit | ✅ |
| Fonctionne sur uniCenta (JDK 11) sans modification du code de l'outil | ✅ |
| Tests de l'outil | ✅ 167 tests ; couverture 95,8 % des lignes, 90,8 % des branches |

## Résultats

| | ProjectLibre | uniCenta oPOS |
|---|---:|---:|
| Cas générés | 1 805 | 351 |
| … gardés comme référence | 1 797 | 329 |
| … instables, donc écartés (heure, aléa, identité) | 1 | 22 |
| … non exécutables (plantage, délai, initialisation) | 7 | 0 |
| Scénarios joués, tous stables | 3 (recalcul des 3 projets exemples) | 0 |
| Règles couvertes | **848 / 1 230 (68,9 %)** | 123 / 602 (20,4 %) |
| Règles des domaines prioritaires couvertes | **419 / 636 (65,9 %)** | 38 / 208 (18,3 %) |
| Durée | 47 s | 10 s |

Couverture par domaine prioritaire de ProjectLibre :

| Domaine | Règles | Couvertes | Taux |
|---|---:|---:|---:|
| coûts | 19 | 19 | 100 % |
| calendriers | 64 | 58 | 90,6 % |
| chemin critique | 52 | 39 | 75,0 % |
| dépendances | 27 | 17 | 63,0 % |
| ordonnancement | 229 | 139 | 60,7 % |
| ressources | 245 | 147 | 60,0 % |

Les deux exécutions complètes du pipeline donnent des chiffres et des fichiers identiques.

## Méthode

1. **Cas générés**. Ils visent les règles exécutables seules :
   - méthode statique, ou classe qui se construit sans paramètre ;
   - paramètres de types simples, ou objets de l'application constructibles ;
   - aucun accès aux données ni à l'interface.

   Chaque paramètre reçoit des valeurs prises dans un jeu fixe qui inclut des valeurs limites (0, −1, 100, une heure, un jour, chaîne vide, `null`…). Chaque valeur apparaît au moins une fois, avec au plus 12 cas par méthode.
2. **Exécution isolée**. Les cas tournent sur le code compilé d'origine, dans une JVM séparée de l'outil :
   - le JDK, le classpath et les options viennent de la configuration (JDK 11 pour uniCenta) ;
   - la JVM a un répertoire personnel à part, pour que l'application n'écrive pas dans le profil de l'utilisateur ;
   - un cas qui appelle `System.exit`, plante ou dépasse son délai est noté, et le lancement reprend au cas suivant.
3. **Référence**. Chaque cas est exécuté deux fois, dans deux JVM neuves. Un résultat comprend la valeur rendue ou l'exception, plus l'état de l'objet et des arguments après l'appel. Seuls les résultats identiques aux deux exécutions sont gardés.
4. **Scénarios**. Un pilote propre à l'application joue un cas d'usage complet. Le pilote fait partie de la configuration, pas de l'outil. Pour ProjectLibre, il ouvre un fichier `.mpp`, recalcule l'échéancier et écrit en JSON les dates, durées, marges, chemin critique, coûts et charges. C'est le harnais de faisabilité de la phase 0, devenu `corpus/drivers/projectlibre`.
5. **Couverture**. L'agent JaCoCo accompagne chaque exécution. Une règle est couverte si sa méthode a été exécutée pendant un cas de référence ou un scénario stable.

## Pourquoi le critère n'est pas atteint à 100 %, et ce que cela implique

Sur les 217 règles prioritaires non couvertes de ProjectLibre :
- **183** appartiennent à des classes qui ne se construisent pas sans paramètre (`Assignment`, `Project`, `Task`, `PersonalContour`…). Elles ne s'exécutent que dans un scénario, et les trois projets exemples n'empruntent pas tous leurs chemins (nivellement, fractionnement, contours personnalisés) ;
- **33** sont dans des classes d'interface ;
- **1** prend un paramètre que le générateur ne sait pas construire.

L'énoncé prévoit, si une phase déborde, de réduire le périmètre plutôt que de repousser la publication. La suite le réduit donc ainsi :
- les phases 3 et 4 portent sur l'ensemble du code extrait ;
- la vérification d'équivalence porte sur les **1 797 cas et 3 scénarios de référence** ;
- les règles non couvertes sont listées dans `characterization.json`, avec leur raison, comme dette de caractérisation.

Deux voies pour la résorber :
- écrire d'autres scénarios dans la configuration, par exemple des projets exemples qui exercent le nivellement ;
- activer l'assistance IA, à qui l'énoncé confie la proposition de cas.

## Limites

- Les cas générés partent d'objets construits sans paramètre : ils figent le comportement sur ces états simples, pas sur des états métier riches. Les scénarios complètent sur des états réels.
- Les règles qui accèdent aux données (JDBC, SQL, fichiers) ne sont couvertes que par des scénarios. C'est pourquoi uniCenta, sans scénario, est peu couvert.
- Les classes de l'application chargées dans la JVM isolée exécutent leurs initialiseurs statiques. C'est voulu, et c'est pour cela que l'exécution n'a jamais lieu dans l'outil.
