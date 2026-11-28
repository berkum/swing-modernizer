# Phase 4 — Vérification d'équivalence

Établi le 2026-11-27. Critère de sortie de l'énoncé : pour ProjectLibre, le back-end généré reproduit 100 % des sorties de référence ; le pipeline fonctionne sur l'application secondaire sans modification du code de l'outil.

## Bilan

| Exigence | État |
|---|---|
| Étape 6 : rapport d'équivalence | ✅ `modernize verify` → `runs/<app>/06-verify/verification.md` |
| ProjectLibre : 100 % des références reproduites | ✅ **1 797 / 1 797 cas, 3 / 3 scénarios** |
| Front-end vérifié de bout en bout | ✅ servi par le back-end ; il appelle l'API et porte l'attribution et le logo |
| Pipeline complet sans intervention manuelle | ✅ `analyze` → `verify`, environ 5 minutes pour ProjectLibre |
| Application secondaire (uniCenta) | ⚠️ **324 / 329 cas (98,5 %)** ; les 5 écarts viennent du JDK et du classpath, pas du code métier ; voir plus bas |

## Résultats

| | ProjectLibre | uniCenta oPOS |
|---|---:|---:|
| Construction du front-end (npm) et du back-end (Gradle) | réussie | réussie |
| Démarrage du back-end | réussi | réussi |
| Cas de référence rejoués par l'API | 1 797 | 329 |
| … identiques au caractère près | **1 797 (100 %)** | 324 (98,5 %) |
| Scénarios rejoués, équivalents | 3 / 3 | — (aucun scénario) |
| Vérifications de bout en bout du front-end | 5 / 5 | 4 / 4 (pas de logo configuré) |
| Durée de l'étape | 66 s | 21 s |

## Méthode

Voir [D18](decisions.md).
1. Le front-end est construit dans le back-end, puis le back-end est construit (`gradlew bootJar`) et démarré par `java @jvm.options`.
2. Chaque cas de référence est envoyé à `POST /api/rules/{id}/invoke`, dans l'ordre où il a été enregistré sur le code d'origine. Le serveur est redémarré là où la JVM d'origine s'était arrêtée, après un délai dépassé ou un plantage. Le code d'origine garde de l'état statique d'un cas à l'autre : le rejeu doit partir du même état.
3. Chaque scénario est envoyé à `POST /api/scenarios/{nom}` avec son fichier d'entrée, sur un serveur neuf.
4. Les résultats sont comparés au caractère près, une fois réécrits de la même façon. Aucune tolérance n'est appliquée.
5. La page servie, le script du front-end, `GET /api/application` et le logo sont contrôlés.

## Les écarts trouvés en chemin, et leur correction

Le premier rejeu sur ProjectLibre a reproduit 99,6 % des références. Chaque écart avait une cause **dans l'outil**, corrigée de façon générique :

| Écart | Cause | Correction |
|---|---|---|
| Une règle tourne jusqu'au délai au lieu de lever une exception | les cas suivant un délai dépassé avaient tourné dans une JVM neuve, et le rejeu sur un seul serveur gardait l'état | redémarrage aux mêmes points (`restarts.json`) |
| Des catégories du dictionnaire de configuration manquent | une classe nommée seulement dans `view.xml` n'était pas extraite | la fermeture suit les noms de classes des ressources et des chaînes (D16) |
| Le chargeur de classes rendu diffère | il dépend du lancement (JAR simple ou Spring Boot) | les objets de l'environnement sont écrits par leur nature (D17) |
| Les messages de `NullPointerException` nomment `list` au lieu de `<parameter1>` | le back-end était compilé avec les noms de variables, pas l'original | compilation avec les mêmes informations de débogage que les classes d'origine (D17) |

Ces corrections n'ont rien de propre à ProjectLibre. Sur uniCenta, la vérification a d'abord buté sur trois problèmes, tous traités de façon générique (D17) :
- d'anciennes versions de Spring, logback et Jackson, embarquées par l'application, empêchaient le back-end de démarrer ;
- une bibliothèque (WebLaF) embarque sa propre copie de SLF4J ;
- l'absence de détail dans les messages de `NullPointerException` sous JDK 11.

**Réserve sur le critère « sans modification du code de l'outil »** : la première exécution sur uniCenta a révélé ces trois problèmes, et l'outil a été corrigé. Les corrections sont générales et couvertes par des tests. Aucune ne cite uniCenta. Le seul élément propre à uniCenta est dans sa configuration (Lombok).

## Les 5 écarts restants sur uniCenta

| Cas | Écart | Cause |
|---|---|---|
| `devices-0005#2`, `devices-0006#2`, `devices-0007#2`, `devices-0008#2` | texte d'une `StringIndexOutOfBoundsException` : `String index out of range: -1` contre `Range [2, 1) out of bounds for length 1` | le message est écrit par le JDK, et il a changé entre JDK 11 (l'original) et JDK 21 (le back-end). Spring Boot 4 exige Java 17 ou plus, et aucune option ne rétablit l'ancien texte |
| `other-0151#1` | la liste des fichiers de classes d'un paquet est vide | la règle lit le classpath comme un répertoire ; dans un JAR Spring Boot, il n'en est plus un |

Le type des exceptions et toutes les valeurs calculées concordent. L'outil ne masque pas ces écarts. L'étape échoue et les montre, et c'est à l'utilisateur d'en juger. Pour les éviter, il faudrait un back-end compatible Java 11 : Spring Boot 2.7, une version qui n'est plus maintenue.

## Limites

- L'équivalence est prouvée **sur les références obtenues en phase 2** : 68,9 % des règles de ProjectLibre, plus les trois scénarios. Les règles non couvertes ne sont pas vérifiées ; elles sont listées comme dette de caractérisation.
- Le rejeu passe par le même lanceur que l'enregistrement. Il vérifie donc le code métier extrait et son environnement d'exécution (bibliothèques, JVM, empaquetage), pas une réécriture du code : en mode par défaut, il n'y en a pas.
