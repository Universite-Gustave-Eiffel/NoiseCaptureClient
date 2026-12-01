package org.noiseplanet.noisecapture.util

import org.koin.core.component.KoinComponent
import org.koin.core.component.get
import org.koin.core.component.inject
import org.koin.core.parameter.emptyParametersHolder
import org.koin.core.parameter.parametersOf
import org.koin.core.scope.Scope
import org.noiseplanet.noisecapture.log.Logger


/**
 * Utility function to inject Logger to Koin component by inferring Tag automatically from calling
 * class name.
 *
 * @param tag Logger tag. Defaults to calling class name.
 *
 * @return Lazy [Logger] injector
 */
fun KoinComponent.injectLogger(tag: String? = this::class.simpleName): Lazy<Logger> {
    return inject<Logger> {
        tag?.let { parametersOf(it) } ?: emptyParametersHolder()
    }
}

/**
 * Utility function to inject Logger to Koin component by inferring Tag automatically from calling
 * class name.
 *
 * @param tag Logger tag. Defaults to calling class name.
 *
 * @return Lazy [Logger] injector
 */
fun KoinComponent.getLogger(tag: String? = this::class.simpleName): Logger {
    return get<Logger> {
        tag?.let { parametersOf(it) } ?: emptyParametersHolder()
    }
}

/**
 * Utility function to inject Logger to Koin component by inferring Tag automatically from calling
 * class name.
 *
 * @return [Logger] instance
 */
inline fun <reified T> Scope.getLogger(): Logger {
    return getLogger(T::class.simpleName)
}

/**
 * Utility function to inject Logger to Koin component by inferring Tag automatically from calling
 * class name.
 *
 * @return [Logger] instance
 */
fun Scope.getLogger(tag: String? = null): Logger {
    return get {
        tag?.let { parametersOf(it) } ?: emptyParametersHolder()
    }
}
