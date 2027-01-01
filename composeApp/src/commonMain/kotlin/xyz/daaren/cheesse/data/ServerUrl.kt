package xyz.daaren.cheesse.data

const val DEFAULT_SERVER_URL = "http://127.0.0.1:8080"

private val ServerUrl = Regex("""(https?)://([^/\s?#@]+)(/[^\s?#]*)?""", RegexOption.IGNORE_CASE)
private val HostAndPort = Regex("""(\[[0-9a-f:.]+]|[^:\[\]]+)(?::(\d{1,5}))?""")
private const val MAX_PORT = 65_535

/** The address in the form in which the app stores and compares it, or null if it is not an http(s) URL with a host. */
fun parseServerUrl(input: String): String? {
    val (scheme, authority, path) = ServerUrl.matchEntire(input.trim())?.destructured ?: return null
    val address = authority.lowercase()
    val (_, port) = HostAndPort.matchEntire(address)?.destructured ?: return null
    if (port.isNotEmpty() && port.toInt() > MAX_PORT) return null
    return "${scheme.lowercase()}://$address${path.trimEnd('/')}"
}

/** Whether [serverUrl] is a loopback address, which means something else on every device. */
fun isOnThisDevice(serverUrl: String): Boolean {
    val address = serverUrl.substringAfter("://").substringBefore('/')
    val host = HostAndPort.matchEntire(address)?.groupValues?.get(1) ?: return false
    return host == "localhost" || host.endsWith(".localhost") || host == "[::1]" || Regex("""127(\.\d+){3}""").matches(host)
}
