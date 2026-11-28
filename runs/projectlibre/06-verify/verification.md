# Rapport d'équivalence — projectlibre

**Équivalence prouvée** : 1797 cas de référence sur 1797 reproduits (100,0 %), 3 scénarios sur 3.

## Construction et démarrage

| Étape | Résultat |
|---|---|
| front-end : npm install | réussie |
| front-end : npm run build | réussie |
| back-end : gradlew bootJar | réussie |
| démarrage du back-end | réussi |

## Scénarios

| Scénario | Entrée | Équivalent |
|---|---|---|
| recalculate | projectlibre/projectlibre_build/resources/samples/Commercial construction project plan.mpp | oui |
| recalculate | projectlibre/projectlibre_build/resources/samples/Microsoft Office Project 2003 deployment.mpp | oui |
| recalculate | projectlibre/projectlibre_build/resources/samples/New Product.mpp | oui |

## Front-end (de bout en bout)

| Vérification | Résultat |
|---|---|
| la page du front-end est servie | oui |
| le front-end appelle l'API des règles et des scénarios | oui |
| le front-end affiche l'attribution et le menu Fichier | oui |
| l'API donne la licence et l'attribution de l'application d'origine | oui |
| le logo d'attribution est servi | oui |

## Taux de conversion

**68,9 % des règles d'affaires converties automatiquement, avec preuve d'équivalence** (848 sur 1230).

| Règles | Nombre | Part | Ce qu'il reste à faire |
|---|---:|---:|---|
| converties et prouvées | 848 | 68,9 % | rien |
| à démêler de l'interface | 59 | 4,8 % | séparer la logique du code d'interface, puis la caractériser |
| extraites, sans référence | 323 | 26,3 % | écrire des cas ou des scénarios de référence, puis vérifier |
| dépendant d'un service distant | 0 | 0,0 % | remplacer le service par un double de test, puis caractériser |
| avec un écart | 0 | 0,0 % | analyser l'écart (voir plus haut) |

Pour finir la conversion avec nous : https://github.com/berkum/swing-modernizer#finir-la-conversion

## Méthode

- Le back-end généré est construit, démarré avec les options de la JVM de l'application, puis interrogé par HTTP.
- Chaque cas de référence est rejoué par `POST /api/rules/{id}/invoke`, dans l'ordre où il a été enregistré sur le code d'origine. Le résultat doit être identique au caractère près, une fois écrit de la même façon.
- Chaque scénario de référence est rejoué par `POST /api/scenarios/{nom}` avec son fichier d'entrée.
- Le front-end est construit dans le back-end, qui le sert. On vérifie qu'il appelle l'API et porte l'attribution.
