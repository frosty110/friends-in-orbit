package app.orbit.ui.screens.settings

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.PreviewLightDark
import app.orbit.BuildConfig
import app.orbit.R
import app.orbit.ui.theme.OrbitTheme

private const val PRIVACY_POLICY_URL = "https://frosty110.github.io/friends-in-orbit/privacy"

/**
 * SET-06 / RELEASE-05 About rows:
 *
 *   - Version — static, from BuildConfig.
 *   - The privacy promise (SET-13): "Everything stays on your phone: no
 *     cloud, no tracking." Not tappable; it is the one sentence a person
 *     checking the app's privacy reads first, in the words onboarding used.
 *   - Send feedback — `mailto:hello@bearlumen.com` via ACTION_SENDTO.
 *     Fulfills the parked follow-up from the welcome-screen mailto removal;
 *     Settings → About is its decided home.
 *   - Privacy policy — opens [PRIVACY_POLICY_URL], the live hosted privacy
 *     policy, in the system browser via ACTION_VIEW.
 *   - Source code — ACTION_VIEW to the public repository URL.
 *   - Open source licenses — opens [LicensesDialog], a static list derived
 *     from `libs.versions.toml` (kept honest by hand; no plugin).
 */
@Composable
fun AboutSection(
    onSourceCode: () -> Unit,
) {
    val context = LocalContext.current
    var showLicenses by rememberSaveable { mutableStateOf(false) }

    Column {
        AboutRow(
            primary = stringResource(R.string.app_name),
            secondary = stringResource(R.string.settings_about_version, BuildConfig.VERSION_NAME),
            onClick = null,
        )
        AboutRow(
            primary = stringResource(R.string.settings_about_privacy_promise),
            secondary = null,
            onClick = null,
        )
        AboutRow(
            primary = stringResource(R.string.settings_about_feedback),
            secondary = "hello@bearlumen.com",
            onClick = {
                val intent = Intent(
                    Intent.ACTION_SENDTO,
                    Uri.parse("mailto:hello@bearlumen.com"),
                ).apply { addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) }
                context.startActivity(intent)
            },
        )
        AboutRow(
            primary = stringResource(R.string.settings_about_privacy),
            secondary = stringResource(R.string.settings_about_privacy_sub),
            onClick = {
                val intent = Intent(
                    Intent.ACTION_VIEW,
                    Uri.parse(PRIVACY_POLICY_URL),
                ).apply { addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) }
                context.startActivity(intent)
            },
        )
        AboutRow(
            primary = stringResource(R.string.settings_about_source),
            secondary = "github.com/frosty110/friends-in-orbit",
            onClick = onSourceCode,
        )
        AboutRow(
            primary = stringResource(R.string.settings_about_licenses),
            secondary = stringResource(R.string.settings_about_licenses_sub),
            onClick = { showLicenses = true },
        )
    }

    if (showLicenses) {
        LicensesDialog(onDismiss = { showLicenses = false })
    }
}

@Composable
private fun AboutRow(
    primary: String,
    secondary: String?,
    onClick: (() -> Unit)?,
) {
    SettingsNavRow(title = primary, subtitle = secondary, onClick = onClick)
}

// Scrolls because the section sits in Settings' scrolling column: a
// 360dp-high landscape window would otherwise squeeze the last row under
// 48dp and the gallery's audit would report a target the app never shows.
@PreviewLightDark
@Composable
private fun AboutSectionPreview() {
    OrbitTheme {
        Column(Modifier.verticalScroll(rememberScrollState())) {
            AboutSection(onSourceCode = {})
        }
    }
}
