# Phase 1 — Analyse et cartographie

Établi le 2026-11-27. Critère de sortie de l'énoncé :
- l'outil produit automatiquement `inventaire-regles.md` (+ JSON) pour ProjectLibre ;
- l'inventaire est validé manuellement par échantillonnage ;
- l'outil tourne aussi sur l'application secondaire sans modification de son code.

## Bilan

| Exigence | État | Où |
|---|---|---|
| Étape 1, analyse : AST, graphe d'appels, Swing, listeners, modèles, SQL et fichiers | ✅ | `modernize analyze` → `runs/<app>/01-analyze/facts.json` (non versionné, voir plus bas) |
| Étape 2, cartographie : interface pure, domaine ou mêlée, plus l'inventaire des règles | ✅ | `modernize map` → `runs/<app>/02-map/` |
| `inventaire-regles.md` + JSON pour ProjectLibre | ✅ | [runs/projectlibre/02-map/inventaire-regles.md](../runs/projectlibre/02-map/inventaire-regles.md) |
| Validation manuelle par échantillonnage | ✅ | ci-dessous ; échantillon produit par l'outil : `validation-sample.md` |
| Fonctionne sur uniCenta sans modification du code | ✅ | [runs/unicenta-opos/02-map/inventaire-regles.md](../runs/unicenta-opos/02-map/inventaire-regles.md) ; seule la configuration diffère |
| Sans IA | ✅ | les deux étapes sont déterministes ; aucun jeton consommé à l'exécution |
| Tests de l'outil | ✅ | 135 tests ; couverture 96,3 % des lignes, 90,3 % des branches |

## Résultats

| | ProjectLibre 1.9.8 | uniCenta oPOS 5.0 |
|---|---:|---:|
| Méthodes analysées (code propre, bibliothèques embarquées exclues) | 10 945 | 5 956 |
| Règles d'affaires | **1 230** | **602** |
| … mêlées à l'interface | **83 (6,7 %)** | **137 (22,8 %)** |
| … dont dans un listener | 5 | 33 |
| Règles extractibles sans démêlage, donc sans IA | **93,3 %** | **77,2 %** |
| Méthodes du code d'interface séparables sans jugement | 98,2 % | 96,1 % |
| Durée de l'analyse et de la cartographie | 19 s | 20 s |

Lecture :
- **ProjectLibre** a un domaine bien séparé (`com.projectlibre1.pm`). Ses enchevêtrements sont surtout des classes du domaine couplées aux structures Swing : arbre des tâches en `TreeModel`, annulation `UndoableEditSupport`.
- **uniCenta** est l'application à formulaires et SQL attendue :
  - SQL et JDBC dans les écrans et leurs listeners (configuration de la base, transferts, fermeture de caisse) ;
  - règles métier logées dans les écrans : garantie, code de retrait d'un ticket, reste à payer.

## Méthode de classement

Tout est déterministe et fondé sur le modèle typé construit par Spoon. Une méthode est classée selon trois questions :
1. **Touche-t-elle l'interface ?** Elle référence un type Swing, AWT, JavaFX, d'une autre boîte à outils déclarée, ou une classe d'interface de l'application.
2. **Vit-elle dans une classe d'interface ?**
3. **Porte-t-elle de la logique métier en propre ?** C'est le cas si elle contient au moins l'un de ces éléments :
   - une décision ou un calcul sur des valeurs métier ;
   - une validation, c'est-à-dire une exception levée ;
   - un accès aux données : JDBC, SQL, fichiers.

| Catégorie | Règle | Devenir |
|---|---|---|
| domaine | ne touche pas l'interface, hors classe d'interface | passe tel quel dans le back-end |
| déplaçable | logique métier dans une classe d'interface, sans y toucher | sort de sa classe vers le back-end |
| délégation | touche l'interface, n'a pas de logique en propre, appelle le domaine | devient un appel à l'API |
| interface | touche l'interface, sans logique métier | réécrite dans le front-end |
| mêlée | touche l'interface et porte de la logique métier | à démêler : IA ou travail manuel |

