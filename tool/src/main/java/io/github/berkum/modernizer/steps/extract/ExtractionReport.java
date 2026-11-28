package io.github.berkum.modernizer.steps.extract;

import java.util.List;

/**
 * What the extraction moved out of the application.
 *
 * @param application       name of the application
 * @param applicationFiles  Java files of the application's own code
 * @param extractedFiles    of which copied into the back-end
 * @param businessTypes     top-level types taken because they are not interface code
 * @param interfaceTypesPulled interface types taken because business code needs them: coupling to undo
 * @param vendoredFiles     sources of the libraries copied into the application's that the extracted code needs
 * @param resources         resource files copied
 * @param compiles          whether the extracted code compiles alone, with the application's libraries
 * @param compileErrors     first lines of the compiler's errors
 */
public record ExtractionReport(String application, int applicationFiles, int extractedFiles, int businessTypes,
                               List<String> interfaceTypesPulled, int vendoredFiles, int resources, boolean compiles,
                               List<String> compileErrors) {

    public String toMarkdown() {
        StringBuilder md = new StringBuilder("# Extraction — ").append(application).append("\n\n")
            .append("| | Nombre |\n|---|---:|\n")
            .append("| Fichiers Java de l'application | ").append(applicationFiles).append(" |\n")
            .append("| … extraits vers le back-end | ").append(extractedFiles).append(" |\n")
            .append("| Types métier (hors interface) | ").append(businessTypes).append(" |\n")
            .append("| Types d'interface entraînés par une dépendance | ").append(interfaceTypesPulled.size()).append(" |\n")
            .append("| Sources de bibliothèques embarquées dont le code extrait a besoin | ").append(vendoredFiles).append(" |\n")
            .append("| Ressources copiées | ").append(resources).append(" |\n")
            .append("| Le code extrait compile seul | ").append(compiles ? "oui" : "**non**").append(" |\n");
        if (!interfaceTypesPulled.isEmpty()) {
            md.append("\n## Couplage restant\n\nTypes d'interface dont le code métier extrait dépend encore ; les découpler est le travail restant (IA ou manuel) :\n\n");
            interfaceTypesPulled.forEach(t -> md.append("- `").append(t).append("`\n"));
        }
        if (!compiles) {
            md.append("\n## Erreurs de compilation\n\n```\n");
            compileErrors.forEach(line -> md.append(line).append('\n'));
            md.append("```\n");
        }
        md.append("\n## Méthode\n\n")
            .append("- Le code extrait est **copié tel quel**, en-têtes de licence compris : ce qui est métier passe dans le back-end sans transformation, ce qui garantit que son comportement est inchangé.\n")
            .append("- Le point de départ : les classes qui ne sont pas du code d'interface. Puis, de proche en proche, toutes les classes de l'application dont elles ont besoin.\n")
            .append("- La compilation se fait avec le JDK de l'application et ses seules bibliothèques, sans le reste de son code.\n");
        return md.toString();
    }
}
