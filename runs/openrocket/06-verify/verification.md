# Rapport d'équivalence — openrocket

**Équivalence prouvée** : 2120 cas de référence sur 2120 reproduits (100,0 %), 15 scénarios sur 15.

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
| simulate | openrocket/core/src/main/resources/datafiles/examples/A simple model rocket.ork | oui |
| simulate | openrocket/core/src/main/resources/datafiles/examples/Airstart timing.ork | oui |
| simulate | openrocket/core/src/main/resources/datafiles/examples/ARC payload rocket.ork | oui |
| simulate | openrocket/core/src/main/resources/datafiles/examples/Base drag hack (short-wide).ork | oui |
| simulate | openrocket/core/src/main/resources/datafiles/examples/Chute release.ork | oui |
| simulate | openrocket/core/src/main/resources/datafiles/examples/Clustered motors.ork | oui |
| simulate | openrocket/core/src/main/resources/datafiles/examples/Dual parachute deployment.ork | oui |
| simulate | openrocket/core/src/main/resources/datafiles/examples/Parallel booster staging.ork | oui |
| simulate | openrocket/core/src/main/resources/datafiles/examples/Pods--airframes and winglets.ork | oui |
| simulate | openrocket/core/src/main/resources/datafiles/examples/Pods--powered with recovery deployment.ork | oui |
| simulate | openrocket/core/src/main/resources/datafiles/examples/Simulation extensions.ork | oui |
| simulate | openrocket/core/src/main/resources/datafiles/examples/Simulation scripting.ork | oui |
| simulate | openrocket/core/src/main/resources/datafiles/examples/Three stage low power rocket.ork | oui |
| simulate | openrocket/core/src/main/resources/datafiles/examples/Tube fin rocket.ork | oui |
| simulate | openrocket/core/src/main/resources/datafiles/examples/Two stage high power rocket.ork | oui |

## Front-end (de bout en bout)

| Vérification | Résultat |
|---|---|
| la page du front-end est servie | oui |
| le front-end appelle l'API des règles et des scénarios | oui |
| le front-end affiche l'attribution et le menu Fichier | oui |
| l'API donne la licence et l'attribution de l'application d'origine | oui |

## Taux de conversion

**64,5 % des règles d'affaires converties automatiquement, avec preuve d'équivalence** (1346 sur 2088).

| Règles | Nombre | Part | Ce qu'il reste à faire |
|---|---:|---:|---|
| converties et prouvées | 1346 | 64,5 % | rien |
| à démêler de l'interface | 154 | 7,4 % | séparer la logique du code d'interface, puis la caractériser |
| extraites, sans référence | 583 | 27,9 % | écrire des cas ou des scénarios de référence, puis vérifier |
| dépendant d'un service distant | 5 | 0,2 % | remplacer le service par un double de test, puis caractériser |
| avec un écart | 0 | 0,0 % | analyser l'écart (voir plus haut) |

Pour finir la conversion avec nous : https://github.com/berkum/swing-modernizer#finir-la-conversion

## Méthode

- Le back-end généré est construit, démarré avec les options de la JVM de l'application, puis interrogé par HTTP.
- Chaque cas de référence est rejoué par `POST /api/rules/{id}/invoke`, dans l'ordre où il a été enregistré sur le code d'origine. Le résultat doit être identique au caractère près, une fois écrit de la même façon.
- Chaque scénario de référence est rejoué par `POST /api/scenarios/{nom}` avec son fichier d'entrée.
- Le front-end est construit dans le back-end, qui le sert. On vérifie qu'il appelle l'API et porte l'attribution.