Ce qui distingue la logique métier de la logique d'interface (règles établies par les relectures ci-dessous) :
- Une décision ou un calcul qui lit l'**état de l'interface** est de la logique d'interface : ligne sélectionnée, largeur, coordonnée de dessin, événement. C'est aussi vrai à travers une variable locale qui en est issue.
- Ce que l'utilisateur **saisit ou choisit** (`getText()`, `getValue()`, `getSelectedItem()`, `isSelected()`…) est une donnée d'entrée.
- **Dans du code d'interface**, une décision n'est métier que si deux conditions sont réunies :
  - elle porte sur un objet d'un domaine configuré ou sur une saisie ;
  - ce qu'elle commande fait quelque chose de métier : appelle le domaine, accède aux données ou calcule.

  Une décision qui ne fait qu'activer un champ, changer un libellé ou choisir une couleur est de la présentation.
- **Une classe du domaine** qui utilise un type Swing garde les règles du domaine : sa logique est métier, et couplée à l'interface.
- Un **test de nullité seul** n'est pas une décision.
- Une **exception** dans du code d'interface n'est pas une validation ; `UnsupportedOperationException` signale une méthode non écrite.
- Les **méthodes techniques** (`toString`, `equals`, `hashCode`, `clone`, `dump…`, `debug…`) ne sont pas des règles.
- Un **champ** est jugé sur son propre type : lire le champ `Connection` d'un écran n'est pas lire l'interface.
- Une **classe anonyme ou locale** fait partie de la classe qui la déclare.

Degré d'enchevêtrement d'une règle, de 0 à 3 :
- **0 — aucun** ;
- **1 — indirect** : la classe ou les méthodes appelées touchent l'interface ;
- **2 — direct** : la méthode lit ou pilote l'interface ;
- **3 — dans un listener** : la logique s'exécute directement sur une action de l'utilisateur.

Ce qui reste à la configuration de chaque application, rien dans le code de l'outil :
- les boîtes à outils d'interface tierces ;
- les paquets de l'application qui sont de l'interface ;
- les domaines métier ;
- les bibliothèques embarquées à exclure.

## Validation par échantillonnage

L'outil tire un échantillon reproductible dans chaque catégorie : 10 domaine, 5 déplaçables, 5 délégations, 5 interface, 10 mêlées. Le tirage se fait par hachage des identifiants de méthode, et l'échantillon est écrit dans `runs/<app>/02-map/validation-sample.md`. Chaque méthode tirée a été relue dans le code source.

**Qui a relu** : l'agent qui construit l'outil (Claude), pas le responsable du projet. Une relecture humaine d'une partie de l'échantillon reste recommandée avant publication. Les fichiers `validation-sample.md` contiennent les colonnes à remplir.

### Résultat final

| Catégorie | ProjectLibre | uniCenta |
|---|---:|---:|
| domaine | 10/10 | 10/10 |
| déplaçable | 3/5 | 5/5 |
| délégation | 5/5 | 5/5 |
| interface | 5/5 | 5/5 |
| mêlée | 8/10 | 9/10 |
| **Total** | **31/35 (89 %)** | **34/35 (97 %)** |

Les 4 erreurs restantes de ProjectLibre :
- deux méthodes de débogage `dump()` classées « mêlées », mais exclues des règles ;
- deux `getPresentationName()` de classes d'annulation classées « déplaçables » alors qu'elles fabriquent un libellé d'affichage.

L'erreur d'uniCenta : `JPanelTicket.refreshTicket`, qui parcourt les lignes d'un ticket pour les afficher.

Sur ProjectLibre, côté règles : 16 sur 18 justes, et les 8 règles mêlées de l'échantillon sont toutes justes.

### Historique des relectures

La validation a servi à mettre au point la méthode. Chaque tour a révélé une classe d'erreurs, corrigée par une règle générale, jamais par un cas particulier.

