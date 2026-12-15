package app.reelvocab.core.data.stats

import dagger.Reusable
import java.time.Clock
import java.time.Instant
import java.time.ZoneId
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class DebugMutableClock @Inject constructor() : Clock() {
    @Volatile private var overrideMs: Long? = null

    override fun getZone(): ZoneId = ZoneId.systemDefault()

    override fun withZone(zone: ZoneId): Clock = this

    override fun instant(): Instant = overrideMs?.let { Instant.ofEpochMilli(it) } ?: Instant.now()

    fun setOverride(ms: Long) {
        overrideMs = ms
    }

    fun clearOverride() {
        overrideMs = null
    }

    fun hasOverride(): Boolean = overrideMs != null

    fun currentOverrideMs(): Long? = overrideMs
}
