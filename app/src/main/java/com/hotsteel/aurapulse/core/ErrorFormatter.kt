package com.hotsteel.aurapulse.core

/** Sanitizes an exception message for single-line UI display without leaking stack traces. */
object ErrorFormatter {
  fun safeMessage(error: Throwable, maxLength: Int = 200): String =
    (error.cause?.localizedMessage ?: error.localizedMessage ?: error.javaClass.simpleName)
      .replace(Regex("[\\r\\n]+"), " ")
      .take(maxLength)
}
