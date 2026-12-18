package mizan.compiler;

/**
 * Execution status of each of the 6 Mizan compiler phases.
 */
public enum PhaseStatus {
    PENDING("Pending"),
    PASSED("Passed"),
    FAILED("Failed"),
    SKIPPED("Skipped");

    private final String label;

    PhaseStatus(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }
}
