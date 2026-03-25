package com.example.linkextractor

import java.io.IOException
import java.io.StringReader
import java.io.UncheckedIOException
import javax.swing.text.MutableAttributeSet
import javax.swing.text.html.HTML
import javax.swing.text.html.HTMLEditorKit
import javax.swing.text.html.parser.ParserDelegator
import scala.collection.mutable.ListBuffer

final class HtmlLinkExtractor:
  def extractLinks(html: String): List[String] =
    val links = ListBuffer.empty[String]
    val callback = new HTMLEditorKit.ParserCallback:
      override def handleStartTag(tag: HTML.Tag, attributes: MutableAttributeSet, position: Int): Unit =
        collectHref(tag, attributes, links)

      override def handleSimpleTag(tag: HTML.Tag, attributes: MutableAttributeSet, position: Int): Unit =
        collectHref(tag, attributes, links)

    try
      new ParserDelegator().parse(new StringReader(html), callback, true)
      links.toList
    catch
      case exception: IOException =>
        throw UncheckedIOException("Failed to parse HTML", exception)

  private def collectHref(
      tag: HTML.Tag,
      attributes: MutableAttributeSet,
      links: ListBuffer[String]
  ): Unit =
    if tag == HTML.Tag.A then
      Option(attributes.getAttribute(HTML.Attribute.HREF))
        .map(_.toString.trim)
        .filter(_.nonEmpty)
        .foreach(links += _)
