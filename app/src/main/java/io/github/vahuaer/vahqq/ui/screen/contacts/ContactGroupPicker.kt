package io.github.vahuaer.vahqq.ui.screen.contacts

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import io.github.vahuaer.vahqq.R
import io.github.vahuaer.vahqq.data.model.TagGroup
import io.github.vahuaer.vahqq.ui.LocalUiMode
import io.github.vahuaer.vahqq.ui.UiMode
import io.github.vahuaer.vahqq.ui.component.miuix.glass.LocalPageBackdrop
import top.yukonga.miuix.kmp.basic.Text as MiuixText
import top.yukonga.miuix.kmp.glass.GlassDialog
import top.yukonga.miuix.kmp.glass.GlassDialogButton
import top.yukonga.miuix.kmp.theme.MiuixTheme

/**
 * 「分组」选择弹层：列出宿主 QQ 的原生分组，点一项就调 `setFriendGroup` 把好友移过去。
 *
 * 两套 UI 各用各自的原生弹层实现（Material = AlertDialog，Miuix = HyperOS 玻璃对话框）。
 */
@Composable
internal fun ContactGroupPicker(
    show: Boolean,
    groups: List<TagGroup>,
    currentName: String,
    onDismiss: () -> Unit,
    onPick: (TagGroup) -> Unit,
) {
    if (!show) return
    when (LocalUiMode.current) {
        UiMode.Material -> AlertDialog(
            onDismissRequest = onDismiss,
            title = { Text(stringResource(R.string.contact_group_pick)) },
            text = {
                Column(modifier = Modifier.heightIn(max = 380.dp).verticalScroll(rememberScrollState())) {
                    if (groups.isEmpty()) {
                        Text(stringResource(R.string.tags_empty))
                    } else {
                        groups.forEach { group ->
                            androidx.compose.foundation.layout.Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onPick(group) }
                                    .padding(vertical = 4.dp),
                            ) {
                                RadioButton(selected = group.name == currentName, onClick = { onPick(group) })
                                Text(text = group.name, modifier = Modifier.padding(top = 12.dp, start = 4.dp))
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = onDismiss) { Text(stringResource(R.string.tags_done)) }
            },
        )

        UiMode.Miuix -> GlassDialog(
            show = show,
            onDismissRequest = onDismiss,
            backdrop = LocalPageBackdrop.current,
            title = stringResource(R.string.contact_group_pick),
        ) {
            Column(modifier = Modifier.heightIn(max = 360.dp).verticalScroll(rememberScrollState())) {
                if (groups.isEmpty()) {
                    MiuixText(
                        text = stringResource(R.string.tags_empty),
                        style = MiuixTheme.textStyles.paragraph,
                    )
                } else {
                    groups.forEach { group ->
                        MiuixText(
                            text = if (group.name == currentName) "✓ ${group.name}" else group.name,
                            style = MiuixTheme.textStyles.main,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onPick(group) }
                                .padding(vertical = 8.dp),
                        )
                    }
                }
            }
            GlassDialogButton(onClick = onDismiss, modifier = Modifier.fillMaxWidth()) {
                MiuixText(text = stringResource(R.string.tags_done), style = MiuixTheme.textStyles.button)
            }
        }
    }
}
