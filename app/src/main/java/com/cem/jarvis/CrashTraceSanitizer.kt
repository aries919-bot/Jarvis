package com.cem.jarvis

/**
 * Keeps crash diagnostics readable while removing likely credentials and private paths.
 * Pure Kotlin so the redaction rules can be verified by local JVM unit tests.
 */
internal object CrashTraceSanitizer {
    private val appPathPattern =
        Regex("""(?i)/data/(?:user/[^\s)]+|data/[^\s)]+)""")
    private val knownKeyPrefixPattern =
        Regex("""(?<![A-Za-z0-9_-])(?:AIza|sk-|gsk_)[A-Za-z0-9_-]{16,}""")
    private val longKeyPattern =
        Regex("""(?=[A-Za-z0-9_-]*\d)[A-Za-z0-9_-]{24,}""")
    private val bearerPattern =
        Regex("""(?i)\bBearer\s+[A-Za-z0-9._-]{12,}""")
    private val querySecretPattern =
        Regex("""(?i)([?&](?:api[_-]?key|apikey|token|access_token|key|secret)=)[^&\s]+""")
    private val emailPattern =
        Regex("""[\w.+-]+@[\w-]+\.[\w.-]+""")
    private val tcknPattern =
        Regex("""(?<![\p{L}\d])([1-9]\d{10})(?![\p{L}\d])""")

    fun sanitizeCrashStackTrace(stackTrace: String): String {
        val masked = stackTrace
            .replace(appPathPattern, "[APP_PATH]")
            .replace(bearerPattern, "Bearer [REDACTED_KEY]")
            .replace(querySecretPattern, "$1[REDACTED_KEY]")
            .replace(knownKeyPrefixPattern, "[REDACTED_KEY]")
            .replace(longKeyPattern, "[REDACTED_KEY]")
            .replace(emailPattern, "[REDACTED_EMAIL]")
        return tcknPattern.replace(masked) { match ->
            if (Privacy.isValidTckn(match.groupValues[1])) "[REDACTED_ID]" else match.value
        }
    }
}
