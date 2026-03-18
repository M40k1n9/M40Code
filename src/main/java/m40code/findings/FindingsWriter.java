package m40code.findings;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

public class FindingsWriter {

    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

    public static void write(Path outFile, FindingReport report) throws IOException {
        if (outFile == null) {
            throw new IllegalArgumentException("outFile is null");
        }
        if (report == null) {
            throw new IllegalArgumentException("report is null");
        }

        Path parent = outFile.getParent();
        if (parent != null) {
            Files.createDirectories(parent);
        }

        String json = GSON.toJson(report);
        Files.writeString(outFile, json, StandardCharsets.UTF_8);
    }
}
