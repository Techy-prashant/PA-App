package `in`.prashant.paapp.core.privacy

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.unit.dp
import `in`.prashant.paapp.core.design.PAAppTheme

/**
 * Shared offline-capable legal reader used by both Onboarding and Settings -> Access & Data.
 * Clearly distinguishes the built-in local draft document from an externally hosted HTTPS URL.
 */
@Composable
fun LegalDocumentDialog(
    title: String,
    onDismiss: () -> Unit,
) {
    val uriHandler = LocalUriHandler.current
    val sections = if (title == "Privacy Policy") {
        PAAppLegalContent.privacyPolicySections
    } else {
        PAAppLegalContent.termsOfUseSections
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(
                modifier = Modifier
                    .heightIn(max = 420.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(PAAppTheme.spacing.sm),
            ) {
                Text(
                    text = if (PAAppLegalContent.EXTERNAL_POLICY_URL_PLACEHOLDER.isBlank()) {
                        "Viewing offline in-app draft (no public HTTPS policy URL hosted yet)."
                    } else {
                        "Offline copy of published policy."
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary,
                )
                sections.forEach { (headingText, bodyText) ->
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = headingText,
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = bodyText,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                if (PAAppLegalContent.EXTERNAL_POLICY_URL_PLACEHOLDER.isNotBlank()) {
                    TextButton(
                        onClick = {
                            runCatching { uriHandler.openUri(PAAppLegalContent.EXTERNAL_POLICY_URL_PLACEHOLDER) }
                        },
                    ) {
                        Text("Open hosted page")
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Close")
            }
        },
    )
}
