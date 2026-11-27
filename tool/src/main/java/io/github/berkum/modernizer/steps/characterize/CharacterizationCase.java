package io.github.berkum.modernizer.steps.characterize;

import java.util.List;

/**
 * One call of a rule method with chosen arguments: what the runner executes on the original code
 * and the new back-end replays.
 *
 * @param id         {@code <rule id>#<number>}
 * @param rule       id of the rule in the inventory
 * @param type       qualified name of the declaring class
 * @param method     simple name of the method
 * @param parameters erased types of its parameters
 * @param args       JSON arguments: numbers, strings, booleans, null, lists, or {@code {"new": "a.B"}}
 *                   for an object created with its constructor without parameter
 */
public record CharacterizationCase(String id, String rule, String type, String method, List<String> parameters,
                                   List<Object> args) {}
