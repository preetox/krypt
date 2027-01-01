package dev.krypt.browser

import dev.krypt.core.common.ParsedInput
import dev.krypt.core.common.SearchEngine
import dev.krypt.core.common.parseInput as kotlinParseInput
import dev.krypt.core.common.sanitizeExternalUrl as kotlinSanitizeExternalUrl
import uniffi.krypt_ffi.coreInfo
import uniffi.krypt_ffi.parseInput as rustParseInput
import uniffi.krypt_ffi.sanitizeExternalUrl as rustSanitizeExternalUrl

/**
 * Safe bridge to the UniFFI-generated Rust core (`libkrypt_ffi.so`).
 * Generated bindings live in `app/build/generated/uniffi/kotlin` and are never
 * edited by hand. Falls back cleanly to Kotlin only if the native library is
 * unavailable (e.g., host JVM unit tests).
 */
object RustCoreBridge {

    val isAvailable: Boolean by lazy {
        try {
            coreInfo().ffiInterfaceVersion >= 1u
        } catch (_: UnsatisfiedLinkError) {
            false
        } catch (_: Throwable) {
            false
        }
    }

    val coreVersionLabel: String
        get() = if (isAvailable) {
            val info = coreInfo()
            "Rust ${info.coreVersion} (FFI v${info.ffiInterfaceVersion})"
        } else {
            "Kotlin fallback"
        }

    fun parseInput(raw: String, searchEngine: SearchEngine): ParsedInput {
        if (!isAvailable) return kotlinParseInput(raw, searchEngine)
        val result = rustParseInput(raw, searchEngine.id)
        return when (result.kind) {
            "navigate" -> ParsedInput.Navigate(result.url)
            "search" -> ParsedInput.Search(query = result.query, url = result.url)
            else -> ParsedInput.Empty
        }
    }

    fun sanitizeExternalUrl(raw: String?): String? {
        if (raw == null) return null
        if (!isAvailable) return kotlinSanitizeExternalUrl(raw)
        return rustSanitizeExternalUrl(raw)
    }
}
