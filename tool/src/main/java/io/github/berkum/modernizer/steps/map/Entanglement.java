package io.github.berkum.modernizer.steps.map;

/** How tightly a business rule is bound to the interface, from 0 (not at all) to 3. */
public enum Entanglement {
    /** Neither the method nor what it calls refers to the interface. */
    NONE(0, "aucun"),
    /** The method does not refer to the interface, but its class or a method it calls does. */
    INDIRECT(1, "indirect"),
    /** The method itself reads or drives the interface. */
    DIRECT(2, "direct"),
    /** The method runs when the user acts (listener callback) and holds the logic itself. */
    LISTENER(3, "dans un listener");

    private final int level;
    private final String label;

    Entanglement(int level, String label) {
        this.level = level;
        this.label = label;
    }

    public int level() {
        return level;
    }

    public String label() {
        return label;
    }
}
