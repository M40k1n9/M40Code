package m40code.engine.chanzi.builders;

import org.neo4j.graphdb.Label;
import org.neo4j.graphdb.Transaction;
import m40code.engine.chanzi.ChanziProjectScanner;
import m40code.engine.chanzi.graph.GraphSchema;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class ChanziGradleGraphBuilder {

    private static final Pattern DEP_PATTERN = Pattern.compile("['\"]([A-Za-z0-9_.-]+):([A-Za-z0-9_.-]+):([^'\"]+)['\"]");

    public int buildGradle(Transaction tx, List<ChanziProjectScanner.SourceFile> gradleFiles) {
        if (tx == null || gradleFiles == null || gradleFiles.isEmpty()) {
            return 0;
        }

        int created = 0;
        for (ChanziProjectScanner.SourceFile f : gradleFiles) {
            if (f == null) {
                continue;
            }
            byte[] bytes = f.readBytes();
            if (bytes == null || bytes.length == 0) {
                continue;
            }

            String text;
            try {
                text = new String(bytes, StandardCharsets.UTF_8);
            } catch (Exception e) {
                continue;
            }

            Matcher m = DEP_PATTERN.matcher(text);
            while (m.find()) {
                String groupId = m.group(1);
                String artifactId = m.group(2);
                String version = m.group(3);

                var n = tx.createNode(Label.label(GraphSchema.Labels.GRADLE_DEPENDENCY));
                n.setProperty(GraphSchema.Props.GROUP_ID, groupId == null ? "" : groupId);
                n.setProperty(GraphSchema.Props.ARTIFACT_ID, artifactId == null ? "" : artifactId);
                n.setProperty(GraphSchema.Props.VERSION, version == null ? "" : version);
                n.setProperty(GraphSchema.Props.FILE_PATH, f.getDisplayPath());
                n.setProperty(GraphSchema.Props.FILE_NAME, f.getFileName());
                n.setProperty(GraphSchema.Props.START_LINE_NUMBER, 0);
                created++;
            }
        }

        return created;
    }
}
