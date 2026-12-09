package dev.pager.companion

import java.net.HttpURLConnection
import java.net.URL
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class PagerRouteTest {
    @Test
    fun recognizesPagerLoginPage() {
        val login = response("<html><title>Virtual Pager</title><form></form></html>")

        assertEquals(PagerResponse.Recognized, classifyPagerResponse(login))
    }

    @Test
    fun recognizesBothSpellingsOfProductName() {
        assertEquals(PagerResponse.Recognized, classifyPagerResponse(response("<title>WiFi Pineapple Pager</title>")))
        assertEquals(PagerResponse.Recognized, classifyPagerResponse(response("<title>Wi-Fi Pineapple Pager</title>")))
    }

    @Test
    fun classifiesHtmlWithoutProductNameAsUnrecognized() {
        val dashboard = response(
            "<!doctype html><html><div id='app'></div></html>",
            contentType = "text/html; charset=utf-8",
        )

        assertEquals(PagerResponse.Unrecognized, classifyPagerResponse(dashboard))
    }

    @Test
    fun ignoresProductNameBeyondProbePrefix() {
        val lateMarker = "<html>" + " ".repeat(8_192) + "Virtual Pager</html>"

        assertEquals(PagerResponse.Unrecognized, classifyPagerResponse(response(lateMarker)))
    }

    @Test
    fun rejectsEmptyHtmlAndPlainTextResponses() {
        assertNull(classifyPagerResponse(response("")))
        assertNull(classifyPagerResponse(response("Virtual Pager", contentType = "text/plain")))
    }

    @Test
    fun classifiesSameOriginLoginRedirectsAsUnrecognized() {
        assertEquals(PagerResponse.Unrecognized, classifyPagerResponse(redirect("/login")))
        assertEquals(PagerResponse.Unrecognized, classifyPagerResponse(redirect("${PAGER_URL}#/login")))
    }

    @Test
    fun resolvesRedirectsAgainstTheProbedLanOrigin() {
        val testLanUrl = "http://192.0.2.10:1471/"

        assertEquals(PagerResponse.Unrecognized, classifyPagerResponse(redirect("/login", testLanUrl)))
        assertEquals(PagerResponse.Unrecognized, classifyPagerResponse(redirect("${testLanUrl}login", testLanUrl)))
        assertNull(classifyPagerResponse(redirect("${PAGER_URL}login", testLanUrl)))
        assertNull(classifyPagerResponse(redirect("http://192.0.2.10:80/login", testLanUrl)))
    }

    @Test
    fun rejectsCrossOriginAndInvalidRedirects() {
        assertNull(classifyPagerResponse(redirect("https://example.com/login")))
        assertNull(classifyPagerResponse(redirect("//172.16.52.1/login")))
        assertNull(classifyPagerResponse(redirect("/bad path")))
        assertNull(classifyPagerResponse(redirect("/")))
    }

    @Test
    fun rejectsHttpAuthenticationChallenges() {
        val challenge = response(
            status = HttpURLConnection.HTTP_UNAUTHORIZED,
            headers = mapOf("WWW-Authenticate" to "Basic realm=\"Pager\""),
        )
        assertNull(classifyPagerResponse(challenge))
    }

    @Test
    fun rejectsServerErrors() {
        assertNull(classifyPagerResponse(response("<html>Virtual Pager</html>", status = 500)))
    }

    private fun redirect(location: String, origin: String = PAGER_URL) =
        response(status = 302, headers = mapOf("Location" to location), origin = origin)

    private fun response(
        body: String = "",
        contentType: String = "text/html",
        status: Int = HttpURLConnection.HTTP_OK,
        headers: Map<String, String> = emptyMap(),
        origin: String = PAGER_URL,
    ): HttpURLConnection = object : HttpURLConnection(URL(origin)) {
        override fun getResponseCode(): Int = status
        override fun getHeaderField(name: String): String? = if (name == "Content-Type") contentType else headers[name]
        override fun getInputStream() = body.byteInputStream()
        override fun connect() = Unit
        override fun disconnect() = Unit
        override fun usingProxy() = false
    }
}
