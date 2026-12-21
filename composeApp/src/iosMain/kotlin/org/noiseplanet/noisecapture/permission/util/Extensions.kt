package org.noiseplanet.noisecapture.permission.util

import platform.Foundation.NSURL
import platform.UIKit.UIApplication

/**
 * Safe wrapper for [UIApplication.openURL] using url string.
 *
 * @param urlString URL string
 * @param completion Completion handler
 */
fun UIApplication.openURL(
    urlString: String,
    completion: ((success: Boolean, error: String?) -> Unit)? = null,
) {
    val url = NSURL.URLWithString(urlString)
        ?: return completion?.invoke(false, "Invalid URL: $urlString") ?: Unit

    if (!canOpenURL(url)) {
        completion?.invoke(false, "Cannot open URL: $urlString")
        return
    }

    openURL(
        url = url,
        options = emptyMap<Any?, Any>()
    ) { success ->
        completion?.invoke(success, if (success) null else "Could not open URL: $urlString")
    }
}
