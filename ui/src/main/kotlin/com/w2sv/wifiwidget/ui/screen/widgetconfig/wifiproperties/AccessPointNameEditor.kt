package com.w2sv.wifiwidget.ui.screen.widgetconfig.wifiproperties

import android.os.Parcelable
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.tooling.preview.PreviewParameterProvider
import androidx.compose.ui.unit.dp
import com.w2sv.composed.ui.focus.FocusClearingController
import com.w2sv.composed.ui.focus.clearFocusOnTap
import com.w2sv.composed.ui.focus.rememberFocusClearingController
import com.w2sv.core.resources.R
import com.w2sv.domain.networking.Bssid
import com.w2sv.domain.networking.BssidParser
import com.w2sv.domain.networking.Ssid
import com.w2sv.domain.wifiproperty.AccessPointName
import com.w2sv.domain.wifiproperty.AccessPointNames
import kotlinx.parcelize.Parcelize

@Preview
@Composable
private fun AccessPointEditorPreview(@PreviewParameter(AccessPointEditorPreviewProvider::class) example: AccessPointEditorPreviewState) {
    AccessPointSheetPreview {
        val focusClearing = rememberFocusClearingController()
        val draft = example.draft
        if (draft == null) {
            AccessPointNameEditor(
                target = example.target,
                names = savedNames,
                bssidParser = previewBssidParser,
                focusClearing = focusClearing,
                save = { _, _ -> },
                cancel = {},
                enabled = true
            )
        } else {
            AccessPointNameForm(
                target = example.target,
                names = savedNames,
                draft = draft,
                bssidParser = previewBssidParser,
                onDraftChange = {},
                focusClearing = focusClearing,
                save = { _, _ -> },
                cancel = {},
                enabled = true
            )
        }
    }
}

private enum class AccessPointEditorPreviewState(
    val target: AccessPointSheetPage.Editor = AccessPointSheetPage.Editor(),
    val draft: AccessPointNameDraft? = null
) {
    Current(
        AccessPointSheetPage.Editor(
            bssid = unnamedAccessPoint.bssid,
            ssid = Ssid("Home Wi-Fi with a long network name"),
            fromCurrentAccessPoint = true
        )
    ),
    Existing(AccessPointSheetPage.Editor(bssid = guestBssid)),
    Manual,
    Invalid(draft = AccessPointNameDraft(bssid = "00:11:22", name = " ")),
    Duplicate(draft = AccessPointNameDraft(bssid = officeBssid.value.replace(':', '-'), name = "Desk"))
}

private class AccessPointEditorPreviewProvider : PreviewParameterProvider<AccessPointEditorPreviewState> {
    override val values = AccessPointEditorPreviewState.entries.asSequence()

    override fun getDisplayName(index: Int) =
        AccessPointEditorPreviewState.entries[index].name
}

private val previewBssidParser = BssidParser { address ->
    officeBssid.takeIf { address == it.value.replace(':', '-') }
}

private const val MAX_NAME_LENGTH = 64

@Parcelize
internal data class AccessPointNameDraft(val bssid: String = "", val name: String = "") : Parcelable

@Composable
internal fun AccessPointNameEditor(
    target: AccessPointSheetPage.Editor,
    names: AccessPointNames,
    bssidParser: BssidParser,
    focusClearing: FocusClearingController,
    save: (Bssid, String) -> Unit,
    cancel: () -> Unit,
    enabled: Boolean
) {
    var draft by rememberSaveable {
        mutableStateOf(AccessPointNameDraft(name = target.bssid?.let(names::get)?.name.orEmpty()))
    }
    AccessPointNameForm(
        target = target,
        names = names,
        draft = draft,
        bssidParser = bssidParser,
        onDraftChange = { draft = it },
        focusClearing = focusClearing,
        save = save,
        cancel = cancel,
        enabled = enabled
    )
}

