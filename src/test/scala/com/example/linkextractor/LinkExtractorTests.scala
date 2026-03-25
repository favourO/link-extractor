package com.example.linkextractor

import java.nio.charset.StandardCharsets
import java.nio.file.Files
import java.nio.file.Path
import java.util.concurrent.Executors
import scala.concurrent.ExecutionContext

object LinkExtractorTests:
  def main(args: Array[String]): Unit =
    testHtmlParsingExtractsLinksFromRealTwitterHtml()
    testHtmlParsingExtractsLinksFromRealLinkedInHtml()
    testHtmlParsingExtractsLinksFromRealGoogleHtml()
    testQueueDropsOldestEntriesWhenFull()
    testConfigRejectsNonPositiveWorkerCount()
    testFetcherRejectsUnsupportedSchemes()
    testServiceProcessesFetchFailuresIndependently()
    testServiceParsesEachSuccessfulResponse()
    println("All tests passed.")

  private def testHtmlParsingExtractsLinksFromRealTwitterHtml(): Unit =
    val extractor = HtmlLinkExtractor()
    val links = extractor.extractLinks(readFixture("twitter.html"))

    assertTrue(links.nonEmpty, "extractor should find hyperlinks in the Twitter fixture")
    assertContains(links, "https://x.com/tos", "extractor should include real absolute links from Twitter")
    assertContains(links, "https://x.com/privacy", "extractor should include privacy links from Twitter")
    assertContains(links, "https://help.x.com/using-x/x-supported-browsers", "extractor should include help links from Twitter")

  private def testHtmlParsingExtractsLinksFromRealLinkedInHtml(): Unit =
    val extractor = HtmlLinkExtractor()
    val links = extractor.extractLinks(readFixture("linkedin.html"))

    assertTrue(links.nonEmpty, "extractor should find hyperlinks in the LinkedIn fixture")
    assertContains(links, "#main-content", "extractor should include in-page anchors from LinkedIn")
    assertContains(links, "https://www.linkedin.com/legal/cookie-policy", "extractor should include legal links from LinkedIn")
    assertContains(links, "/?trk=guest_homepage-basic_nav-header-logo", "extractor should include relative navigation links from LinkedIn")

  private def testHtmlParsingExtractsLinksFromRealGoogleHtml(): Unit =
    val extractor = HtmlLinkExtractor()
    val links = extractor.extractLinks(readFixture("google.html"))

    assertTrue(links.nonEmpty, "extractor should find hyperlinks in the Google fixture")
    assertContains(links, "https://mail.google.com/mail/&ogbl", "extractor should include Google mail link")
    assertContains(links, "/advanced_search?hl=en-GB&authuser=0", "extractor should include relative links from Google")
    assertContains(links, "/intl/en/policies/privacy/", "extractor should include policy links from Google")

  private def testQueueDropsOldestEntriesWhenFull(): Unit =
    val queue = TrimmingBlockingQueue[Int](2)
    queue.offer(1)
    queue.offer(2)
    queue.offer(3)

    val first = queue.poll(1L, java.util.concurrent.TimeUnit.SECONDS)
    val second = queue.poll(1L, java.util.concurrent.TimeUnit.SECONDS)

    assertEquals(Some(2), first, "oldest entry should be trimmed first")
    assertEquals(Some(3), second, "newest entries should remain after trimming")

  private def testConfigRejectsNonPositiveWorkerCount(): Unit =
    intercept[IllegalArgumentException] {
      AppConfig.parse(List("--workers", "0", "https://example.com"))
    }

  private def testFetcherRejectsUnsupportedSchemes(): Unit =
    val fetcher = HttpMarkupFetcher(java.time.Duration.ofSeconds(1), java.time.Duration.ofSeconds(1))
    val result = fetcher.fetch("ftp://example.com")

    assertFalse(result.isSuccess, "unsupported schemes should be rejected")
    assertEquals(
      Some("Invalid URL: Only http and https URLs are supported"),
      result.errorMessage,
      "fetcher should return a clear validation message"
    )

  private def testServiceProcessesFetchFailuresIndependently(): Unit =
    val fetcher = new MarkupFetcher:
      override def fetch(url: String): FetchResult =
        url match
          case "https://bad" => FetchResult.failure(url, "boom")
          case _             => FetchResult.success(url, """<a href="https://ok">ok</a>""")

    val results = withExecutionContexts { (fetchEc, consumerEc) =>
      LinkExtractionService(fetcher, HtmlLinkExtractor())
        .process(List("https://good", "https://bad"), queueCapacity = 10, fetchEc, consumerEc)
    }

    val badResult = findByUrl(results, "https://bad")
    val goodResult = findByUrl(results, "https://good")

    assertFalse(badResult.isSuccess, "failing fetch should stay isolated")
    assertEquals(Some("boom"), badResult.errorMessage, "failure reason should be preserved")
    assertEquals(List("https://ok"), goodResult.hyperlinks, "successful fetch should still be processed")

  private def testServiceParsesEachSuccessfulResponse(): Unit =
    val pages = Map(
      "https://one" -> """<a href="https://a">a</a><a href="https://b">b</a>""",
      "https://two" -> """<html><body>No links here</body></html>"""
    )

    val fetcher = new MarkupFetcher:
      override def fetch(url: String): FetchResult =
        FetchResult.success(url, pages(url))

    val results = withExecutionContexts { (fetchEc, consumerEc) =>
      LinkExtractionService(fetcher, HtmlLinkExtractor())
        .process(List("https://one", "https://two"), queueCapacity = 10, fetchEc, consumerEc)
    }

    assertEquals(
      List("https://a", "https://b"),
      findByUrl(results, "https://one").hyperlinks,
      "all links should be extracted from successful pages"
    )
    assertEquals(
      Nil,
      findByUrl(results, "https://two").hyperlinks,
      "pages without links should produce an empty list"
    )

  private def withExecutionContexts[T](run: (ExecutionContext, ExecutionContext) => T): T =
    val fetchPool = Executors.newFixedThreadPool(2)
    val consumerPool = Executors.newSingleThreadExecutor()
    val fetchEc = ExecutionContext.fromExecutorService(fetchPool)
    val consumerEc = ExecutionContext.fromExecutorService(consumerPool)

    try run(fetchEc, consumerEc)
    finally
      fetchEc.shutdown()
      consumerEc.shutdown()

  private def findByUrl(results: List[ExtractionResult], url: String): ExtractionResult =
    results.find(_.sourceUrl == url).getOrElse {
      throw AssertionError(s"Missing result for $url")
    }

  private def assertEquals[T](expected: T, actual: T, message: String): Unit =
    if expected != actual then
      throw AssertionError(s"$message Expected: $expected Actual: $actual")

  private def assertFalse(value: Boolean, message: String): Unit =
    if value then
      throw AssertionError(message)

  private def assertTrue(value: Boolean, message: String): Unit =
    if !value then
      throw AssertionError(message)

  private def assertContains(values: List[String], expected: String, message: String): Unit =
    if !values.contains(expected) then
      throw AssertionError(s"$message Missing: $expected")

  private def intercept[T <: Throwable](run: => Unit)(using manifest: Manifest[T]): Unit =
    try
      run
      throw AssertionError(s"Expected exception ${manifest.runtimeClass.getName}")
    catch
      case exception: Throwable if manifest.runtimeClass.isInstance(exception) =>
        ()

  private def readFixture(fileName: String): String =
    val path = Path.of("src", "test", "resources", "fixtures", fileName)
    Files.readString(path, StandardCharsets.UTF_8)
