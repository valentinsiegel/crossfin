package dev.naison.crossfin.data.jellyfin

import dev.naison.crossfin.core.Outcome
import io.github.oshai.kotlinlogging.Appender
import io.github.oshai.kotlinlogging.KLoggingEvent
import io.github.oshai.kotlinlogging.KotlinLoggingConfiguration
import io.github.oshai.kotlinlogging.Level
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlinx.coroutines.runBlocking
import org.jellyfin.sdk.api.client.extensions.systemApi
import org.jellyfin.sdk.discovery.AddressCandidateHelper

class LoggingTest {
    init {
        useAndroidLog()
    }

    @Test
    fun sdkLogsBelowWarnAreDropped() {
        val events = mutableListOf<KLoggingEvent>()
        val androidAppender = KotlinLoggingConfiguration.direct.appender
        KotlinLoggingConfiguration.direct.appender =
            object : Appender {
                override fun log(loggingEvent: KLoggingEvent) {
                    events += loggingEvent
                }
            }
        try {
            // The SDK logs this request's URL at INFO, then fails: nothing listens on port 1.
            val outcome = runBlocking {
                testData().connection.call {
                    testJellyfin().createApi("http://127.0.0.1:1").systemApi.getPublicSystemInfo()
                }
            }
            assertTrue(outcome is Outcome.Failure)
            // The SDK logs an unparsable address at ERROR.
            AddressCandidateHelper("http://[")
        } finally {
            KotlinLoggingConfiguration.direct.appender = androidAppender
        }
        assertEquals(listOf(Level.ERROR), events.map { it.level }.distinct())
        assertEquals(false, events.any { "127.0.0.1" in it.message.orEmpty() })
    }
}
