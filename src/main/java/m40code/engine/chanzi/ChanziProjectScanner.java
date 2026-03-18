package m40code.engine.chanzi;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.function.Supplier;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

public class ChanziProjectScanner {

    private static final int DEFAULT_MAX_FILES = 5000;
    private static final long DEFAULT_MAX_BYTES_PER_FILE = 2L * 1024 * 1024;

    public ScanResult scan(String targetPath) {
        if (targetPath == null || targetPath.isBlank()) {
            return new ScanResult(List.of(), List.of(), List.of(), List.of(), List.of(), List.of(), List.of());
        }

        Path target = Path.of(targetPath).toAbsolutePath().normalize();
        if (!Files.exists(target)) {
            return new ScanResult(List.of(), List.of(), List.of(), List.of(), List.of(), List.of(), List.of());
        }

        if (Files.isDirectory(target)) {
            return scanDirectory(target, DEFAULT_MAX_FILES, DEFAULT_MAX_BYTES_PER_FILE);
        }

        String name = target.getFileName().toString().toLowerCase(Locale.ROOT);
        if (name.endsWith(".jar") || name.endsWith(".war")) {
            return scanZip(target, DEFAULT_MAX_FILES, DEFAULT_MAX_BYTES_PER_FILE);
        }

        return new ScanResult(List.of(), List.of(), List.of(), List.of(), List.of(), List.of(), List.of());
    }

    ScanResult scanDirectory(Path root, int maxFiles, long maxBytesPerFile) {
        List<SourceFile> properties = new ArrayList<>();
        List<SourceFile> yaml = new ArrayList<>();
        List<SourceFile> pom = new ArrayList<>();
        List<SourceFile> java = new ArrayList<>();
        List<SourceFile> xml = new ArrayList<>();
        List<SourceFile> jsp = new ArrayList<>();
        List<SourceFile> gradle = new ArrayList<>();

        try (var stream = Files.walk(root)) {
            stream
                .filter(p -> !isIgnoredPath(root, p))
                .filter(Files::isRegularFile)
                .limit(Math.max(0, maxFiles))
                .forEach(p -> {
                    String fileName = p.getFileName().toString();
                    String lower = fileName.toLowerCase(Locale.ROOT);
                    if (lower.endsWith(".properties")) {
                        properties.add(SourceFile.fromPath(p, maxBytesPerFile));
                    } else if (lower.endsWith(".yml") || lower.endsWith(".yaml")) {
                        yaml.add(SourceFile.fromPath(p, maxBytesPerFile));
                    } else if ("pom.xml".equals(lower)) {
                        pom.add(SourceFile.fromPath(p, maxBytesPerFile));
                    } else if (lower.endsWith(".java")) {
                        java.add(SourceFile.fromPath(p, maxBytesPerFile));
                    } else if (lower.endsWith(".xml")) {
                        xml.add(SourceFile.fromPath(p, maxBytesPerFile));
                    } else if (lower.endsWith(".jsp") || lower.endsWith(".jspx") || lower.endsWith(".xhtml")) {
                        jsp.add(SourceFile.fromPath(p, maxBytesPerFile));
                    } else if (lower.endsWith(".gradle") || "gradle.properties".equals(lower)) {
                        gradle.add(SourceFile.fromPath(p, maxBytesPerFile));
                    }
                });
        } catch (IOException ignore) {
            return new ScanResult(List.of(), List.of(), List.of(), List.of(), List.of(), List.of(), List.of());
        }

        return new ScanResult(properties, yaml, pom, java, xml, jsp, gradle);
    }

    private static boolean isIgnoredPath(Path root, Path path) {
        Path rel;
        try {
            rel = root.relativize(path);
        } catch (Exception e) {
            return false;
        }

        for (Path part : rel) {
            String name = part.getFileName().toString();
            String lower = name.toLowerCase(Locale.ROOT);
            if ("target".equals(lower) || "build".equals(lower) || ".git".equals(lower) || "node_modules".equals(lower)) {
                return true;
            }
        }
        return false;
    }

