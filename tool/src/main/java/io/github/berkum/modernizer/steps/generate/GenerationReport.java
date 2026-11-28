package io.github.berkum.modernizer.steps.generate;

/**
 * What the generation produced.
 *
 * @param application name of the application
 * @param packageName package of the generated code
 * @param rules       rules exposed by the API
 * @param scenarios   scenarios exposed by the API
 * @param libraries   libraries of the application taken by the back-end
 * @param provided    libraries of the application left out because the back-end brings them
 * @param logo        whether the front-end shows the application's logo
 */
public record GenerationReport(String application, String packageName, int rules, int scenarios, int libraries,
                               java.util.List<String> provided, boolean logo) {

    public String toMarkdown() {
        return "# Génération — " + application + "\n\n"
            + "## Back-end Spring Boot (`backend/`)\n\n"
            + "- Code métier extrait, inchangé, et bibliothèques d'origine (" + libraries + " JAR, dans `libs/`).\n"
            + (provided.isEmpty() ? "" : "- Laissées de côté parce que Spring Boot les fournit, dans une version actuelle : "
                + String.join(", ", provided) + ".\n")
            + "- Code généré dans le paquet `" + packageName + "`.\n"
            + "- API REST :\n"
            + "  - `GET /api/application` : nom, licence et attribution de l'application d'origine ;\n"
            + "  - `GET /api/rules`, `GET /api/rules/{id}` : les " + rules + " règles de l'inventaire ;\n"
            + "  - `POST /api/rules/{id}/invoke` avec `{\"args\": [...]}` : exécute une règle ;\n"
            + "  - `GET /api/scenarios`, `POST /api/scenarios/{nom}` avec un fichier : les " + scenarios + " scénarios.\n"
            + "- Construction : `./gradlew bootJar` ; démarrage dans la disposition extraite de Spring Boot, où le code et les bibliothèques sont des fichiers JAR sur le disque comme dans l'application d'origine (une partie du vieux code cherche son propre JAR) : `java -Djarmode=tools -jar build/libs/<nom>.jar extract --destination app`, puis `java @jvm.options -jar app/<nom>.jar`. Le fichier `jvm.options` donne à la JVM les options de l'application d'origine, et celles qui lui font reproduire le comportement de son JDK.\n\n"
            + "## Front-end React (`frontend/`)\n\n"
            + "- Vues : liste des règles par domaine avec exécution d'une règle, et lancement d'un scénario sur un fichier.\n"
            + "- En-tête : " + (logo ? "logo de l'application d'origine (144 × 31 px au moins), en haut à gauche, à côté du menu Fichier, lien vers son site" : "nom de l'application")
            + " ; pied de page : attribution et licence.\n"
            + "- Construction : `npm install && npm run build`, qui écrit dans `backend/src/main/resources/static` ; développement : `npm run dev`.\n";
    }
}
