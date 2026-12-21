package org.noiseplanet.noisecapture.mock

import Platform
import org.noiseplanet.noisecapture.model.dao.UserAgent

class MockPlatform(override val userAgent: UserAgent = mockUserAgent) : Platform {

    override fun openURL(url: String) {
        // Does nothing
    }
}
