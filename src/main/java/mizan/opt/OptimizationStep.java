package mizan.opt;

/**
 * Records a single transformation performed by the Phase 5 TAC optimizer.
 */
public class OptimizationStep {
    private final String passName;
    private final String before;
    private final String after;
    private final String description;

    public OptimizationStep(String passName, String before, String after, String description) {
        this.passName = passName;
        this.before = before;
        this.after = after;
        this.description = description;
    }

    public String getPassName() {
        return passName;
    }

    public String getBefore() {
        return before;
    }

    public String getAfter() {
        return after;
    }

    public String getDescription() {
        return description;
    }

    @Override
    public String toString() {
        return String.format("[%s] %s -> %s (%s)", passName, before, after, description);
    }
}
