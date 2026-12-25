package dev.naison.crossfin.core

private val ADDRESS_PATTERN =
    Regex(
        """^(?:https?://)?([A-Za-z0-9.-]+)(?::(\d{1,5}))?(?:/\S*)?$""",
        RegexOption.IGNORE_CASE,
    )
private val HOST_LABEL = Regex("^[A-Za-z0-9](?:[A-Za-z0-9-]{0,61}[A-Za-z0-9])?$")
private val IPV4_OCTET = Regex("^(?:25[0-5]|2[0-4]\\d|1\\d\\d|[1-9]?\\d)$")

/**
 * Board SignAddr: an IPv4 address or a host name, with an optional http:// or https://, port and
 * path. No IPv6. Spaces around the address are ignored.
 */
fun isValidServerAddress(input: String): Boolean {
    val match = ADDRESS_PATTERN.matchEntire(input.trim()) ?: return false
    val host = match.groupValues[1]
    val port = match.groupValues[2]
    if (port.isNotEmpty() && port.toInt() !in 1..65535) return false
    val labels = host.split('.')
    if (host.all { it.isDigit() || it == '.' })
        return labels.size == 4 && labels.all(IPV4_OCTET::matches)
    return host.length <= 253 && labels.all(HOST_LABEL::matches)
}
