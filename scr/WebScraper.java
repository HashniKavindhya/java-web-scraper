import java.io.IOException;
import java.io.PrintStream;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.nio.file.FileAlreadyExistsException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import org.jsoup.Jsoup;
import org.jsoup.nodes.Document;
import org.jsoup.nodes.Element;
import org.jsoup.select.Elements;
import org.jsoup.select.Selector;

public final class WebScraper {

    private static final String DEFAULT_URL = "https://news.ycombinator.com/";
    private static final String DEFAULT_SELECTOR = ".titleline > a";
    private static final int DEFAULT_LIMIT = 10;
    private static final int REQUEST_TIMEOUT_MS = 10_000;
    private static final String USAGE = """
            Usage: java -jar target/java-web-scraper.jar [options]
              --url URL             Fetch one HTTP or HTTPS page (default: Hacker News).
              --file PATH           Read local HTML for an offline run.
              --selector CSS        CSS selector for headline links (default: .titleline > a).
              --limit COUNT         Maximum unique headlines (default: 10).
              --csv PATH            Write title and URL to a new UTF-8 CSV file.
              --help                Show this help.
            Relative links in local HTML need a base element with an absolute URL.
            """;

    private WebScraper() {
    }

    record Headline(String title, String url) {
    }

    private record Options(String url, Path file, String selector, int limit, Path csv) {
    }

    public static void main(String[] args) {
        int status = run(args, System.out, System.err);
        if (status != 0) {
            System.exit(status);
        }
    }

    static int run(String[] args, PrintStream out, PrintStream err) {
        if (args.length == 1 && args[0].equals("--help")) {
            out.print(USAGE);
            return 0;
        }
        try {
            Options options = parseOptions(args);
            Document page = options.file() == null
                    ? Jsoup.connect(options.url())
                            .userAgent("JavaWebScraperPortfolio/1.0")
                            .timeout(REQUEST_TIMEOUT_MS)
                            .get()
                    : Jsoup.parse(options.file().toFile(), null, "");
            List<Headline> headlines = extractHeadlines(page, options.selector(), options.limit());
            if (options.csv() != null) {
                Files.writeString(options.csv(), formatCsv(headlines), StandardCharsets.UTF_8,
                        StandardOpenOption.CREATE_NEW, StandardOpenOption.WRITE);
            }
            out.printf("Headlines found: %d%n", headlines.size());
            for (int index = 0; index < headlines.size(); index++) {
                Headline headline = headlines.get(index);
                out.printf("%2d. %s%n    %s%n", index + 1, headline.title(), headline.url());
            }
            if (options.csv() != null) {
                out.printf("CSV written: %s%n", options.csv());
            }
            return 0;
        } catch (IllegalArgumentException | Selector.SelectorParseException error) {
            err.printf("Error: %s%nRun with --help for usage.%n", error.getMessage());
            return 2;
        } catch (FileAlreadyExistsException error) {
            err.printf("Error: CSV file already exists: %s%n", error.getFile());
            return 1;
        } catch (IOException error) {
            err.printf("Error: %s%n", error.getMessage());
            return 1;
        }
    }

    private static Options parseOptions(String[] args) {
        String url = null;
        Path file = null;
        String selector = DEFAULT_SELECTOR;
        int limit = DEFAULT_LIMIT;
        Path csv = null;
        Set<String> provided = new HashSet<>();
        for (int index = 0; index < args.length; index += 2) {
            String option = args[index];
            if (!provided.add(option)) {
                throw new IllegalArgumentException("Repeated option " + option + ".");
            }
            if (index + 1 == args.length || args[index + 1].startsWith("--")
                    || args[index + 1].isBlank()) {
                throw new IllegalArgumentException("Provide a value for " + option + ".");
            }
            String value = args[index + 1];
            switch (option) {
                case "--url" -> url = value;
                case "--file" -> file = Path.of(value);
                case "--selector" -> selector = value;
                case "--limit" -> limit = parseLimit(value);
                case "--csv" -> csv = Path.of(value);
                default -> throw new IllegalArgumentException("Unknown option " + option + ".");
            }
        }
        if (url != null && file != null) {
            throw new IllegalArgumentException("Choose either --url or --file.");
        }
        if (url != null && !isHttpUrl(url)) {
            throw new IllegalArgumentException("--url must be an absolute HTTP or HTTPS URL.");
        }
        return new Options(url == null ? DEFAULT_URL : url, file, selector, limit, csv);
    }

    private static int parseLimit(String value) {
        try {
            int count = Integer.parseInt(value);
            if (count > 0) {
                return count;
            }
        } catch (NumberFormatException ignored) {
            // Use the same message for malformed, out-of-range and non-positive numbers.
        }
        throw new IllegalArgumentException("--limit must be a positive integer.");
    }

    static List<Headline> extractHeadlines(Document page, String selector, int limit) {
        List<Headline> headlines = new ArrayList<>();
        Set<String> seen = new HashSet<>();
        Elements links = page.select(selector);
        for (Element link : links) {
            String title = link.text();
            String url = link.absUrl("href");
            if (!link.normalName().equals("a") || title.isBlank() || !isHttpUrl(url)
                    || !seen.add(url)) {
                continue;
            }
            headlines.add(new Headline(title, url));
            if (headlines.size() == limit) {
                break;
            }
        }
        return headlines;
    }

    private static boolean isHttpUrl(String value) {
        try {
            URI uri = URI.create(value);
            return uri.getHost() != null
                    && ("http".equalsIgnoreCase(uri.getScheme()) || "https".equalsIgnoreCase(uri.getScheme()));
        } catch (IllegalArgumentException ignored) {
            return false;
        }
    }

    static String formatCsv(List<Headline> headlines) {
        StringBuilder csv = new StringBuilder("title,url\r\n");
        for (Headline headline : headlines) {
            csv.append(quote(headline.title())).append(',')
                    .append(quote(headline.url())).append("\r\n");
        }
        return csv.toString();
    }

    private static String quote(String value) {
        return "\"" + value.replace("\"", "\"\"") + "\"";
    }
}
