import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.net.toUri
import org.koin.core.component.KoinComponent
import org.koin.core.component.get
import org.noiseplanet.noisecapture.BuildKonfig
import org.noiseplanet.noisecapture.model.dao.UserAgent
import org.noiseplanet.noisecapture.permission.Permission
import org.noiseplanet.noisecapture.ui.navigation.RouteId
import org.noiseplanet.noisecapture.ui.navigation.RouteIds


class AndroidPlatform : Platform, KoinComponent {

    // - Properties

    private val context: Context = get()

    override val userAgent: UserAgent
        get() = UserAgent(
            versionName = BuildKonfig.versionName,
            versionCode = BuildKonfig.versionCode,
            deviceManufacturer = Build.MANUFACTURER,
            deviceModelName = Build.DEVICE,
            deviceModelCode = Build.PRODUCT,
            osName = "Android",
            osVersion = "${Build.VERSION.SDK_INT} (${Build.VERSION.RELEASE})",
        )

    override val requiredPermissions: Map<RouteId, List<Permission>>
        // To get our foreground service to run while the app is in background we need
        // the POST_NOTIFICATIONS permission to display a persistent notification.
        get() {
            return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                super.requiredPermissions + mapOf(
                    RouteIds.RECORDING to listOf(
                        Permission.RECORD_AUDIO,
                        Permission.POST_NOTIFICATIONS,
                    )
                )
            } else {
                super.requiredPermissions + mapOf(
                    RouteIds.RECORDING to listOf(
                        Permission.RECORD_AUDIO
                    )
                )
            }
        }

    override fun openURL(url: String) {
        val intent = Intent(Intent.ACTION_VIEW, url.toUri())
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(intent)
    }
}
