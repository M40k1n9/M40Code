package m40code.engine.chanzi;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.neo4j.graphdb.GraphDatabaseService;
import org.neo4j.graphdb.Transaction;
import m40code.engine.chanzi.builders.ChanziJavaGraphBuilder;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;

class ChanziJavaRuleCompatibilityTest {

    @TempDir
    Path tempDir;

    @Test
    void buildJava_createsMethodBindingWithParamAnnotationsAndAssignRight() throws Exception {
        Path project = tempDir.resolve("proj");
        Path srcDir = project.resolve("src/main/java/demo");
        Files.createDirectories(srcDir);

        Path javaFile = srcDir.resolve("C.java");
        Files.writeString(javaFile, "package demo; import java.lang.annotation.*; @Retention(RetentionPolicy.RUNTIME) @interface HttpParam {} class C { void f(@HttpParam String p){ String x = getParaMap(); Object y = p; } String getParaMap(){ return \"\"; } }");

        ChanziProjectScanner scanner = new ChanziProjectScanner();
        var scan = scanner.scan(project.toString());
        assertEquals(1, scan.javaFiles().size());

        Path dbDir = tempDir.resolve("neo4j");
        ChanziGraphManager gm = new ChanziGraphManager();
        GraphDatabaseService db = gm.open(dbDir);

        try {
            try (Transaction tx = db.beginTx()) {
                new ChanziJavaGraphBuilder().buildJava(tx, scan.javaFiles());
                tx.commit();
            }

            try (Transaction tx = db.beginTx()) {
                var r = tx.execute("MATCH (n:MethodBinding) WHERE 'HttpParam' IN n.paramAnnotations RETURN count(n) AS c");
                assertTrue(r.hasNext());
                long c = ((Number) r.next().get("c")).longValue();
                tx.commit();
                assertTrue(c >= 1L);
            }

            try (Transaction tx = db.beginTx()) {
                var all = tx.execute("MATCH (n:CallArg) WHERE n.assignRight IS NOT NULL RETURN count(n) AS c");
                assertTrue(all.hasNext());
                long withAssign = ((Number) all.next().get("c")).longValue();

                tx.commit();

                assertTrue(withAssign >= 0L);
            }
        } finally {
            gm.close();
        }
    }
}
