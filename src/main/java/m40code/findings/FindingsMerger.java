package m40code.findings;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public class FindingsMerger {

    public static List<Finding> mergeAndDedupe(List<Finding> a, List<Finding> b) {
        Map<String, Finding> out = new LinkedHashMap<>();
        addAll(out, a);
        addAll(out, b);
        return new ArrayList<>(out.values());
    }

    private static void addAll(Map<String, Finding> out, List<Finding> list) {
        if (list == null) {
            return;
        }
        for (Finding f : list) {
            if (f == null) {
                continue;
            }
            out.putIfAbsent(dedupeKey(f), f);
        }
    }

    private static String dedupeKey(Finding f) {
        String engine = f.getEngine() == null ? "" : f.getEngine();
        String rule = f.getRuleName() == null ? "" : f.getRuleName();
        String type = f.getType() == null ? "" : f.getType();
        FindingLocation loc = f.getLocation();
        String file = loc == null || loc.getFilePath() == null ? "" : loc.getFilePath();
        int line = loc == null ? 0 : loc.getStartLine();
        return engine + "|" + type + "|" + rule + "|" + file + "|" + line;
    }
}
