# Phase 3 — Extraction et génération

Établi le 2026-11-27. Critère de sortie de l'énoncé : le back-end Spring Boot et le front-end React sont générés sans intervention manuelle, se construisent, et exposent la logique extraite.

## Bilan

| Exigence | État |
|---|---|
| Étape 4 : extraction de la logique d'affaires, compilée sans le reste de l'application | ✅ `modernize extract` → `runs/<app>/04-extract/` |
| Étape 5 : back-end Spring Boot (API REST) autour de la logique extraite | ✅ `modernize generate` → `runs/<app>/05-generate/backend/` |
| Étape 5 : front-end React de base qui utilise l'API | ✅ `runs/<app>/05-generate/frontend/` |
| Attribution de la licence d'origine (logo, mention, lien) dans le code publié | ✅ en-têtes conservés, `GET /api/application`, en-tête et pied de page du front-end |
| Sans IA, sans intervention manuelle sur le code produit | ✅ |
| uniCenta sans code propre à l'application dans l'outil | ✅ sa particularité (Lombok) passe par sa configuration ; voir plus bas |

## Résultats

| | ProjectLibre | uniCenta oPOS |
|---|---:|---:|
| Fichiers Java de l'application | 1 024 | 617 |
| … extraits | 1 005 | 563 |
| … dont types métier (point de départ) | 658 | 358 |
| … dont types d'interface tirés par une dépendance | **347** | **205** |
| Fichiers de bibliothèques recopiées dans les sources, nécessaires | 462 | 1 |
| Ressources | 264 | 748 |
| Compile seul (`javac` du JDK de l'application) | oui | oui |
| Règles exposées par l'API | 1 230 | 602 |
| Durée extraction + génération | 60 s | 43 s |

## Méthode

1. **Extraction** ([D16](decisions.md)). Les classes qui ne sont pas du code d'interface sont le point de départ. La fermeture suit :
   - leurs références de types ;
   - les classes nommées dans les ressources texte et dans les chaînes du code, que l'application charge par réflexion. ProjectLibre en a besoin : sa configuration XML (`view.xml`) nomme des fabriques que Digester instancie.

   Les sources sont recopiées sans modification, puis compilées seules avec le JDK de l'application.
2. **Génération** ([D17](decisions.md)), par gabarits :
   - **back-end** :
     - Spring Boot 4.1 avec les bibliothèques d'origine dans `libs/` et le code extrait tel quel ;
     - `GET /api/application`, `GET /api/rules`, `POST /api/rules/{id}/invoke`, `GET/POST /api/scenarios/{nom}` ;
     - les règles s'exécutent par le même lanceur que la caractérisation ;
   - **front-end** : React 19 + Vite, avec une vue des règles par domaine (exécution d'une règle) et une vue des scénarios (envoi d'un fichier). En haut à gauche, le logo d'origine à côté du menu Fichier, avec un lien vers son site ; l'attribution et la licence en pied de page. Il se construit dans le back-end, qui le sert.
3. **Ce qui vient de la configuration** :
   - le nom du paquet généré ;
   - les dépendances à ajouter (`generation.dependencies`) et les bibliothèques à laisser de côté (`generation.excludeLibraries`).

   Pour uniCenta : Lombok 1.18.6 ne tourne pas sur le JDK 21 du back-end. La configuration remplace donc Lombok par sa version actuelle comme processeur d'annotations.

## Ce que montrent les chiffres

L'extraction prend presque tout le code (98 % des fichiers de ProjectLibre). La raison est que les types métier dépendent de **347 classes d'interface** (205 pour uniCenta) : listeners, modèles de tables, fabriques de vues. Sans IA, l'outil sort la logique dans un back-end qui marche et qui l'expose, mais il ne la sépare pas de ces dépendances. La liste de ces classes, dans `extraction.md`, est la dette de couplage. Le mode IA est fait pour la réduire, en restructurant les méthodes mêlées. C'est la limite principale du mode par défaut, et le cas d'étude la présente comme telle.

## Limites

- L'API expose les règles telles qu'elles sont dans le code : un identifiant d'inventaire et la signature de la méthode. Elle ne les présente pas comme des services nommés d'après le métier ; ce nommage revient au mode IA.
- Le front-end est générique (règles, scénarios) : il ne reproduit pas les écrans d'origine, ce que l'énoncé ne demande pas.
- Le back-end embarque les bibliothèques d'origine, avec leurs versions anciennes. Celles de framework et de journalisation que Spring Boot fournit sont remplacées (D17).
