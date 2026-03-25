package com.example.linkextractor

import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import scala.concurrent.ExecutionContext

object LinkExtractorApp:
  def main(args: Array[String]): Unit =
    val config =
      try AppConfig.parse(args.toList)
      catch
        case exception: IllegalArgumentException =>
          Console.err.println(exception.getMessage)
          sys.exit(1)

    val fetchPool = Executors.newFixedThreadPool(config.workers)
    val consumerPool = Executors.newSingleThreadExecutor()

    val fetchExecutionContext: ExecutionContext = ExecutionContext.fromExecutorService(fetchPool)
    val consumerExecutionContext: ExecutionContext = ExecutionContext.fromExecutorService(consumerPool)

    try
      val service = LinkExtractionService(
        HttpMarkupFetcher(config.connectTimeout, config.requestTimeout),
        HtmlLinkExtractor(),
        ProcessingSettings.default
      )

      service.process(config.urls, config.queueSize, fetchExecutionContext, consumerExecutionContext)
        .sortBy(_.sourceUrl)
        .foreach(ResultPrinter.print)
    catch
      case exception: InterruptedException =>
        Thread.currentThread().interrupt()
        Console.err.println(s"Execution interrupted: ${exception.getMessage}")
        sys.exit(1)
      case exception: Exception =>
        Console.err.println(s"Application failed: ${exception.getMessage}")
        sys.exit(1)
    finally
      shutdown(fetchPool, "fetch")
      shutdown(consumerPool, "consumer")

  private def shutdown(executor: ExecutorService, name: String): Unit =
    executor.shutdown()
    if !executor.awaitTermination(5L, TimeUnit.SECONDS) then
      executor.shutdownNow()
      if !executor.awaitTermination(5L, TimeUnit.SECONDS) then
        Console.err.println(s"Failed to stop $name executor cleanly")
