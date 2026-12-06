# Java web scraper walkthrough

The scraper turns HTML from a URL or local file into a list of headline titles and absolute links. Work through the examples from [WebScraper.java](../scr/WebScraper.java) and use the supplied [HTML fixture](../examples/headlines.html) to reproduce them offline.

## Java and Maven

Java compiles `WebScraper.java` into bytecode. Maven's `package` lifecycle compiles it for Java 17, runs the JUnit tests through Surefire, and uses the Shade plugin to bundle jsoup into an executable JAR. The JAR manifest names `WebScraper` as the main class. `main(String[] args)` delegates to `run`, which accepts its output streams so tests can assert the exact result without starting a new JVM.

A Java record holds a parsed headline. The compiler supplies its constructor, accessors, and value equality. This lets the extractor and tests work with named fields instead of string arrays.

```java
record Headline(String title, String url) {}
var headline = new Headline("Build a faster CLI", "https://example.org/stories/cli");
System.out.println(headline.title()); // Build a faster CLI
```

## Load the HTML with jsoup

`Jsoup.connect(url).timeout(REQUEST_TIMEOUT_MS).get()` issues a request and parses the response into a `Document`. The local equivalent, `Jsoup.parse(file, null, "")`, reads a file and can honor its declared charset and HTML base URL. Both sources produce the same document representation, so extraction can reuse the same function. The parser reads the HTML returned by the server and supports offline HTML fixtures.

## Select links with CSS

HTML is a tree of elements. `.titleline > a` selects an anchor that is a direct child of an element with class `titleline`. The selector `.titleline a` also matches anchors nested inside wrappers. `a[href]` matches any anchor with an `href` attribute and is usually too broad for a headline list.

```html
<base href="https://example.org/">
<p class="titleline"><a href="/stories/cli">Build a faster CLI</a></p>
<p class="titleline"><span><a href="/nested">A nested link</a></span></p>
```

For `.titleline > a`, jsoup returns the first anchor. `link.text()` yields `Build a faster CLI`. `link.absUrl("href")` combines the relative path and the base URL as `https://example.org/stories/cli`.

## Extract unique headlines

`extractHeadlines(document, selector, limit)` walks the matches in document order. It collects entries with visible text and a valid HTTP or HTTPS link. A `HashSet` tracks URLs it already saw. The list preserves the first occurrence of each link, and the limit applies after filtering and deduplication.

```java
var page = Jsoup.parse("""
    <a class="story" href="/one">First</a>
    <a class="story" href="/one">Duplicate</a>
    <a class="story" href="/two">Second</a>
    """, "https://example.org/");
var results = WebScraper.extractHeadlines(page, "a.story", 2);
// First -> https://example.org/one
// Second -> https://example.org/two
```

## Handle errors at the command boundary

`parseOptions` validates the input source, requires a positive integer limit, and rejects repeated or unknown options. An invalid option or CSS selector returns exit code `2` with a usage hint. An I/O failure such as an unreadable file, failed request, or existing CSV returns exit code `1`. A valid selector with no matches returns `0` and prints `Headlines found: 0`. This distinction lets scripts tell an empty result from a failed run.

## Export CSV safely

`formatCsv` builds a header and quotes both fields. The helper doubles any literal quote inside a field so the title stays in one column even when it contains a comma or quotes. `Files.writeString` writes UTF-8 with `CREATE_NEW`, so an existing path produces an error and preserves the previous file.

```text
Original title    Parsing CSV, the "boring" way
CSV field         "Parsing CSV, the ""boring"" way"
```

Run the examples and check exit codes in [TESTING.md](TESTING.md).

## Trace the request and the HTML tree

An HTTP request sends a method, URL, and headers. A response supplies a status code, headers such as the content type, and a body. A successful response usually has a 2xx status. Timeouts, HTTP errors, and unsupported content can produce exceptions. The live scraper sets a user agent and a 10-second timeout. The offline command feeds saved HTML into the same extractor.

HTML represents nested elements such as a heading with an anchor inside it. jsoup turns those elements into a tree of `Element` objects. Traversing the tree with CSS selectors lets the parser use structure even when spacing or line breaks change.

## Object-oriented concepts in this project

- `WebScraper` groups the program behavior. Its private constructor prevents meaningless instances of this static utility class.
- `Headline` encapsulates a title and URL in an immutable value. Its generated accessors and value equality make test assertions concise.
- `Options` groups validated CLI settings. `run` orchestrates file or network I/O, while `extractHeadlines` and `formatCsv` can be exercised with in-memory values.

```java
// Construct an in-memory document with a base URL for relative hrefs.
var page = Jsoup.parse("<a class='story' href='/news'>One story</a>",
        "https://example.org/");
// Reuse the production extraction logic without an HTTP request.
var rows = WebScraper.extractHeadlines(page, ".story", 10);
// Format the same value objects that the CLI prints and saves.
var csv = WebScraper.formatCsv(rows);
```

## Maven dependencies and JUnit

The POM pins jsoup as an application dependency and JUnit as a test-scoped dependency. Surefire discovers `@Test` methods. The tests use a known HTML fixture and temporary output files so they can check selectors, missing files, exit codes, deduplication, and escaped CSV deterministically. The Shade plugin packages jsoup with the application's compiled classes and writes the main class into the manifest. This enables `java -jar target/java-web-scraper.jar`.

## Ethical scraping

Read the source's terms and robots.txt before sending automated requests. Favor an official API when available, identify the client accurately, and keep requests small and infrequent. Respect access restrictions and retry instructions such as HTTP 429 and Retry-After. The result limit caps headlines extracted from a page. Request frequency depends on how often the command is invoked. Use the bundled fixture for repeated development tests.
