package m40code.engine.chanzi;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.neo4j.graphdb.Transaction;
import m40code.engine.chanzi.builders.ChanziJavaGraphBuilder;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;

class ChanziBaseNodePropsTest {

    @TempDir
    Path tempDir;

    @Test
    void buildJava_setsHashcodeAndCodeAndColumnProps() throws Exception {
        Path project = tempDir.resolve("proj");
        Path srcDir = project.resolve("src/main/java/demo");
        Files.createDirectories(srcDir);

        String java = "package demo; class A { void f(String p){ new java.net.URL(p); } }";
        Files.writeString(srcDir.resolve("A.java"), java);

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
                var r = tx.execute("MATCH (n:CallArg) RETURN count(n) AS c");
                assertTrue(r.hasNext());
                long total = ((Number) r.next().get("c")).longValue();

                var r2 = tx.execute("MATCH (n:CallArg) WHERE n.hashcode IS NOT NULL RETURN count(n) AS c");
                assertTrue(r2.hasNext());
                long withHash = ((Number) r2.next().get("c")).longValue();

                var r3 = tx.execute("MATCH (n:CallArg) WHERE n.startColumnNumber IS NOT NULL RETURN count(n) AS c");
                assertTrue(r3.hasNext());
                long withStartCol = ((Number) r3.next().get("c")).longValue();

                var r4 = tx.execute("MATCH (n:CallArg) WHERE n.endLineNumber IS NOT NULL RETURN count(n) AS c");
                assertTrue(r4.hasNext());
                long withEndLine = ((Number) r4.next().get("c")).longValue();

                var r5 = tx.execute("MATCH (n:CallArg) WHERE n.endColumnNumber IS NOT NULL RETURN count(n) AS c");
                assertTrue(r5.hasNext());
                long withEndCol = ((Number) r5.next().get("c")).longValue();

                tx.commit();

                assertTrue(total >= 1L);
                assertTrue(withHash >= 1L);
                assertTrue(withStartCol >= 1L);
                assertTrue(withEndLine >= 1L);
                assertTrue(withEndCol >= 1L);


            }
        } finally {
            gm.close();
        }
    }
}
