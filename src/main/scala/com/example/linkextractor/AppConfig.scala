package com.example.linkextractor

import java.nio.file.Files
import java.nio.file.Path
import java.time.Duration
import scala.util.Try
import scala.jdk.CollectionConverters.*

final case class AppConfig(
    urls: List[String],
    workers: Int,
    queueSize: Int,
    connectTimeout: Duration,
    requestTimeout: Duration
)

object AppConfig:
  def parse(args: List[String]): AppConfig =
    @annotation.tailrec
    def loop(
        remaining: List[String],
        filePath: Option[Path],
        workers: Int,
        queueSize: Int,
        connectTimeout: Duration,
        requestTimeout: Duration,
        cliUrls: List[String]
    ): AppConfig =
      remaining match
        case Nil =>
          val fileUrls = filePath.toList.flatMap(readUrls)
          val urls = fileUrls ++ cliUrls.reverse
          if urls.isEmpty then
            throw IllegalArgumentException(usage)

          validate(AppConfig(urls, workers, queueSize, connectTimeout, requestTimeout))

        case "--file" :: value :: tail =>
          loop(tail, Some(Path.of(value)), workers, queueSize, connectTimeout, requestTimeout, cliUrls)

        case "--workers" :: value :: tail =>
          loop(
            tail,
            filePath,
            parsePositiveInt(value, "--workers"),
            queueSize,
            connectTimeout,
            requestTimeout,
            cliUrls
          )

        case "--queue-size" :: value :: tail =>
          loop(
            tail,
            filePath,
            workers,
            parsePositiveInt(value, "--queue-size"),
            connectTimeout,
            requestTimeout,
            cliUrls
          )

        case "--connect-timeout-ms" :: value :: tail =>
          loop(
            tail,
            filePath,
            workers,
            queueSize,
            Duration.ofMillis(parsePositiveLong(value, "--connect-timeout-ms")),
            requestTimeout,
            cliUrls
          )

        case "--request-timeout-ms" :: value :: tail =>
          loop(
            tail,
            filePath,
            workers,
            queueSize,
            connectTimeout,
            Duration.ofMillis(parsePositiveLong(value, "--request-timeout-ms")),
            cliUrls
          )

        case "--help" :: _ =>
          throw IllegalArgumentException(usage)

        case option :: Nil if option.startsWith("--") =>
          throw IllegalArgumentException(s"Missing value for $option")

        case value :: tail =>
          loop(tail, filePath, workers, queueSize, connectTimeout, requestTimeout, value :: cliUrls)

    loop(
      remaining = args,
      filePath = None,
      workers = 4,
      queueSize = 100,
      connectTimeout = Duration.ofSeconds(5),
      requestTimeout = Duration.ofSeconds(10),
      cliUrls = Nil
    )

  private def readUrls(path: Path): List[String] =
    if !Files.exists(path) then
      throw IllegalArgumentException(s"Input file does not exist: $path")
    if !Files.isReadable(path) then
      throw IllegalArgumentException(s"Input file is not readable: $path")

    Files.readAllLines(path).asScala.toList
      .map(_.trim)
      .filter(line => line.nonEmpty && !line.startsWith("#"))

  private def validate(config: AppConfig): AppConfig =
    requirePositive(config.workers, "--workers")
    requirePositive(config.queueSize, "--queue-size")
    requirePositiveDuration(config.connectTimeout, "--connect-timeout-ms")
    requirePositiveDuration(config.requestTimeout, "--request-timeout-ms")
    config

  private def parsePositiveInt(value: String, optionName: String): Int =
    Try(value.toInt).toOption match
      case Some(parsed) if parsed > 0 => parsed
      case _                          => throw IllegalArgumentException(s"$optionName must be a positive integer")

  private def parsePositiveLong(value: String, optionName: String): Long =
    Try(value.toLong).toOption match
      case Some(parsed) if parsed > 0L => parsed
      case _                           => throw IllegalArgumentException(s"$optionName must be a positive integer")

  private def requirePositive(value: Int, optionName: String): Unit =
    if value <= 0 then
      throw IllegalArgumentException(s"$optionName must be greater than zero")

  private def requirePositiveDuration(value: Duration, optionName: String): Unit =
    if value.isZero || value.isNegative then
      throw IllegalArgumentException(s"$optionName must be greater than zero")

  val usage: String =
    """Usage:
      |  scala-cli run . -- [--file urls.txt] [--workers N] [--queue-size N] [--connect-timeout-ms N] [--request-timeout-ms N] <url>...
      |
      |Examples:
      |  scala-cli run . -- https://example.com https://openai.com
      |  scala-cli run . -- --file urls.txt --workers 8 --queue-size 50
      |""".stripMargin
