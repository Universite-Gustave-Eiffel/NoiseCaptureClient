package org.noiseplanet.noisecapture.services.measurement

import android.app.Notification
import android.app.Service
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.ServiceConnection
import android.content.pm.ServiceInfo
import android.os.Binder
import android.os.Build
import android.os.IBinder
import androidx.core.app.ServiceCompat
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import noisecapture.composeapp.generated.resources.Res
import noisecapture.composeapp.generated.resources.ongoing_measurement_notification_body
import noisecapture.composeapp.generated.resources.ongoing_measurement_notification_title
import org.jetbrains.compose.resources.getString
import org.koin.android.ext.android.get
import org.koin.core.component.KoinComponent
import org.koin.core.component.inject
import org.noiseplanet.noisecapture.permission.Permission
import org.noiseplanet.noisecapture.permission.PermissionState
import org.noiseplanet.noisecapture.permission.reduce
import org.noiseplanet.noisecapture.services.permission.PermissionService
import org.noiseplanet.noisecapture.util.NotificationProvider
import org.noiseplanet.noisecapture.util.getLogger
import kotlin.time.Duration


/**
 * An implementation of [RecordingService] that will start a wrapped instance of
 * [DefaultRecordingService] in an Android Foreground Service so it keeps running
 * when the app is sent to the background (as long as the system doesn't kill it).
 */
class AndroidRecordingService : RecordingService, KoinComponent {

    // - Properties

    /**
     * Will hold the currently bound wrapper as long as a foreground service is running.
     */
    private var wrapper: ForegroundServiceWrapper? = null

    private val scope = CoroutineScope(Dispatchers.Default + SupervisorJob())
    private var recordingStateRedirectionJob: Job? = null

    /**
     * Service connection will allow us to retrieve the wrapper instance when the service is started.
     */
    private val serviceConnection = object : ServiceConnection {

        /**
         * Called when service is connected through [Context.bindService].
         * Retrieves the wrapper instance from the given [binder] and launches
         * recording through the wrapped service instance.
         */
        override fun onServiceConnected(name: ComponentName?, binder: IBinder?) {
            checkNotNull(binder) { "Binder is null" }

            val localBinder = binder as ForegroundServiceWrapper.LocalBinder
            wrapper = localBinder.getService()

            wrapper?.innerService?.start()

            // Override inner service's OnMeasurementDoneListener so that it also stops the
            // foreground service when the stop signal comes from within RecordingService
            // (i.e. when recording limit has been reached)
            wrapper?.innerService?.onMeasurementDone =
                object : RecordingService.OnMeasurementDoneListener {
                    override fun onDone(measurementUuid: String) {
                        wrapper?.stopForegroundService()
                        onMeasurementDone?.onDone(measurementUuid)
                    }
                }

            // Redirect updates from inner foreground service to outer subscribers
            recordingStateRedirectionJob = scope.launch {
                wrapper?.innerService?.let { recordingService ->
                    coroutineScope {
                        launch {
                            recordingService.isRecordingFlow.collect {
                                isRecordingFlow.tryEmit(it)
                            }
                        }
                        launch {
                            recordingService.recordingDurationFlow.collect {
                                recordingDurationFlow.tryEmit(it)
                            }
                        }
                    }
                }
            }
        }

        /**
         * Called when service is disconnected.
         */
        override fun onServiceDisconnected(name: ComponentName?) {
            wrapper = null
            recordingStateRedirectionJob?.cancel()
            isRecordingFlow.tryEmit(false)
            recordingDurationFlow.tryEmit(Duration.ZERO)
        }
    }

    private val context: Context by inject()
    private val permissionService: PermissionService by inject()


    // - MeasurementRecordingService

    override val isRecording: Boolean
        get() = isRecordingFlow.value

    override val isRecordingFlow: StateFlow<Boolean>
        field = MutableStateFlow(false)

    override val recordingDurationFlow: StateFlow<Duration>
        field = MutableStateFlow(Duration.ZERO)

    override var onMeasurementDone: RecordingService.OnMeasurementDoneListener? = null


    override fun start() {
        startForegroundServiceWrapper()
    }

    override fun pause() {
        wrapper?.innerService?.pause()
    }

    override fun resume() {
        wrapper?.innerService?.resume()
    }

    override fun endAndSave() {
        wrapper?.discardMeasurementOnDestroy = false
        wrapper?.stopForegroundService()
    }

    override fun endAndDiscard() {
        wrapper?.discardMeasurementOnDestroy = true
        wrapper?.stopForegroundService()
    }


    // - Private functions

