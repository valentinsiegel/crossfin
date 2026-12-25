package dev.naison.crossfin.core

import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class ServerAddressTest {
    @Test
    fun acceptsIpv4AndHostNames() {
        listOf(
                "192.168.1.20",
                " 192.168.1.20 ",
                "http://192.168.1.20",
                "HTTPS://192.168.1.20:8920",
                "192.168.1.20:8096/jellyfin",
                "jellyfin",
                "media.example.org",
                "https://media.example.org/jf/",
                "my-server.local:80",
            )
            .forEach { assertTrue(isValidServerAddress(it), it) }
    }

    @Test
    fun rejectsTheRest() {
        listOf(
                "",
                "home server",
                "192.168.1.256",
                "192.168.1",
                "[::1]",
                "fe80::1",
                "ftp://192.168.1.20",
                "192.168.1.20:0",
                "192.168.1.20:65536",
                "-server",
                "server-.lan",
                "a..b",
                "http://",
            )
            .forEach { assertFalse(isValidServerAddress(it), it) }
    }
}