@Composable
private fun AccessPointNameForm(
    target: AccessPointSheetPage.Editor,
    names: AccessPointNames,
    draft: AccessPointNameDraft,
    bssidParser: BssidParser,
    onDraftChange: (AccessPointNameDraft) -> Unit,
    focusClearing: FocusClearingController,
    save: (Bssid, String) -> Unit,
    cancel: () -> Unit,
    enabled: Boolean
) {
    var submittedFromKeyboard by rememberSaveable { mutableStateOf(false) }
    val bssid = target.bssid ?: remember(draft.bssid, bssidParser) { bssidParser(draft.bssid) }
    val bssidError = if (target.bssid == null) manualBssidError(bssid, names) else null
    val visibleBssidError = bssidError.takeIf { draft.bssid.isNotEmpty() || submittedFromKeyboard }
    val trimmedName = draft.name.trim()
    val isNameValid = trimmedName.length in 1..MAX_NAME_LENGTH
    val nameError = !isNameValid && (draft.name.isNotEmpty() || submittedFromKeyboard)
    val canSave = enabled && bssidError == null && isNameValid
    val submit = {
        focusClearing.requestClearFocus()
        if (canSave) save(checkNotNull(bssid), trimmedName)
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(start = 16.dp, end = 16.dp, bottom = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        AccessPointEditorHeader(
            target = target,
            savedName = target.bssid?.let(names::get),
            modifier = Modifier.clearFocusOnTap(focusClearing)
        )
        if (target.bssid == null) {
            OutlinedTextField(
                value = draft.bssid,
                onValueChange = { onDraftChange(draft.copy(bssid = it)) },
                enabled = enabled,
                label = { Text(stringResource(R.string.bssid)) },
                singleLine = true,
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Ascii,
                    autoCorrectEnabled = false,
                    imeAction = ImeAction.Next
                ),
                isError = visibleBssidError != null,
                supportingText = visibleBssidError?.let { { Text(stringResource(it)) } },
                modifier = Modifier.fillMaxWidth()
            )
        }
        OutlinedTextField(
            value = draft.name,
            onValueChange = { onDraftChange(draft.copy(name = it)) },
            enabled = enabled,
            label = { Text(stringResource(R.string.access_point_name)) },
            singleLine = true,
            keyboardOptions = KeyboardOptions(
                capitalization = KeyboardCapitalization.Sentences,
                imeAction = ImeAction.Done
            ),
            keyboardActions = KeyboardActions(onDone = {
                submittedFromKeyboard = true
                submit()
            }),
            isError = nameError,
            supportingText = if (nameError) {
                { Text(stringResource(R.string.access_point_name_length, MAX_NAME_LENGTH)) }
            } else {
                null
            },
            modifier = Modifier.fillMaxWidth()
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedButton(
                onClick = cancel,
                enabled = enabled,
                modifier = Modifier.weight(1f).heightIn(min = 48.dp)
            ) {
                Text(stringResource(R.string.cancel))
            }
            Button(
                onClick = submit,
                enabled = canSave,
                modifier = Modifier.weight(2f).heightIn(min = 48.dp)
            ) {
                Text(stringResource(R.string.save_access_point_name))
            }
        }
    }
}

@StringRes
private fun manualBssidError(bssid: Bssid?, names: AccessPointNames): Int? =
    when {
        bssid == null -> R.string.invalid_bssid
        bssid in names.entries -> R.string.duplicate_access_point_bssid
        else -> null
    }

@Composable
private fun AccessPointEditorHeader(
    target: AccessPointSheetPage.Editor,
    savedName: AccessPointName?,
    modifier: Modifier = Modifier
) {
    val title = when {
        target.fromCurrentAccessPoint && savedName != null -> R.string.edit_current_access_point
        target.fromCurrentAccessPoint -> R.string.name_current_access_point
        target.bssid == null -> R.string.add_access_point_manually
        else -> R.string.edit_access_point_name
    }
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(
            text = stringResource(title),
            style = MaterialTheme.typography.titleLarge,
            modifier = Modifier.fillMaxWidth().semantics { heading() }
        )
        val ssid = target.ssid ?: savedName?.ssid
        if (ssid != null || target.fromCurrentAccessPoint) {
            NetworkIdentifier(R.string.ssid, ssid?.value ?: stringResource(R.string.unknown))
        }
        target.bssid?.let { NetworkIdentifier(R.string.bssid, it.value) }
    }
}

@Composable
private fun NetworkIdentifier(@StringRes label: Int, value: String) {
    Column {
        Text(
            text = stringResource(label),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        SelectionContainer {
            Text(text = value, style = MaterialTheme.typography.bodyMedium)
        }
    }
}
