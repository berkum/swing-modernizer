package io.github.berkum.modernizer.steps.map;

import java.util.List;
import java.util.Map;

/**
 * The output of the mapping: every method classified, and the inventory of business rules.
 *
 * @param application    name of the application
 * @param license        SPDX identifier of its licence
 * @param attribution    attribution notice the inventory carries
 * @param summary        totals
 * @param domains        rules per domain, in the order of the configuration then {@code other}
 * @param rules          the inventory
 * @param classification the category of every method, by method id
 */
public record BusinessMap(
    String application,
    String license,
    String attribution,
    Summary summary,
    List<DomainSummary> domains,
    List<Rule> rules,
    Map<String, Category> classification) {

    /**
     * @param methods              methods classified
     * @param perCategory          methods per category
     * @param rules                business rules
     * @param rulesPerEntanglement rules per degree of entanglement
     * @param rulesInterwovenWithUi rules mixed with the interface (direct or in a listener)
     * @param rulesExtractable     rules the deterministic mode extracts without untangling
     * @param uiTouchingMethods    methods that refer to the interface or live in an interface class
     * @param uiTouchingSeparable  of which the deterministic mode separates without judgement
     */
    public record Summary(
        int methods,
        Map<Category, Integer> perCategory,
        int rules,
        Map<Entanglement, Integer> rulesPerEntanglement,
        int rulesInterwovenWithUi,
        int rulesExtractable,
        int uiTouchingMethods,
        int uiTouchingSeparable) {}

    /**
     * @param name     domain
     * @param priority whether the configuration marks it as a priority
     * @param rules    number of rules
     * @param mixed    of which mixed with the interface
     */
    public record DomainSummary(String name, boolean priority, int rules, int mixed) {}
}
