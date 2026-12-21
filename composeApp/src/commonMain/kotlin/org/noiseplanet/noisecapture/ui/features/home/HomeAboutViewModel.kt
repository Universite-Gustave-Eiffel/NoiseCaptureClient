package org.noiseplanet.noisecapture.ui.features.home

import androidx.lifecycle.ViewModel
import noisecapture.composeapp.generated.resources.Res
import noisecapture.composeapp.generated.resources.admin_panel_settings
import noisecapture.composeapp.generated.resources.bug_report
import noisecapture.composeapp.generated.resources.code
import noisecapture.composeapp.generated.resources.home_about_bug_report_link
import noisecapture.composeapp.generated.resources.home_about_bug_report_text
import noisecapture.composeapp.generated.resources.home_about_contact_link
import noisecapture.composeapp.generated.resources.home_about_contact_text
import noisecapture.composeapp.generated.resources.home_about_github_link
import noisecapture.composeapp.generated.resources.home_about_github_text
import noisecapture.composeapp.generated.resources.home_about_privacy_link
import noisecapture.composeapp.generated.resources.home_about_privacy_text
import noisecapture.composeapp.generated.resources.home_about_website_link
import noisecapture.composeapp.generated.resources.home_about_website_text
import noisecapture.composeapp.generated.resources.home_about_wiki_link
import noisecapture.composeapp.generated.resources.home_about_wiki_text
import noisecapture.composeapp.generated.resources.language
import noisecapture.composeapp.generated.resources.mail
import noisecapture.composeapp.generated.resources.menu_book
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.StringResource


class HomeAboutViewModel : ViewModel() {

    // - Properties

    val items: List<HomeAboutItem> = listOf(
        HomeAboutItem(
            icon = Res.drawable.menu_book,
            text = Res.string.home_about_wiki_text,
            linkText = Res.string.home_about_wiki_link,
            linkUrl = "https://docs.numerique.gouv.fr/docs/f00e2d6b-eb02-4a6f-a31e-12de3373f931/"
        ),
        HomeAboutItem(
            icon = Res.drawable.language,
            text = Res.string.home_about_website_text,
            linkText = Res.string.home_about_website_link,
            linkUrl = "https://noise-planet.org"
        ),
        HomeAboutItem(
            icon = Res.drawable.bug_report,
            text = Res.string.home_about_bug_report_text,
            linkText = Res.string.home_about_bug_report_link,
            linkUrl = "https://github.com/Universite-Gustave-Eiffel/NoiseCaptureClient/issues"
        ),
        HomeAboutItem(
            icon = Res.drawable.code,
            text = Res.string.home_about_github_text,
            linkText = Res.string.home_about_github_link,
            linkUrl = "https://github.com/Universite-Gustave-Eiffel/NoiseCaptureClient"
        ),
        HomeAboutItem(
            icon = Res.drawable.admin_panel_settings,
            text = Res.string.home_about_privacy_text,
            linkText = Res.string.home_about_privacy_link,
            linkUrl = "https://noise-planet.org/NoiseCapture_privacy_policy.html"
        ),
        HomeAboutItem(
            icon = Res.drawable.mail,
            text = Res.string.home_about_contact_text,
            linkText = Res.string.home_about_contact_link,
            linkUrl = "mailto:contact@noise-planet.org"
        ),
    )
}


data class HomeAboutItem(
    val icon: DrawableResource,
    val text: StringResource,
    val linkText: StringResource,
    val linkUrl: String,
)
