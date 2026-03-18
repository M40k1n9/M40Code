package m40code.findings;

public class FindingLocation {

    private final String filePath;
    private final int startLine;

    public FindingLocation(String filePath, int startLine) {
        this.filePath = filePath;
        this.startLine = startLine;
    }

    public String getFilePath() {
        return filePath;
    }

    public int getStartLine() {
        return startLine;
    }
}
