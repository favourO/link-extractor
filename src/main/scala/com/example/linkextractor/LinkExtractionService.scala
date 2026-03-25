package com.example.linkextractor

import java.util.concurrent.ConcurrentLinkedQueue
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import scala.concurrent.Await
import scala.concurrent.ExecutionContext
import scala.concurrent.Future
import scala.jdk.CollectionConverters.*
import scala.util.control.NonFatal

final class LinkExtractionService(
    markupFetcher: MarkupFetcher,
    htmlLinkExtractor: HtmlLinkExtractor,
    settings: ProcessingSettings = ProcessingSettings.default
):
  def process(
      urls: List[String],
      queueCapacity: Int,
      fetchExecutionContext: ExecutionContext,
      consumerExecutionContext: ExecutionContext
  ): List[ExtractionResult] =
    val queue = TrimmingBlockingQueue[FetchResult](queueCapacity)
    val producerFinished = AtomicBoolean(false)
    val results = ConcurrentLinkedQueue[ExtractionResult]()

    val consumer =
      given ExecutionContext = consumerExecutionContext
      Future {
        consume(queue, producerFinished, results)
      }

    val producers =
      given ExecutionContext = fetchExecutionContext
      Future.sequence(
        urls.map(url =>
          Future {
            queue.offer(safeFetch(url))
          }
        )
      )

    try
      Await.result(producers, settings.producerCompletionTimeout)
    finally
      producerFinished.set(true)

    Await.result(consumer, settings.consumerCompletionTimeout)
    results.asScala.toList

  private def consume(
      queue: TrimmingBlockingQueue[FetchResult],
      producerFinished: AtomicBoolean,
      results: ConcurrentLinkedQueue[ExtractionResult]
  ): Unit =
    while !producerFinished.get() || !queue.isEmpty do
      queue.poll(settings.queuePollInterval.toMillis, TimeUnit.MILLISECONDS) match
        case None =>
          ()

        case Some(fetchResult) if !fetchResult.isSuccess =>
          results.add(ExtractionResult.failure(fetchResult.sourceUrl, fetchResult.errorMessage.getOrElse("Unknown fetch error")))

        case Some(fetchResult) =>
          val result =
            try
              val links = htmlLinkExtractor.extractLinks(fetchResult.html.getOrElse(""))
              ExtractionResult.success(fetchResult.sourceUrl, links)
            catch
              case NonFatal(exception) =>
                ExtractionResult.failure(fetchResult.sourceUrl, s"Parse error: ${exception.getMessage}")

          results.add(result)

  private def safeFetch(url: String): FetchResult =
    try
      markupFetcher.fetch(url)
    catch
      case NonFatal(exception) =>
        FetchResult.failure(url, s"Unexpected fetch error: ${exception.getMessage}")
