# Java Web Scraper

Extract headlines and links from a public HTML page or a local file. The default selector reads the Hacker News front page, and the bundled HTML fixture lets you demo the same workflow offline.

## Architecture

```text
HTTP URL or local HTML -> jsoup document -> CSS-selected anchors
                        -> unique HTTP(S) title and URL pairs
                        -> terminal output and optional UTF-8 CSV
```

The CLI uses Java 17+, jsoup, Maven, and JUnit. It keeps the original Hacker News selector, resolves relative links, preserves document order, and caps the output at the requested number of unique links. The network request has a 10-second timeout. Maven builds a runnable JAR with jsoup included.

## Build and run

Install JDK 17 or later and Maven 3.9. Run these commands from the project directory in PowerShell.

```powershell
mvn package
java -jar .\target\java-web-scraper.jar --file .\examples\headlines.html
java -jar .\target\java-web-scraper.jar --limit 5
```

The offline fixture returns three example headlines. The live command fetches [Hacker News](https://news.ycombinator.com/) and prints up to five current headlines.

```powershell
java -jar .\target\java-web-scraper.jar --file .\examples\headlines.html --limit 2 --csv .\headlines.csv
java -jar .\target\java-web-scraper.jar --help
mvn test
```

The CSV export creates a new file with `title` and `url` columns. Use `--url` for another HTTP(S) page and `--selector` for its headline links. Local fixtures can use a `<base>` element to resolve relative URLs.

## Limits

The scraper reads one page per run and works with links present in the returned HTML. JavaScript-rendered content, pagination, and site-specific login flows are outside its scope. Changes to a site's HTML can require a different CSS selector. The offline fixture contains synthetic headlines and example domains.

See the [Java and jsoup walkthrough](docs/WALKTHROUGH.md) for examples of HTML parsing, CSS selectors, exception handling, and CSV escaping. The [manual tests and screenshot instructions](docs/TESTING.md) cover the packaged JAR and both data sources.

Original project by Hashni Kavindhya.

## Layout and verified results

- `scr/WebScraper.java` handles options, extraction, and CSV output.
- `examples/` contains reproducible offline input.
- `src/test/java/` contains seven JUnit tests.
- `pom.xml` pins dependencies, executes tests, and builds the runnable JAR.

Maven built successfully and all seven tests passed. The packaged JAR returned three fixture headlines and previously returned three live Hacker News headlines. For a larger version, use an official feed when available and keep any recurring jobs within the source's access and request limits.