    ScanResult scanZip(Path archivePath, int maxFiles, long maxBytesPerFile) {
        List<SourceFile> properties = new ArrayList<>();
        List<SourceFile> yaml = new ArrayList<>();
        List<SourceFile> pom = new ArrayList<>();
        List<SourceFile> java = new ArrayList<>();
        List<SourceFile> xml = new ArrayList<>();
        List<SourceFile> jsp = new ArrayList<>();
        List<SourceFile> gradle = new ArrayList<>();

        try (ZipFile zip = new ZipFile(archivePath.toFile())) {
            int max = Math.max(0, maxFiles);
            int count = 0;
            var entries = zip.entries();
            while (entries.hasMoreElements() && count < max) {
                ZipEntry e = entries.nextElement();
                if (e.isDirectory()) {
                    continue;
                }

                String entryName = e.getName();
                String fileName = Path.of(entryName).getFileName().toString();
                String lower = fileName.toLowerCase(Locale.ROOT);

                if (lower.endsWith(".properties")) {
                    properties.add(SourceFile.fromZipEntry(archivePath, entryName, () -> readZipEntry(zip, e, maxBytesPerFile)));
                    count++;
                } else if (lower.endsWith(".yml") || lower.endsWith(".yaml")) {
                    yaml.add(SourceFile.fromZipEntry(archivePath, entryName, () -> readZipEntry(zip, e, maxBytesPerFile)));
                    count++;
                } else if ("pom.xml".equals(lower)) {
                    pom.add(SourceFile.fromZipEntry(archivePath, entryName, () -> readZipEntry(zip, e, maxBytesPerFile)));
                    count++;
                } else if (lower.endsWith(".java")) {
                    java.add(SourceFile.fromZipEntry(archivePath, entryName, () -> readZipEntry(zip, e, maxBytesPerFile)));
                    count++;
                } else if (lower.endsWith(".xml")) {
                    xml.add(SourceFile.fromZipEntry(archivePath, entryName, () -> readZipEntry(zip, e, maxBytesPerFile)));
                    count++;
                } else if (lower.endsWith(".jsp") || lower.endsWith(".jspx") || lower.endsWith(".xhtml")) {
                    jsp.add(SourceFile.fromZipEntry(archivePath, entryName, () -> readZipEntry(zip, e, maxBytesPerFile)));
                    count++;
                } else if (lower.endsWith(".gradle") || "gradle.properties".equals(lower)) {
                    gradle.add(SourceFile.fromZipEntry(archivePath, entryName, () -> readZipEntry(zip, e, maxBytesPerFile)));
                    count++;
                }
            }
        } catch (Exception ignore) {
            return new ScanResult(List.of(), List.of(), List.of(), List.of(), List.of(), List.of(), List.of());
        }

        return new ScanResult(properties, yaml, pom, java, xml, jsp, gradle);
    }

    private static byte[] readZipEntry(ZipFile zip, ZipEntry entry, long maxBytes) {
        long limit = Math.max(0, maxBytes);
        try (InputStream in = zip.getInputStream(entry)) {
            return readAllBytesLimited(in, limit);
        } catch (Exception e) {
            return null;
        }
    }

    private static byte[] readAllBytesLimited(InputStream in, long limit) throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        byte[] buf = new byte[8192];
        long total = 0;
        int n;
        while ((n = in.read(buf)) != -1) {
            if (limit > 0 && total + n > limit) {
                int allowed = (int) Math.max(0, limit - total);
                out.write(buf, 0, allowed);
                break;
            }
            out.write(buf, 0, n);
            total += n;
        }
        return out.toByteArray();
    }

    public record ScanResult(
        List<SourceFile> propertiesFiles,
        List<SourceFile> yamlFiles,
        List<SourceFile> pomFiles,
        List<SourceFile> javaFiles,
        List<SourceFile> xmlFiles,
        List<SourceFile> jspFiles,
        List<SourceFile> gradleFiles
    ) {
    }

    public static class SourceFile {
        private final String fileName;
        private final String displayPath;
        private final Supplier<byte[]> contentSupplier;

        private SourceFile(String fileName, String displayPath, Supplier<byte[]> contentSupplier) {
            this.fileName = fileName;
            this.displayPath = displayPath;
            this.contentSupplier = contentSupplier;
        }

        public String getFileName() {
            return fileName;
        }

        public String getDisplayPath() {
            return displayPath;
        }

        public byte[] readBytes() {
            return contentSupplier.get();
        }

        public static SourceFile fromPath(Path path, long maxBytesPerFile) {
            String fileName = path.getFileName().toString();
            String displayPath = path.toAbsolutePath().normalize().toString();
            long limit = Math.max(0, maxBytesPerFile);
            Supplier<byte[]> supplier = () -> {
                try (InputStream in = Files.newInputStream(path)) {
                    return readAllBytesLimited(in, limit);
                } catch (Exception e) {
                    return null;
                }
            };
            return new SourceFile(fileName, displayPath, supplier);
        }

        public static SourceFile fromZipEntry(Path archivePath, String entryName, Supplier<byte[]> supplier) {
            String fileName = Path.of(entryName).getFileName().toString();
            String displayPath = archivePath.toAbsolutePath().normalize() + "!/" + entryName;
            return new SourceFile(fileName, displayPath, Objects.requireNonNull(supplier));
        }
    }
}