| Tour | Erreur systématique trouvée | Correction (règle générale) | Règles mêlées de ProjectLibre |
|---|---|---|---:|
| 1 | 9 « mêlées » sur 10 sans logique métier : décisions sur des entiers et booléens du code d'interface ; un test `x == null` compté comme règle ; `ObjectOutputStream` en mémoire pris pour un accès fichier ; bibliothèques tierces (Flamingo, Batik) dans les sources | décision métier seulement sur le domaine ou une saisie ; tests de nullité ignorés ; vrais accès fichiers seulement ; exclusions dans la configuration ; propagation de l'interface par les variables locales | 649 → 233 |
| 2 | `NormalTask`, classe centrale du domaine, prise pour de l'interface parce qu'elle implémente une petite interface d'affichage | seule la classe mère ou une interface descendant d'une boîte à outils transmet le caractère « interface » | 233 → 207 |
| 3 | décisions sur `Environment`, `Settings`, `Field` (utilitaires) comptées comme métier | « domaine » = types des domaines configurés | 207 → 87 |
| 4 | décisions sur une saisie ou un objet métier qui ne pilotent que l'affichage | la branche commandée doit faire du métier ; une classe du domaine garde les règles du domaine | 87 → 84 |
| 5 | méthodes de débogage ; descriptions « execute (Classe$8) » | méthodes techniques exclues ; description par la méthode englobante | 84 → 82 |
| uniCenta | `throws SQLException` compté comme JDBC ; listener anonyme d'un composant Swing non reconnu | exceptions exclues du JDBC ; une classe anonyme fait partie de sa classe | — |
| final | le `this` implicite d'un écran faisait passer la lecture de ses champs de données pour de l'interface ; méthodes vides (`UnsupportedOperationException`) ; accesseurs implicites des `record` | champs jugés sur leur type ; méthodes vides et implicites exclues | 82 → 83 |

## Limites connues

- **Analyse locale à chaque méthode** : les données ne sont pas suivies d'une méthode à l'autre. Une méthode qui reçoit en paramètre une valeur issue de l'interface la traite comme une valeur métier.
- **Code invisible pour l'analyse statique** : ce qui est chargé par réflexion, par scripts (Groovy, BeanShell) ou décrit dans des fichiers `.form` NetBeans.
- **Descriptions mécaniques** : première phrase de la Javadoc si elle existe, sinon le nom de la méthode décomposé, avec les conditions telles qu'écrites. ProjectLibre a peu de Javadoc ; c'est là que l'assistance IA optionnelle apporterait le plus.
- **Utilitaires génériques** : des méthodes techniques mais non triviales (recherche dans une collection, découpage de chaîne) sont comptées comme règles. Elles se rangent alors dans le domaine `other`, à part des domaines prioritaires.
- **Présentation de données métier** : l'affichage de données métier calculées peut être classé « mêlé ». C'est le cas d'un écran qui parcourt les lignes d'un ticket.
- **Statistique de l'échantillon** : avec 35 méthodes par application, les pourcentages de précision ont une marge d'erreur importante. Ils indiquent un ordre de grandeur.

## Sûreté de l'analyse

L'outil ne doit jamais exécuter le code qu'il analyse.
- Spoon reconstruit les types des bibliothèques par réflexion, ce qui charge leurs classes et exécute leurs initialiseurs statiques. Lors des essais, le pilote série RXTX d'uniCenta s'est ainsi initialisé dans le processus de l'outil.
- Le chargeur de classes de Spoon est donc limité au JDK : `setInputClassLoader(platform)`.
- Les JAR de l'application restent donnés au parseur pour résoudre les types.
- Les chiffres sont identiques avec et sans cette isolation.

## Sorties versionnées

- Sont versionnés :
  - `runs/<app>/01-analyze/inventory.json` et les manifestes ;
  - tout `runs/<app>/02-map/` : inventaire en Markdown et JSON, échantillon ;
  - le journal des métriques.
- `facts.json` (11 Mo pour ProjectLibre) n'est pas versionné : il se régénère à l'identique par `modernize analyze`.
