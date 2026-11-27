package io.github.berkum.modernizer.steps.analyze.facts;

import java.util.List;

/**
 * A type of the application.
 *
 * @param name       qualified name ({@code Outer$Inner}, {@code Outer$1} for an anonymous class)
 * @param file       source file, relative to the configuration file
 * @param line       first line of the declaration
 * @param kind       {@code class}, {@code interface}, {@code enum}, {@code record}, {@code annotation}
 * @param superclass qualified name of the superclass, if declared
 * @param interfaces qualified names of the implemented interfaces
 * @param ui         an interface type: extends or implements an interface type, directly or not
 * @param model      a Swing data model (table, list, tree, combo box, document)
 * @param methods    number of methods analysed
 * @param instantiable a concrete class, top-level or static nested, with a constructor without
 *                   parameter: a test can create one to call its methods
 */
public record TypeFact(
    String name,
    String file,
    int line,
    String kind,
    String superclass,
    List<String> interfaces,
    boolean ui,
    boolean model,
    int methods,
    boolean instantiable) {}
