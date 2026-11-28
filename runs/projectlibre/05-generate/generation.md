# Génération — projectlibre

## Back-end Spring Boot (`backend/`)

- Code métier extrait, inchangé, et bibliothèques d'origine (34 JAR, dans `libs/`).
- Laissées de côté parce que Spring Boot les fournit, dans une version actuelle : commons-logging-api.jar.
- Code généré dans le paquet `modernized.projectlibre`.
- API REST :
  - `GET /api/application` : nom, licence et attribution de l'application d'origine ;
  - `GET /api/rules`, `GET /api/rules/{id}` : les 1230 règles de l'inventaire ;
  - `POST /api/rules/{id}/invoke` avec `{"args": [...]}` : exécute une règle ;
  - `GET /api/scenarios`, `POST /api/scenarios/{nom}` avec un fichier : les 1 scénarios.
- Construction : `./gradlew bootJar` ; démarrage dans la disposition extraite de Spring Boot, où le code et les bibliothèques sont des fichiers JAR sur le disque comme dans l'application d'origine (une partie du vieux code cherche son propre JAR) : `java -Djarmode=tools -jar build/libs/<nom>.jar extract --destination app`, puis `java @jvm.options -jar app/<nom>.jar`. Le fichier `jvm.options` donne à la JVM les options de l'application d'origine, et celles qui lui font reproduire le comportement de son JDK.

## Front-end React (`frontend/`)

- Vues : liste des règles par domaine avec exécution d'une règle, et lancement d'un scénario sur un fichier.
- En-tête : logo de l'application d'origine (144 × 31 px au moins), en haut à gauche, à côté du menu Fichier, lien vers son site ; pied de page : attribution et licence.
- Construction : `npm install && npm run build`, qui écrit dans `backend/src/main/resources/static` ; développement : `npm run dev`.
