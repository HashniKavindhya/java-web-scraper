# Manual testing

Use PowerShell in the project directory. Install JDK 17 or later and Maven 3.9 first.

## 1. Build and run the automated tests

```powershell
java -version
mvn -version
mvn package
```

Expect seven tests, zero failures and errors, and `BUILD SUCCESS`. The build should produce `target\java-web-scraper.jar`.

## 2. Run the offline demo

```powershell
$jar = '.\target\java-web-scraper.jar'
java -jar $jar --file .\examples\headlines.html
```

Expected output.

```text
Headlines found: 3
 1. Build a faster CLI
    https://example.org/stories/cli
 2. Parsing CSV, the "boring" way
    https://example.net/csv
 3. Try offline HTML parsing
    https://example.org/stories/local
```

The fixture includes a duplicate link, a contact link, and an empty title. The output contains only the three unique article links.

## 3. Export and inspect a CSV

```powershell
$run = (New-Item -ItemType Directory (Join-Path ([System.IO.Path]::GetTempPath()) ("scraper-demo-" + [guid]::NewGuid()))).FullName
$csv = Join-Path $run 'headlines.csv'
java -jar $jar --file .\examples\headlines.html --limit 2 --csv $csv
Get-Content $csv
```

Expect `Headlines found: 2`, a line with the CSV path, and these three rows.

```csv
title,url
"Build a faster CLI","https://example.org/stories/cli"
"Parsing CSV, the ""boring"" way","https://example.net/csv"
```

## 4. Check valid and invalid options

```powershell
java -jar $jar --file .\examples\headlines.html --selector '.missing'
$LASTEXITCODE
java -jar $jar --file .\examples\headlines.html --limit 0
$LASTEXITCODE
java -jar $jar --file .\examples\headlines.html --csv $csv
$LASTEXITCODE
```

Expect zero headlines and exit code `0` for the first run. The invalid limit should print `--limit must be a positive integer.` and return `2`. The existing CSV should produce an error with its filename and exit code `1`. Use `Get-Content $csv` to confirm the original two entries are still present.

## 5. Try the live source

```powershell
java -jar $jar --limit 3
```

With Internet access and the current page structure, expect `Headlines found: 3` and three title and URL pairs. The actual headlines change. If the network request fails, use the offline command from step 2 to verify the parser independently.

## 6. Compare CSS selectors

```powershell
java -jar $jar --file .\examples\headlines.html --selector 'main .titleline > a[href]' --limit 1
java -jar $jar --file .\examples\headlines.html --selector '['
$LASTEXITCODE
```

The first selector prints `Headlines found: 1` and `Build a faster CLI` with its link. The malformed selector prints an error and a help hint, then returns exit code `2`.

## Portfolio screenshots

1. Enlarge the terminal font until the title and URL lines are readable. Run the offline command from step 2. Capture the command and its three results with Win+Shift+S, then save as `java-scraper-offline.png`.
2. Run the export command from step 3 with a new filename. Capture the two data rows and `title,url` header from `Get-Content $csv`. Keep both quotes around `boring` visible and save as `java-scraper-csv.png`.
3. For a test screenshot, run `mvn test` and include the test count and `BUILD SUCCESS` in the same crop. Crop personal paths and use the synthetic fixture output for a stable portfolio demo.

Start PowerShell and run `Set-Location 'D:\DeveloperPortfolio\05-other-projects\java-web-scraper'`. Open the screenshots folder at `D:\DeveloperPortfolio\portfolio-screenshots\java\` and save the named files there. The fixture and tests were executed. Capture the screenshots and rerun the live example locally if you need current headlines. If Maven is missing from PATH, use the full path to an installed `mvn.cmd`.
