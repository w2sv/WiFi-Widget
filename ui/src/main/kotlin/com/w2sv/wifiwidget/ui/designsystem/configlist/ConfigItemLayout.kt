package com.w2sv.wifiwidget.ui.designsystem.configlist

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Checkbox
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme.colorScheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import com.w2sv.composed.animation.ShakeController
import com.w2sv.composed.animation.shakenBy
import com.w2sv.composed.ui.thenIfNotNull
import com.w2sv.core.resources.R
import com.w2sv.kotlinutils.makeIf
import com.w2sv.wifiwidget.ui.designsystem.InfoIcon
import com.w2sv.wifiwidget.ui.designsystem.SupportingText
import com.w2sv.wifiwidget.ui.designsystem.TLayout
import com.w2sv.wifiwidget.ui.util.orAlphaDecreasedIf
import kotlinx.coroutines.launch

@Composable
fun ConfigItemLayout(
    item: ConfigItem,
    modifier: Modifier = Modifier,
    labelStyle: TextStyle = LocalTextStyle.current,
    shakeOnRejectedChange: Boolean = false
) {
    val shakeController = makeIf(shakeOnRejectedChange) { rememberConfigItemShakeController() }

    TLayout(
        modifier = modifier
            .fillMaxWidth()
            .thenIfNotNull(shakeController) { shakenBy(it) }
    ) {
        central {
            Text(
                text = stringResource(item.property.labelRes),
                style = labelStyle,
                color = colorScheme.onBackground.orAlphaDecreasedIf(!item.isChecked)
            )
        }
        trailing { CheckableTrailingContent(item, onRejectedChange = shakeController?.rememberShakeAction()) }
        if (item.supportingTextRes != null) {
            below { SupportingText(text = stringResource(item.supportingTextRes)) }
        }
    }
}

@Composable
internal fun CheckableTrailingContent(item: ConfigItem, onRejectedChange: (() -> Unit)? = null) {
    val label = stringResource(item.property.labelRes)
    Row(verticalAlignment = Alignment.CenterVertically) {
        item.showInfoDialog?.let {
            InfoIconButton(
                onClick = it,
                contentDescription = stringResource(R.string.info_icon_cd, label)
            )
        }
        Checkbox(
            checked = item.isChecked,
            onCheckedChange = { if (!item.trySetChecked(it)) onRejectedChange?.invoke() },
            modifier = Modifier.semantics { contentDescription = label }
        )
    }
}

@Composable
internal fun rememberConfigItemShakeController(): ShakeController =
    remember { ShakeController(decay = 0f, frequencyHz = 4f) }

@Composable
internal fun ShakeController.rememberShakeAction(): () -> Unit {
    val scope = rememberCoroutineScope()
    return remember(this, scope) { { scope.launch { shake() } } }
}

@Composable
private fun InfoIconButton(
    onClick: () -> Unit,
    contentDescription: String,
    modifier: Modifier = Modifier
) {
    IconButton(onClick = onClick, modifier = modifier.size(ConfigListTokens.headerControlSize)) {
        InfoIcon(
            contentDescription = contentDescription,
            modifier = Modifier.size(20.dp),
            tint = colorScheme.onSurfaceVariant
        )
    }
}
