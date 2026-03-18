package m40code.engine.chanzi;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.neo4j.graphdb.Transaction;
import m40code.engine.chanzi.builders.ChanziJavaGraphBuilder;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;

class ChanziMethodReferenceSelectorOffsetTest {

    @TempDir
    Path tempDir;

    @Test
    void buildJava_setsSelectorSourceOffsetsOnMethodReference() throws Exception {
        Path project = tempDir.resolve("proj");
        Path srcDir = project.resolve("src/main/java/demo");
        Files.createDirectories(srcDir);

        String java = "package demo; import java.util.function.Function; class A { void f(){ String x = \"hi\"; Function<String,Integer> g = x::length; } }";
        Path javaFile = srcDir.resolve("A.java");
        Files.writeString(javaFile, java);

        ChanziProjectScanner scanner = new ChanziProjectScanner();
        var scan = scanner.scan(project.toString());

        ChanziGraphManager gm = new ChanziGraphManager();
        var db = gm.open(tempDir.resolve("neo4j"));
        try {
            try (Transaction tx = db.beginTx()) {
                new ChanziJavaGraphBuilder().buildJava(tx, scan.javaFiles());
                tx.commit();
            }

            try (Transaction tx = db.beginTx()) {
                var r = tx.execute("MATCH (n:MethodReference) WHERE n.selector = 'length' RETURN n.selectorSourceStart AS s, n.selectorSourceEnd AS e LIMIT 1");
                assertTrue(r.hasNext());
                var row = r.next();
                int s = ((Number) row.get("s")).intValue();
                int e = ((Number) row.get("e")).intValue();
                tx.commit();

                assertTrue(s >= 0);
                assertTrue(e >= s);
                assertTrue(e < java.length());
                String extracted = java.substring(s, e + 1);
                assertEquals("length", extracted);
            }
        } finally {
            gm.close();
        }
    }
}
