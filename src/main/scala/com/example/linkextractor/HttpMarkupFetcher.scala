package com.example.linkextractor

import java.io.IOException
import java.net.URI
import java.net.URISyntaxException
import java.net.http.HttpClient
import java.net.http.HttpRequest
import java.net.http.HttpResponse
import java.net.http.HttpTimeoutException
import java.time.Duration

final class HttpMarkupFetcher(connectTimeout: Duration, requestTimeout: Duration) extends MarkupFetcher:
  private val httpClient = HttpClient.newBuilder()
    .followRedirects(HttpClient.Redirect.NORMAL)
    .connectTimeout(connectTimeout)
    .build()

  override def fetch(url: String): FetchResult =
    try
      val uri = validateUri(url)
      val request = HttpRequest.newBuilder()
        .uri(uri)
        .timeout(requestTimeout)
        .header("User-Agent", "link-extractor/1.0")
        .GET()
        .build()

      val response = httpClient.send(request, HttpResponse.BodyHandlers.ofString())
      if response.statusCode() >= 400 then
        FetchResult.failure(url, s"HTTP ${response.statusCode()}")
      else
        FetchResult.success(url, response.body())
    catch
      case exception: URISyntaxException =>
        FetchResult.failure(url, s"Invalid URL: ${exception.getMessage}")
      case exception: IllegalArgumentException =>
        FetchResult.failure(url, s"Invalid URL: ${exception.getMessage}")
      case _: HttpTimeoutException =>
        FetchResult.failure(url, "Request timed out")
      case exception: IOException =>
        FetchResult.failure(url, s"I/O error: ${exception.getMessage}")
      case _: InterruptedException =>
        Thread.currentThread().interrupt()
        FetchResult.failure(url, "Interrupted while fetching")

  private def validateUri(url: String): URI =
    val uri = URI(url)
    val scheme = Option(uri.getScheme).map(_.toLowerCase)

    if scheme.forall(s => s != "http" && s != "https") then
      throw IllegalArgumentException("Only http and https URLs are supported")

    if uri.getHost == null || uri.getHost.isBlank then
      throw IllegalArgumentException("URL must include a valid host")

    uri