    /**
     * Based on the current OS version, start the [ForegroundServiceWrapper] as a foreground service
     * with a persistent notification, or as a "regular" service.
     */
    private fun startForegroundServiceWrapper() {
        // Based on the current state of location services permission, launch either the microphone
        // only FGS, or the one with both microphone and location services.
        val locationAvailable = listOf(
            permissionService.getPermissionState(Permission.LOCATION),
            permissionService.getPermissionState(Permission.LOCATION_SERVICE_ON),
        ).reduce() == PermissionState.GRANTED

        val intent = if (locationAvailable) {
            Intent(context, MicrophoneLocationForegroundServiceWrapper::class.java)
        } else {
            Intent(context, MicrophoneOnlyForegroundServiceWrapper::class.java)
        }

        // Based
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            context.startForegroundService(intent)
        } else {
            context.startService(intent)
        }

        context.bindService(intent, serviceConnection, 0)
    }
}


/**
 * Wraps the default implementation of [RecordingService] into a Foreground Service.
 */
internal abstract class ForegroundServiceWrapper : KoinComponent, Service() {

    // - Constants

    companion object {

        private const val FOREGROUND_SERVICE_ID = 1
        private const val NOTIFICATION_REQUEST_CODE = 1029384756
    }


    // - Associated types

    /**
     * Allows accessing this service from a Context using bindService.
     */
    inner class LocalBinder : Binder() {

        /**
         * Gets this service instance.
         */
        fun getService(): ForegroundServiceWrapper = this@ForegroundServiceWrapper
    }


    // - Properties

    private val binder = LocalBinder()

    private val job = SupervisorJob()
    private val coroutineScope = CoroutineScope(Dispatchers.IO + job)

    private val notificationProvider: NotificationProvider by inject()

    // Build inner service instance
    val innerService = DefaultRecordingService(
        measurementService = get(),
        userLocationService = get(),
        liveAudioService = get(),
        audioRecordingService = get(),
        settingsService = get(),
        logger = getLogger()
    )

    /**
     * If set to true, any ongoing measurement will be discarded when this service stops,
     * instead of being closed and saved to internal storage
     */
    var discardMeasurementOnDestroy: Boolean = false


    // - Service

    /**
     * Called when this service is bound to a Context.
     */
    override fun onBind(intent: Intent?): IBinder {
        return binder
    }

    /**
     * Called when a Context starts this service.
     */
    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        // Promote this service to foreground service, showing a notification to the user.
        // This needs to be called within 10 seconds of starting the service otherwise an
        // exception will be thrown by the system.
        startAsForegroundService()

        return super.onStartCommand(intent, flags, startId)
    }

    /**
     * Called when this service is terminated by the calling context or by the system.
     */
    override fun onDestroy() {
        super.onDestroy()

        if (innerService.isRecording) {
            if (discardMeasurementOnDestroy) {
                innerService.endAndDiscard()
            } else {
                innerService.endAndSave()
            }
        }
        job.cancel()
    }


    // - Public functions

    /**
     * Stops the ongoing foreground service, which will trigger [onDestroy], thus
     * stopping the underlying measurement and saving results before ending this service.
     */
    fun stopForegroundService() {
        stopSelf()
    }


    // - Private functions

    /**
     * Promotes this service to a foreground service.
     * This needs to be called within 10 seconds after starting the service otherwise an
     * exception will be thrown by the system.
     *
     * [More details](https://developer.android.com/develop/background-work/services/foreground-services)
     */
    private fun startAsForegroundService() {
        // Create the notification channel for newer Android versions
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            notificationProvider.createAppNotificationChannel()
        }

        coroutineScope.launch {
            val notification = notificationProvider.buildNotification(
                contentTitle = getString(Res.string.ongoing_measurement_notification_title),
                contentText = getString(Res.string.ongoing_measurement_notification_body),
                requestCode = NOTIFICATION_REQUEST_CODE,
                flags = Notification.FLAG_FOREGROUND_SERVICE
                    .or(Notification.FLAG_ONGOING_EVENT)
                    .or(Notification.FLAG_NO_CLEAR),
                ongoing = true,
            )

            // Promote this service to foreground service
            ServiceCompat.startForeground(
                this@ForegroundServiceWrapper,
                FOREGROUND_SERVICE_ID,
                notification,
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_MANIFEST
                } else {
                    0
                }
            )
        }
    }
}

// Make two variants of our foreground service wrapper so we can register them with different
// required permissions, one with record audio only if user denied location services access,
// and one with both location and microphone access if both permissions have been granted.
internal class MicrophoneOnlyForegroundServiceWrapper : ForegroundServiceWrapper()
internal class MicrophoneLocationForegroundServiceWrapper : ForegroundServiceWrapper()
