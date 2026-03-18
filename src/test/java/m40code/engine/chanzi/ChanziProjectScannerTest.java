package m40code.engine.chanzi;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;

class ChanziProjectScannerTest {

    @TempDir
    Path tempDir;

    @Test
    void scanDirectory_ignoresTargetDirectory() throws Exception {
        Path src = tempDir.resolve("src/main/resources");
        Files.createDirectories(src);
        Files.writeString(src.resolve("application.properties"), "a=1\n");

        Path target = tempDir.resolve("target/classes");
        Files.createDirectories(target);
        Files.writeString(target.resolve("application.properties"), "a=2\n");

        ChanziProjectScanner scanner = new ChanziProjectScanner();
        var res = scanner.scan(tempDir.toString());

        assertEquals(1, res.propertiesFiles().size());
        assertTrue(res.propertiesFiles().get(0).getDisplayPath().contains("src"));
        assertEquals(0, res.javaFiles().size());
        assertEquals(0, res.xmlFiles().size());
        assertEquals(0, res.jspFiles().size());
        assertEquals(0, res.gradleFiles().size());
    }
}
