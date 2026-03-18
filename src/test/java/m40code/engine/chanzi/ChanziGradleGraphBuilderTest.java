package m40code.engine.chanzi;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;

class ChanziGradleGraphBuilderTest {

    @TempDir
    Path tempDir;

    @Test
    void buildGradle_createsGradleDependencyNodes() throws Exception {
        Path gradle = tempDir.resolve("build.gradle");
        Files.writeString(gradle, "dependencies { implementation 'org.springframework:spring-web:5.3.1' }\n");

        ChanziProjectScanner.SourceFile f = ChanziProjectScanner.SourceFile.fromPath(gradle, 1024 * 1024);

        ChanziGraphManager gm = new ChanziGraphManager();
        var db = gm.open(tempDir.resolve("neo4j"));
        try {
            try (var tx = db.beginTx()) {
                int created = new m40code.engine.chanzi.builders.ChanziGradleGraphBuilder().buildGradle(tx, java.util.List.of(f));
                tx.commit();
                assertTrue(created >= 1);
            }

            try (var tx = db.beginTx()) {
                var r = tx.execute("MATCH (n:GradleDependency) RETURN count(n) AS c");
                assertTrue(r.hasNext());
                long c = ((Number) r.next().get("c")).longValue();
                tx.commit();
                assertEquals(1L, c);
            }
        } finally {
            gm.close();
        }
    }
}
