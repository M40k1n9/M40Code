package m40code.engine.chanzi.builders;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import m40code.engine.chanzi.ChanziProjectScanner;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;

class ChanziJspGraphBuilderTest {

    @TempDir
    Path tempDir;

    @Test
    void compileJspToJavaSources_generatesJavaFiles() throws Exception {
        Path webapp = tempDir.resolve("webapp");
        Files.createDirectories(webapp);

        Path jsp = webapp.resolve("a.jsp");
        Files.writeString(jsp, "<%@ page contentType=\"text/html;charset=UTF-8\" %><% out.print(request.getParameter(\"x\")); %>");

        Path outDir = tempDir.resolve("out");
        ChanziJspGraphBuilder builder = new ChanziJspGraphBuilder();
        var javaFiles = builder.compileJspToJavaSources(webapp, outDir);

        assertFalse(javaFiles.isEmpty());
        assertTrue(javaFiles.stream().anyMatch(f -> f.getFileName().toLowerCase().endsWith(".java")));
    }
}
