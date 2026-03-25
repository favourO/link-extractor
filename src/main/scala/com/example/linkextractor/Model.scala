package com.example.linkextractor

final case class FetchResult(sourceUrl: String, html: Option[String], errorMessage: Option[String]):
  def isSuccess: Boolean = errorMessage.isEmpty

object FetchResult:
  def success(sourceUrl: String, html: String): FetchResult =
    FetchResult(sourceUrl, Some(html), None)

  def failure(sourceUrl: String, errorMessage: String): FetchResult =
    FetchResult(sourceUrl, None, Some(errorMessage))

final case class ExtractionResult(sourceUrl: String, hyperlinks: List[String], errorMessage: Option[String]):
  def isSuccess: Boolean = errorMessage.isEmpty

object ExtractionResult:
  def success(sourceUrl: String, hyperlinks: List[String]): ExtractionResult =
    ExtractionResult(sourceUrl, hyperlinks, None)

  def failure(sourceUrl: String, errorMessage: String): ExtractionResult =
    ExtractionResult(sourceUrl, Nil, Some(errorMessage))
