package com.example.linkextractor

import java.util.concurrent.LinkedBlockingDeque
import java.util.concurrent.TimeUnit

final class TrimmingBlockingQueue[T](capacity: Int):
  require(capacity >= 1, "capacity must be at least 1")

  private val deque = LinkedBlockingDeque[T](capacity)

  def offer(item: T): Unit = synchronized:
    while !deque.offerLast(item) do
      deque.pollFirst()

  def poll(timeout: Long, unit: TimeUnit): Option[T] =
    Option(deque.pollFirst(timeout, unit))

  def isEmpty: Boolean =
    deque.isEmpty
