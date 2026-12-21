package org.noiseplanet.noisecapture.ui.features.home

import Platform
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import noisecapture.composeapp.generated.resources.Res
import noisecapture.composeapp.generated.resources.home_about_introduction
import noisecapture.composeapp.generated.resources.home_about_section_header
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.koinInject
import org.koin.compose.viewmodel.koinViewModel
import org.noiseplanet.noisecapture.ui.components.ListSectionHeader
import org.noiseplanet.noisecapture.ui.theme.Noise


@Composable
fun HomeAboutView(
    viewModel: HomeAboutViewModel = koinViewModel(),
    modifier: Modifier = Modifier,
) {
    // - Properties

    val platform: Platform = koinInject()


    // - Layout

    Column(
        verticalArrangement = Arrangement.spacedBy(4.dp),
        modifier = modifier.padding(horizontal = 12.dp)
    ) {
        ListSectionHeader(
            title = Res.string.home_about_section_header
        )

        Text(
            text = stringResource(Res.string.home_about_introduction),
            style = MaterialTheme.typography.bodySmall,
            modifier = Modifier.padding(bottom = 12.dp)
        )

        viewModel.items.forEach {
            HomeAboutItemView(
                item = it,
                modifier = Modifier.fillMaxWidth()
                    .clickable {
                        platform.openURL(it.linkUrl)
                    }
            )
        }
    }
}

@Composable
private fun HomeAboutItemView(
    item: HomeAboutItem,
    modifier: Modifier = Modifier,
) = Row(
    horizontalArrangement = Arrangement.spacedBy(8.dp),
    modifier = modifier.padding(vertical = 8.dp),
) {
    Icon(
        painter = painterResource(item.icon),
        contentDescription = null,
        tint = Color.Noise.one.dark,
        modifier = Modifier.size(18.dp)
    )

    Text(
        text = buildAnnotatedString {
            append(stringResource(item.text) + " ")
            withStyle(
                style = SpanStyle(
                    color = Color.Noise.one.dark,
                    fontWeight = FontWeight.Bold,
                    textDecoration = TextDecoration.Underline,
                )
            ) {
                append(stringResource(item.linkText))
            }
        },
        style = MaterialTheme.typography.labelMedium,
    )
}
