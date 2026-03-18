package m40code.findings;

import java.util.List;
import java.util.Map;

public class FindingReport {

    private final Map<String, Object> meta;
    private final List<Finding> findings;

    public FindingReport(Map<String, Object> meta, List<Finding> findings) {
        this.meta = meta;
        this.findings = findings;
    }

    public Map<String, Object> getMeta() {
        return meta;
    }

    public List<Finding> getFindings() {
        return findings;
    }
}
