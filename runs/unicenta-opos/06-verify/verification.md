# Rapport d'équivalence — unicenta-opos

**Équivalence non atteinte** : 324 cas de référence sur 329 reproduits (98,5 %), 0 scénarios sur 0.

## Construction et démarrage

| Étape | Résultat |
|---|---|
| front-end : npm install | réussie |
| front-end : npm run build | réussie |
| back-end : gradlew bootJar | réussie |
| démarrage du back-end | réussi |

## Front-end (de bout en bout)

| Vérification | Résultat |
|---|---|
| la page du front-end est servie | oui |
| le front-end appelle l'API des règles et des scénarios | oui |
| le front-end affiche l'attribution et le menu Fichier | oui |
| l'API donne la licence et l'attribution de l'application d'origine | oui |

## Écarts

| Cas | Attendu | Obtenu |
|---|---|---|
| devices-0005#2 | `{"id":"devices-0005#2","outcome":"threw","exception":{"type":"java.lang.StringIndexOutOfBoundsException","message":"String index out of range: -1"},"arguments":["a",-1]}` | `{"id":"devices-0005#2","outcome":"threw","exception":{"type":"java.lang.StringIndexOutOfBoundsException","message":"Range [2, 1) out of bounds for length 1"},"arguments":["a",-1]}` |
| devices-0006#2 | `{"id":"devices-0006#2","outcome":"threw","exception":{"type":"java.lang.StringIndexOutOfBoundsException","message":"String index out of range: -1"},"arguments":["a",-1]}` | `{"id":"devices-0006#2","outcome":"threw","exception":{"type":"java.lang.StringIndexOutOfBoundsException","message":"Range [1, 0) out of bounds for length 0"},"arguments":["a",-1]}` |
| devices-0007#2 | `{"id":"devices-0007#2","outcome":"threw","exception":{"type":"java.lang.StringIndexOutOfBoundsException","message":"begin 0, end -1, length 1"},"arguments":["a",-1]}` | `{"id":"devices-0007#2","outcome":"threw","exception":{"type":"java.lang.StringIndexOutOfBoundsException","message":"Range [0, -1) out of bounds for length 1"},"arguments":["a",-1]}` |
| devices-0008#2 | `{"id":"devices-0008#2","outcome":"threw","exception":{"type":"java.lang.StringIndexOutOfBoundsException","message":"String index out of range: -1"},"arguments":["a",-1]}` | `{"id":"devices-0008#2","outcome":"threw","exception":{"type":"java.lang.StringIndexOutOfBoundsException","message":"Range [2, 1) out of bounds for length 1"},"arguments":["a",-1]}` |
| other-0151#1 | `{"id":"other-0151#1","outcome":"returned","value":"AltEncrypter.class\nBarcodeImage.class\nBase64Encoder.class\nDirectoryEvent.class\nDirectoryEvent$1.class\nElapsedTimeBetweenDates.class\nFileChooserEvent.class\nFileChooserEvent$1.class\nFlatLookAndFeel.class\nFtpUpload.class\nFXWeb.class\nFXWeb$1.…` | `{"id":"other-0151#1","outcome":"returned","value":"","arguments":[""]}` |

## Taux de conversion

**19,6 % des règles d'affaires converties automatiquement, avec preuve d'équivalence** (118 sur 602).

| Règles | Nombre | Part | Ce qu'il reste à faire |
|---|---:|---:|---|
| converties et prouvées | 118 | 19,6 % | rien |
| à démêler de l'interface | 137 | 22,8 % | séparer la logique du code d'interface, puis la caractériser |
| extraites, sans référence | 342 | 56,8 % | écrire des cas ou des scénarios de référence, puis vérifier |
| dépendant d'un service distant | 0 | 0,0 % | remplacer le service par un double de test, puis caractériser |
| avec un écart | 5 | 0,8 % | analyser l'écart (voir plus haut) |

Pour finir la conversion avec nous : https://github.com/berkum/swing-modernizer#finir-la-conversion

## Méthode

- Le back-end généré est construit, démarré avec les options de la JVM de l'application, puis interrogé par HTTP.
- Chaque cas de référence est rejoué par `POST /api/rules/{id}/invoke`, dans l'ordre où il a été enregistré sur le code d'origine. Le résultat doit être identique au caractère près, une fois écrit de la même façon.
- Chaque scénario de référence est rejoué par `POST /api/scenarios/{nom}` avec son fichier d'entrée.
- Le front-end est construit dans le back-end, qui le sert. On vérifie qu'il appelle l'API et porte l'attribution.
