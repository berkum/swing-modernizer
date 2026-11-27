package io.github.berkum.modernizer.steps.analyze.facts;

import java.util.List;

/**
 * What the static analysis found in one method of the application. Only facts: the classification
 * happens in the mapping step.
 *
 * @param id                  {@code <qualified type name>#<signature>}, unique in the application
 * @param type                qualified name of the declaring type
 * @param name                simple name of the method
 * @param file                source file, relative to the configuration file
 * @param startLine           first line of the declaration
 * @param endLine             last line of the declaration
 * @param bytes               size of the declaration in the source
 * @param summary             first sentence of its Javadoc, if any
 * @param staticMethod        declared {@code static}
 * @param parameterTypes      erased qualified types of the parameters ({@code int}, {@code java.lang.String}, {@code a.B[]})
 * @param returnType          erased qualified type of the result ({@code void} for none)
 * @param enclosingMethod     for a method of an anonymous or local class, the method that declares
 *                            that class (the place a reader looks for it)
 * @param usesUi              refers to an interface type (Swing, AWT, configured toolkits, the
 *                            application's own interface classes) in its signature or body
 * @param uiContext           refers to the interface or belongs to an interface class: its decisions
 *                            and computations count as business logic only on domain values or inputs
 * @param listenerCallback    receives an interface event (one {@code *Event} parameter, in an
 *                            interface type): it runs when the user acts
 * @param registersListeners  registers listeners ({@code add*Listener} calls)
 * @param inputReads          reads of what the user typed or chose ({@code getText()}...)
 * @param decisions           business decisions: conditions of if, ?:, loops and switch on business
 *                            values (comparisons with null alone excluded)
 * @param uiDecisions         decisions of the interface (enabling a button, a selected row...)
 * @param arithmetic          arithmetic operations on values (string concatenation excluded)
 * @param conditions          source text of the first decisions, for the description
 * @param thrown              exceptions thrown, with their message when it is a literal
 * @param sql                 string literals that are SQL statements
 * @param tables              tables named in those statements
 * @param jdbc                uses {@code java.sql} or {@code javax.sql}
 * @param fileAccess          reads or writes files (file streams, readers and writers, {@code Files})
 * @param calls               methods of the application it calls, by id
 */
public record MethodFact(
    String id,
    String type,
    String name,
    String file,
    int startLine,
    int endLine,
    int bytes,
    String summary,
    boolean staticMethod,
    List<String> parameterTypes,
    String returnType,
    String enclosingMethod,
    boolean usesUi,
    boolean uiContext,
    boolean listenerCallback,
    boolean registersListeners,
    int inputReads,
    int decisions,
    int uiDecisions,
    int arithmetic,
    List<String> conditions,
    List<String> thrown,
    List<String> sql,
    List<String> tables,
    boolean jdbc,
    boolean fileAccess,
    List<String> calls) {

    /** Thrown by a method that is not written yet: a stub, not a validation. */
    public static final String STUB_EXCEPTION = "UnsupportedOperationException";

    /**
     * Business logic of its own: decisions, computations or data access; and validations (exceptions
     * thrown) outside interface code, where an exception is mostly plumbing.
     */
    public boolean hasLogic() {
        return decisions > 0 || arithmetic > 0 || !sql.isEmpty() || jdbc || fileAccess
            || (!uiContext && thrown.stream().anyMatch(t -> !t.startsWith(STUB_EXCEPTION)));
    }
}
