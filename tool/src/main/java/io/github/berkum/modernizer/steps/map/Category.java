package io.github.berkum.modernizer.steps.map;

/**
 * Where a method belongs once the application is split, and whether the split needs judgement.
 * The share of {@link #MIXED} is what the deterministic mode cannot extract on its own.
 */
public enum Category {
    /** Business code without interface: moves to the back-end as it is. */
    DOMAIN("domaine", true),
    /** Business logic written in an interface class, without touching the interface: moves out as it is. */
    MOVABLE("déplaçable", true),
    /** Interface code that only hands over to business code: the call becomes a call to the API. */
    DELEGATING("délégation", true),
    /** Interface only: rewritten in the front-end. */
    UI("interface", true),
    /** Business logic and interface in the same method: has to be untangled. */
    MIXED("mêlée", false);

    private final String label;
    private final boolean extractableWithoutJudgement;

    Category(String label, boolean extractableWithoutJudgement) {
        this.label = label;
        this.extractableWithoutJudgement = extractableWithoutJudgement;
    }

    public String label() {
        return label;
    }

    /** Whether the deterministic mode can place it without untangling it. */
    public boolean extractableWithoutJudgement() {
        return extractableWithoutJudgement;
    }
}
