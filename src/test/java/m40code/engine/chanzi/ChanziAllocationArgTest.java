package m40code.engine.chanzi;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.neo4j.graphdb.Transaction;
import m40code.engine.chanzi.builders.ChanziJavaGraphBuilder;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;

class ChanziAllocationArgTest {

    @TempDir
    Path tempDir;

    @Test
    void buildJava_marksConstructorArgsAsAllocationArg() throws Exception {
        Path project = tempDir.resolve("proj");
        Path srcDir = project.resolve("src/main/java/demo");
        Files.createDirectories(srcDir);

        String java = "package demo; class A { void f(){ new java.net.URL(\"http://a\"); } }";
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
                var r = tx.execute("MATCH (n:CallArg:AllocationArg) WHERE n.AllocationClassName = 'URL' RETURN count(n) AS c");
                assertTrue(r.hasNext());
                long c = ((Number) r.next().get("c")).longValue();
                tx.commit();
                assertTrue(c >= 1L);
            }
        } finally {
            gm.close();
        }
    }
}
