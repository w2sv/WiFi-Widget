package com.w2sv.wifiwidget.ui.screen.widgetconfig

import android.content.res.Configuration.UI_MODE_NIGHT_YES
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import com.w2sv.androidutils.content.openUrl
import com.w2sv.composed.ui.text.rememberStyledTextResource
import com.w2sv.core.resources.R
import com.w2sv.domain.wifiproperty.WifiProperty
import com.w2sv.wifiwidget.ui.designsystem.InfoIcon
import com.w2sv.wifiwidget.ui.util.PreviewOf

@Preview(
    name = "Long info without Learn more · narrow, large type",
    widthDp = 320,
    heightDp = 480,
    fontScale = 1.5f,
    uiMode = UI_MODE_NIGHT_YES
)
@Composable
private fun LongInfoPreview() {
    val property = WifiProperty.SiteLocalIp
    PreviewOf(useDarkTheme = isSystemInDarkTheme()) {
        InfoDialog(
            data = WidgetConfigDialog.Info(property.labelRes, property.descriptionRes),
            onDismissRequest = {}
        )
    }
}

@Preview(name = "Info with Learn more", widthDp = 360, heightDp = 550)
@Composable
private fun InfoWithLinkPreview() {
    val property = WifiProperty.BSSID
    PreviewOf {
        InfoDialog(
            data = WidgetConfigDialog.Info(property.labelRes, property.descriptionRes, property.learnMoreUrl),
            onDismissRequest = {}
        )
    }
}

@Composable
internal fun InfoDialog(
    data: WidgetConfigDialog.Info,
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val dismissButton = @Composable {
        TextButton(
            onClick = onDismissRequest,
            colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.onSurfaceVariant)
        ) { Text(stringResource(R.string.close)) }
    }

    AlertDialog(
        modifier = modifier,
        onDismissRequest = onDismissRequest,
        icon = { InfoIcon(tint = MaterialTheme.colorScheme.primary) },
        title = { Text(text = stringResource(data.titleRes)) },
        text = {
            Text(
                text = rememberStyledTextResource(data.descriptionRes),
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                style = MaterialTheme.typography.bodyMedium,
                textAlign = TextAlign.Start
            )
        },
        confirmButton = data.learnMoreUrl
            ?.let { url ->
                {
                    TextButton(onClick = { context.openUrl(url) }) { Text(stringResource(R.string.learn_more)) }
                }
            }
            ?: dismissButton,
        dismissButton = dismissButton.takeIf { data.learnMoreUrl != null }
    )
}
