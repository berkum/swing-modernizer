package io.github.berkum.modernizer.steps.map;

import java.util.List;

/**
 * A business rule of the inventory: a method that holds business logic of its own.
 *
 * @param id                identifier in the inventory: {@code <domain>-<number>}, numbered in
 *                          the order of the method ids
 * @param domain            business domain (from the configuration, or {@code other})
 * @param method            id of the method that holds the rule
 * @param location          {@code file:startLine-endLine}
 * @param description       what the rule does, from the Javadoc or from the method's name
 * @param describedBy       {@code javadoc} or {@code name}
 * @param category          {@link Category#DOMAIN}, {@link Category#MOVABLE} or {@link Category#MIXED}
 * @param entanglement      how tightly it is bound to the interface
 * @param decisions         business decisions
 * @param computations      arithmetic operations on business values
 * @param conditions        the first business conditions, as written
 * @param validations       exceptions thrown, with their message
 * @param tables            tables it reads or writes
 * @param dataAccess        {@code jdbc}, {@code sql}, {@code files}: how it reaches stored data
 * @param calls             methods of the application it calls
 * @param callers           number of methods of the application that call it
 */
public record Rule(
    String id,
    String domain,
    String method,
    String location,
    String description,
    String describedBy,
    Category category,
    Entanglement entanglement,
    int decisions,
    int computations,
    List<String> conditions,
    List<String> validations,
    List<String> tables,
    List<String> dataAccess,
    List<String> calls,
    int callers) {}
