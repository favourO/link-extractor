package com.example.linkextractor

trait MarkupFetcher:
  def fetch(url: String): FetchResult
