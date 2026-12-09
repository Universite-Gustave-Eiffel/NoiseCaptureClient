package org.noiseplanet.noisecapture

import org.noiseplanet.noisecapture.log.LogLevel
import org.noiseplanet.noisecapture.log.Logger


class TestLogger : Logger() {

    override fun display(level: LogLevel, message: String) {
        println("$level: $message")
    }
}
