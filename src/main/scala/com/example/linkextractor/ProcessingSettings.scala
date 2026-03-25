package com.example.linkextractor

import scala.concurrent.duration.Duration
import scala.concurrent.duration.DurationInt

final case class ProcessingSettings(
    queuePollInterval: Duration,
    producerCompletionTimeout: Duration,
    consumerCompletionTimeout: Duration
)

object ProcessingSettings:
  val default: ProcessingSettings =
    ProcessingSettings(
      queuePollInterval = 100.millis,
      producerCompletionTimeout = 5.minutes,
      consumerCompletionTimeout = 5.minutes
    )
