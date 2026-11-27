package io.github.berkum.modernizer.steps.analyze.facts;

import java.util.List;

/**
 * The output of the analysis: the types and methods of the application, sorted by name.
 *
 * @param sourceLevel   Java level the sources were read at
 * @param uiPackages    packages whose types count as interface code
 * @param summary       totals
 * @param types         every type, including nested and anonymous ones
 * @param methods       every method
 */
public record AnalysisFacts(
    int sourceLevel,
    List<String> uiPackages,
    Summary summary,
    List<TypeFact> types,
    List<MethodFact> methods) {

    /**
     * @param types             types analysed
     * @param uiTypes           of which interface types
     * @param models            of which Swing data models
     * @param methods           methods analysed
     * @param uiMethods         methods that refer to the interface
     * @param listenerCallbacks methods that run on a user action
     * @param withLogic         methods with business logic of their own
     * @param withLogicBytes    source size of those methods
     * @param sqlStatements     SQL literals
     * @param jdbcMethods       methods that use JDBC
     * @param fileMethods       methods that read or write files
     * @param unresolvedCalls   calls whose target the parser could not resolve (missing classpath)
     */
    public record Summary(
        int types,
        int uiTypes,
        int models,
        int methods,
        int uiMethods,
        int listenerCallbacks,
        int withLogic,
        long withLogicBytes,
        int sqlStatements,
        int jdbcMethods,
        int fileMethods,
        int unresolvedCalls) {}
}
