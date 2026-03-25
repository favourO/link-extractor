# Web Link Extractor

A Scala 3 producer/consumer CLI that fetches HTML from a list of URLs and extracts hyperlinks from each page.

## Why this shape

The brief asked for concurrent producer/consumer behaviour, error isolation, tests, and practical operational thinking. This implementation stays close to that:

- `HttpMarkupFetcher` fetches pages concurrently using the JDK `HttpClient`.
- `LinkExtractionService` runs producers and the consumer concurrently with separate execution contexts.
- `TrimmingBlockingQueue` enforces a hard queue bound and drops the oldest entries if the queue is full.
- `HtmlLinkExtractor` uses the JDK HTML parser to extract anchor `href` values.
- Errors are recorded per URL so one bad fetch or parse does not stop the pipeline.

## Assumptions

- Input URLs can come from a file, command line arguments, or both.
- Output goes to standard output, grouped by source URL.
- The queue-trimming bonus is implemented as "drop oldest entry when full" to keep recent work flowing under pressure.
- Relative links are emitted as-is. Resolving them against the source URL would be a reasonable next step if required.
- The implementation deliberately avoids third-party libraries so the concurrency and error-handling choices remain easy to inspect.

## Project structure

- `src/main/scala/com/example/linkextractor`: application code
- `src/test/scala/com/example/linkextractor`: lightweight test harness

## Run

Short commands:

With the repo wrapper for `sbt`:

```bash
./run-sbt --file urls.txt --workers 8 --queue-size 50
```

With the repo wrapper for `scala-cli`:

```bash
./run https://example.com https://openai.com
```

Use a file:

```bash
./run --file urls.txt --workers 8 --queue-size 50
```

Original commands:

With `sbt`:

```bash
sbt "run --file urls.txt --workers 8 --queue-size 50"
```

With `scala-cli`:

```bash
COURSIER_CACHE=$PWD/.coursier XDG_CACHE_HOME=$PWD/.cache scala-cli run . -- https://example.com https://openai.com
```

Use a file:

```bash
COURSIER_CACHE=$PWD/.coursier XDG_CACHE_HOME=$PWD/.cache scala-cli run . -- --file urls.txt --workers 8 --queue-size 50
```

## Test

Single command:

```bash
./test
```

With `sbt`:

```bash
sbt "Test / runMain com.example.linkextractor.LinkExtractorTests"
```

With `scala-cli`:

```bash
COURSIER_CACHE=$PWD/.coursier XDG_CACHE_HOME=$PWD/.cache scala-cli run src/test/scala/com/example/linkextractor/LinkExtractorTests.scala src/main/scala/com/example/linkextractor/*.scala --main-class com.example.linkextractor.LinkExtractorTests
```

## Notes for reviewers

- This solution is intentionally Scala-first because the target role is Scala-heavy.
- If this were being evolved into a production service, the next changes I would consider are relative URL resolution, retry/backoff policy, stage-level metrics, structured output, and replacing the ad hoc runtime wiring with a streaming/concurrency toolkit.
