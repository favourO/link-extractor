package com.example.linkextractor

object ResultPrinter:
  def print(result: ExtractionResult): Unit =
    println(s"URL: ${result.sourceUrl}")
    result.errorMessage match
      case Some(error) =>
        println(s"ERROR: $error")
        println()

      case None if result.hyperlinks.isEmpty =>
        println("LINKS: <none>")
        println()

      case None =>
        println("LINKS:")
        result.hyperlinks.foreach(link => println(s"  - $link"))
        println()
