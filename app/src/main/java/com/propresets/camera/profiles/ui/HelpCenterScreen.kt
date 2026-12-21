// SPDX-License-Identifier: Apache-2.0
package com.propresets.camera.profiles.ui

import android.annotation.SuppressLint
import androidx.annotation.StringRes
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.propresets.camera.R

private data class HelpSection(@param:StringRes val title: Int, @param:StringRes val body: Int)

private val helpSections = listOf(
    HelpSection(R.string.help_first_steps_title, R.string.help_first_steps_body),
    HelpSection(R.string.help_photo_title, R.string.help_photo_body),
    HelpSection(R.string.help_video_title, R.string.help_video_body),
    HelpSection(R.string.help_profiles_title, R.string.help_profiles_body),
    HelpSection(R.string.help_history_transfer_title, R.string.help_history_transfer_body),
    HelpSection(R.string.help_camera_overlay_title, R.string.help_camera_overlay_body),
    HelpSection(R.string.help_parameters_title, R.string.help_parameters_body),
    HelpSection(R.string.help_compatibility_title, R.string.help_compatibility_body),
    HelpSection(R.string.help_accessibility_title, R.string.help_accessibility_body),
    HelpSection(R.string.help_troubleshooting_title, R.string.help_troubleshooting_body),
    HelpSection(R.string.help_privacy_title, R.string.help_privacy_body),
    HelpSection(R.string.help_faq_title, R.string.help_faq_body),
)

@Composable
internal fun HelpCenterScreen(
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var expandedTitle by rememberSaveable { mutableStateOf<Int?>(R.string.help_first_steps_title) }
    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(20.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        item {
            TextButton(onClick = onBack) { Text("‹  ${stringResource(R.string.action_back)}") }
            Text(stringResource(R.string.help_title), style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
            Text(stringResource(R.string.help_subtitle), color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        items(helpSections, key = { it.title }) { section ->
            val expanded = expandedTitle == section.title
            GlassCard(
                onClick = { expandedTitle = if (expanded) null else section.title },
                modifier = Modifier.fillMaxWidth().animateContentSize(),
            ) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(stringResource(section.title), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                        Text(if (expanded) "−" else "+", color = MaterialTheme.colorScheme.primary)
                    }
                    if (expanded) Text(
                        stringResource(section.body),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

@Composable
@SuppressLint("DiscouragedApi")
internal fun AboutScreen(onBack: () -> Unit, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val resources = LocalResources.current
    val imageCreditsResource = remember(resources, context.packageName) {
        resources.getIdentifier("image_credits", "raw", context.packageName)
    }
    val imageCredits = remember(resources, imageCreditsResource) {
        if (imageCreditsResource == 0) "" else {
            resources.openRawResource(imageCreditsResource).bufferedReader().use { it.readText() }
        }
    }
    val versionName = runCatching {
        context.packageManager.getPackageInfo(context.packageName, 0).versionName
    }.getOrNull().orEmpty()
    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            TextButton(onClick = onBack) { Text("‹  ${stringResource(R.string.action_back)}") }
            Text(stringResource(R.string.about_title), style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
            Text(stringResource(R.string.about_subtitle), color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        item {
            GlassCard(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                    Text(stringResource(R.string.brand_name), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                    Text(stringResource(R.string.about_version, versionName), color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(stringResource(R.string.about_author), style = MaterialTheme.typography.titleMedium)
                    Text(stringResource(R.string.about_public_identity), color = MaterialTheme.colorScheme.primary)
                    Text(stringResource(R.string.about_tagline), style = MaterialTheme.typography.bodyLarge)
                    Text(stringResource(R.string.about_license), style = MaterialTheme.typography.bodyMedium)
                    Text(stringResource(R.string.about_software_notices), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(stringResource(R.string.about_privacy), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(stringResource(R.string.about_contact))
                    Text(stringResource(R.string.about_github))
                }
            }
        }
        if (imageCreditsResource != 0) item {
            GlassCard(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                    Text(stringResource(R.string.about_thanks_title), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    Text(stringResource(R.string.about_thanks_body), color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(stringResource(R.string.about_daniel_portfolio), color = MaterialTheme.colorScheme.primary)
                    Text(stringResource(R.string.about_acknowledgment_note), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
        item {
            GlassCard(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                    Text(stringResource(R.string.about_image_credits_title), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    Text(imageCredits, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}

