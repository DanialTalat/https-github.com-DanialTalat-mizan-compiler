package mizan.ast;

/**
 * Warning check statement: warn name;
 */
public class WarnNode extends StmtNode {
    private final String targetName;

    public WarnNode(String targetName, int line, int column) {
        super(line, column);
        this.targetName = targetName;
    }

    public String getTargetName() {
        return targetName;
    }

    @Override
    public String getLabel() {
        return "Warn (" + targetName + ")";
    }
}
