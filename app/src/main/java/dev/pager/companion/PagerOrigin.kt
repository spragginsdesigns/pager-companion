package dev.pager.companion

import java.net.URI
import java.net.URISyntaxException

internal fun isPagerUrl(url: String, origin: String = PAGER_URL): Boolean = try {
    val uri = URI(url)
    uri.scheme.equals("http", ignoreCase = true) &&
        uri.rawAuthority == URI(origin).rawAuthority
} catch (_: URISyntaxException) {
    false
}
