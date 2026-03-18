package m40code.engine.chanzi;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.neo4j.graphdb.Transaction;
import m40code.engine.chanzi.builders.ChanziJavaGraphBuilder;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;

class ChanziMethodBindingFlowTest {

    @TempDir
    Path tempDir;

    @Test
    void buildJava_connectsMethodBindingToArgumentViaFlow_withParamAnnotations() throws Exception {
        Path project = tempDir.resolve("proj");
        Path srcDir = project.resolve("src/main/java/demo");
        Files.createDirectories(srcDir);

        String java = "package demo; import java.lang.annotation.*; @Retention(RetentionPolicy.RUNTIME) @interface HttpParam {} class A { void f(@HttpParam String p){ new java.net.URL(p); } }";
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
                var r1 = tx.execute("MATCH (mb:MethodBinding) WHERE 'HttpParam' IN mb.paramAnnotations RETURN count(mb) AS c");
                assertTrue(r1.hasNext());
                long mbc = ((Number) r1.next().get("c")).longValue();

                var r2 = tx.execute("MATCH (arg:Argument {name:'p'}) RETURN count(arg) AS c");
                assertTrue(r2.hasNext());
                long argc = ((Number) r2.next().get("c")).longValue();

                var r3 = tx.execute("MATCH (sink:CallArg:AllocationArg) WHERE sink.AllocationClassName='URL' RETURN count(sink) AS c");
                assertTrue(r3.hasNext());
                long sinkc = ((Number) r3.next().get("c")).longValue();

                var r4 = tx.execute("MATCH (mb:MethodBinding)-[:FLOW]->(arg:Argument {name:'p'}) RETURN count(*) AS c");
                assertTrue(r4.hasNext());
                long e1 = ((Number) r4.next().get("c")).longValue();

                var r5 = tx.execute("MATCH (arg:Argument {name:'p'})-[:FLOW]->(sink:CallArg:AllocationArg) WHERE sink.AllocationClassName='URL' RETURN count(*) AS c");
                assertTrue(r5.hasNext());
                long e2 = ((Number) r5.next().get("c")).longValue();

                var r = tx.execute("MATCH (mb:MethodBinding)-[:FLOW]->(arg:Argument {name:'p'})-[:FLOW]->(sink:CallArg:AllocationArg) WHERE 'HttpParam' IN mb.paramAnnotations AND sink.AllocationClassName='URL' RETURN count(*) AS c");
                assertTrue(r.hasNext());
                long c = ((Number) r.next().get("c")).longValue();

                tx.commit();

                assertTrue(mbc >= 1L);
                assertTrue(argc >= 1L);
                assertTrue(sinkc >= 1L);
                assertTrue(e1 >= 1L);
                assertTrue(e2 >= 1L);
                assertTrue(c >= 1L);
            }
        } finally {
            gm.close();
        }
    }
}
