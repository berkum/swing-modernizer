# Génération — unicenta-opos

## Back-end Spring Boot (`backend/`)

- Code métier extrait, inchangé, et bibliothèques d'origine (162 JAR, dans `libs/`).
- Laissées de côté parce que Spring Boot les fournit, dans une version actuelle : commons-logging-1.2.jar, jackson-annotations-2.1.4.jar, logback-classic-1.2.2.jar, logback-core-1.2.2.jar, slf4j-api-1.7.25.jar, slf4j-simple-1.7.24.jar, spring-aop-5.1.10.RELEASE.jar, spring-beans-5.1.10.RELEASE.jar, spring-context-5.1.10.RELEASE.jar, spring-core-5.1.10.RELEASE.jar, spring-expression-5.1.10.RELEASE.jar, spring-jcl-5.1.10.RELEASE.jar.
- Code généré dans le paquet `modernized.unicenta_opos`.
- API REST :
  - `GET /api/application` : nom, licence et attribution de l'application d'origine ;
  - `GET /api/rules`, `GET /api/rules/{id}` : les 602 règles de l'inventaire ;
  - `POST /api/rules/{id}/invoke` avec `{"args": [...]}` : exécute une règle ;
  - `GET /api/scenarios`, `POST /api/scenarios/{nom}` avec un fichier : les 0 scénarios.
- Construction : `./gradlew bootJar` ; démarrage dans la disposition extraite de Spring Boot, où le code et les bibliothèques sont des fichiers JAR sur le disque comme dans l'application d'origine (une partie du vieux code cherche son propre JAR) : `java -Djarmode=tools -jar build/libs/<nom>.jar extract --destination app`, puis `java @jvm.options -jar app/<nom>.jar`. Le fichier `jvm.options` donne à la JVM les options de l'application d'origine, et celles qui lui font reproduire le comportement de son JDK.

## Front-end React (`frontend/`)

- Vues : liste des règles par domaine avec exécution d'une règle, et lancement d'un scénario sur un fichier.
- En-tête : nom de l'application ; pied de page : attribution et licence.
- Construction : `npm install && npm run build`, qui écrit dans `backend/src/main/resources/static` ; développement : `npm run dev`.
