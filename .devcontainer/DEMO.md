# Démos : les applications modernisées

Deux applications Java Swing, converties par Swing Modernizer en Spring Boot et React, tournent dans ce Codespace :

| Application | Port | Ce qu'on peut faire |
|---|---|---|
| **OpenRocket** (simulateur de fusées) | 8081 | rejouer un vol complet : apogée, vitesse, stabilité, événements de vol |
| **ProjectLibre** (gestion de projet) | 8080 | recalculer un planning : dates, chemin critique, marges, coûts |

Ouvrez l'onglet **Ports** (en bas), puis cliquez sur le globe à côté du port. Le démarrage prend une vingtaine de secondes.

## À essayer

1. Onglet **Règles** : chaque règle métier extraite du code d'origine, par domaine. Cliquez sur une règle, renseignez ses arguments en JSON, puis cliquez sur **Exécuter**.
2. Onglet **Scénarios** : le calcul tourne sur le code d'origine extrait, sans son interface Swing.
   1. Récupérez d'abord un fichier d'exemple sur votre machine : dans l'explorateur, à gauche, faites un clic droit sur le fichier, puis **Download**.
      - OpenRocket : `demo/openrocket-modernise/exemples/*.ork`
      - ProjectLibre : `demo/projectlibre-modernise/exemples/*.mpp`
   2. Dans l'application, choisissez ce fichier, puis cliquez sur **Lancer**.

   Vous pouvez aussi utiliser vos propres fichiers `.ork` ou `.mpp`.

Chaque paquet contient le rapport de la preuve d'équivalence (`verification.md`) et la licence de l'application d'origine.
