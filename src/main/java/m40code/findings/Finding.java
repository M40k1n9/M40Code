package m40code.findings;

import java.util.Map;

public class Finding {

    private final String id;
    private final String engine;
    private final String type;
    private final String level;
    private final String ruleName;
    private final String message;
    private final FindingLocation location;
    private final Map<String, Object> evidence;
    private final Map<String, Object> raw;

    public Finding(
        String id,
        String engine,
        String type,
        String level,
        String ruleName,
        String message,
        FindingLocation location,
        Map<String, Object> evidence,
        Map<String, Object> raw
    ) {
        this.id = id;
        this.engine = engine;
        this.type = type;
        this.level = level;
        this.ruleName = ruleName;
        this.message = message;
        this.location = location;
        this.evidence = evidence;
        this.raw = raw;
    }

    public String getId() {
        return id;
    }

    public String getEngine() {
        return engine;
    }

    public String getType() {
        return type;
    }

    public String getLevel() {
        return level;
    }

    public String getRuleName() {
        return ruleName;
    }

    public String getMessage() {
        return message;
    }

    public FindingLocation getLocation() {
        return location;
    }

    public Map<String, Object> getEvidence() {
        return evidence;
    }

    public Map<String, Object> getRaw() {
        return raw;
    }
}
