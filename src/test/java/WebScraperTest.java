import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import org.jsoup.Jsoup;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class WebScraperTest {

    private static final String FILE = "examples/headlines.html";
    private final ByteArrayOutputStream output = new ByteArrayOutputStream();
    private final ByteArrayOutputStream error = new ByteArrayOutputStream();

    @TempDir
    Path temporary;

    @Test
    void extractsUniqueHttpLinksInDocumentOrder() throws IOException {
        var page = Jsoup.parse(Path.of(FILE).toFile(), null, "");
        var headlines = WebScraper.extractHeadlines(page, ".titleline > a", 10);

        assertEquals(List.of(
                new WebScraper.Headline("Build a faster CLI", "https://example.org/stories/cli"),
                new WebScraper.Headline("Parsing CSV, the \"boring\" way", "https://example.net/csv"),
                new WebScraper.Headline("Try offline HTML parsing", "https://example.org/stories/local")
        ), headlines);
    }

    @Test
    void appliesCustomSelectorAndLimit() {
        var page = Jsoup.parse("""
                <a class="story" href="/one">First</a>
                <a href="/unrelated">Advertisement</a>
                <a class="story" href="/two">Second</a>
                """, "https://example.org");
        assertEquals(List.of(new WebScraper.Headline("First", "https://example.org/one")),
                WebScraper.extractHeadlines(page, ".story", 1));
    }

    @Test
    void writesUtf8CsvWithEscapedCommasAndQuotes() throws IOException {
        Path csv = temporary.resolve("headlines.csv");
        assertEquals(0, run("--file", FILE, "--csv", csv.toString(), "--limit", "2"));
        assertTrue(stdout().contains("Headlines found: 2"));
        assertEquals(
                "title,url\r\n"
                        + "\"Build a faster CLI\",\"https://example.org/stories/cli\"\r\n"
                        + "\"Parsing CSV, the \"\"boring\"\" way\",\"https://example.net/csv\"\r\n",
                Files.readString(csv, StandardCharsets.UTF_8));
        assertEquals("", stderr());
    }

    @Test
    void refusesToOverwriteExistingCsv() throws IOException {
        Path csv = temporary.resolve("headlines.csv");
        Files.writeString(csv, "previous data");
        assertEquals(1, run("--file", FILE, "--csv", csv.toString()));
        assertEquals("previous data", Files.readString(csv));
        assertTrue(stderr().contains("headlines.csv"));
    }

    @Test
    void reportsZeroMatchesWithoutAnError() {
        assertEquals(0, run("--file", FILE, "--selector", ".missing"));
        assertTrue(stdout().contains("Headlines found: 0"));
        assertEquals("", stderr());
    }

    @Test
    void rejectsInvalidLimitAndSelector() {
        assertEquals(2, run("--file", FILE, "--limit", "0"));
        assertTrue(stderr().contains("positive integer"));
        error.reset();
        assertEquals(2, run("--file", FILE, "--selector", "["));
        assertTrue(stderr().contains("Run with --help"));
    }

    @Test
    void rejectsInvalidSourceAndReportsMissingFile() {
        assertEquals(2, run("--url", "file:///index.html"));
        assertTrue(stderr().contains("HTTP or HTTPS"));
        error.reset();
        assertEquals(1, run("--file", temporary.resolve("missing.html").toString()));
        assertTrue(stderr().contains("missing.html"));
        assertFalse(stdout().contains("Headlines found"));
    }

    private int run(String... args) {
        return WebScraper.run(args, new PrintStream(output, true, StandardCharsets.UTF_8),
                new PrintStream(error, true, StandardCharsets.UTF_8));
    }

    private String stdout() {
        return output.toString(StandardCharsets.UTF_8);
    }

    private String stderr() {
        return error.toString(StandardCharsets.UTF_8);
    }
}
