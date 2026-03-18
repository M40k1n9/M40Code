package m40code.engine.chanzi;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.neo4j.graphdb.Transaction;
import m40code.engine.chanzi.builders.ChanziJavaGraphBuilder;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;

class ChanziArgumentLabelTest {

    @TempDir
    Path tempDir;

    @Test
    void buildJava_marksMethodParamsAsArgumentLabel() throws Exception {
        Path project = tempDir.resolve("proj");
        Path srcDir = project.resolve("src/main/java/demo");
        Files.createDirectories(srcDir);

        String src = "package demo; class A { void f(Req req){ System.out.println(req.orderId); } static class Req { String orderId; String billId; } }";
        Path javaFile = srcDir.resolve("A.java");
        Files.writeString(javaFile, src);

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
                var r = tx.execute("MATCH (n:Argument) WHERE n.name = 'req' AND n.type = 'Req' RETURN n.flatArgs AS fa LIMIT 1");
                assertTrue(r.hasNext());
                Object fa = r.next().get("fa");
                tx.commit();

                assertNotNull(fa);
                assertTrue(fa instanceof String[]);
                java.util.List<String> list = java.util.Arrays.asList((String[]) fa);
                assertTrue(list.contains("orderId"));
                assertTrue(list.contains("billId"));

                assertFalse(list.contains("f"));
                assertFalse(list.contains("System"));
            }
        } finally {
            gm.close();
        }
    }
}
