package io.github.vahuaer.vahqq.ui.screen.chat

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.ui.Alignment
import androidx.compose.ui.text.font.FontWeight
import io.github.vahuaer.vahqq.ui.component.ChatAvatar
import io.github.vahuaer.vahqq.ui.component.rememberContactAvatarPath
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import io.github.vahuaer.vahqq.R
import io.github.vahuaer.vahqq.data.model.ContactItem
import io.github.vahuaer.vahqq.ui.LocalUiMode
import io.github.vahuaer.vahqq.ui.UiMode
import io.github.vahuaer.vahqq.ui.component.miuix.glass.LocalPageBackdrop
import top.yukonga.miuix.kmp.basic.Text as MiuixText
import top.yukonga.miuix.kmp.glass.GlassDialog
import top.yukonga.miuix.kmp.theme.MiuixTheme

/**
 * 「名片」发送前选好友：列出宿主好友，点一个就把 TA 的名片发到当前会话。
 *
 * 两套 UI 各用各自的原生弹层（Material = AlertDialog，Miuix = HyperOS 玻璃对话框）。
 */
@Composable
internal fun ContactCardPicker(
    show: Boolean,
    contacts: List<ContactItem>?,
    onDismiss: () -> Unit,
    onPick: (ContactItem) -> Unit,
) {
    if (!show) return
    when (LocalUiMode.current) {
        UiMode.Material -> AlertDialog(
            onDismissRequest = onDismiss,
            title = { Text(stringResource(R.string.chat_contact_card_pick)) },
            text = {
                Column(
                    modifier = Modifier
                        .heightIn(max = 380.dp)
                        .verticalScroll(rememberScrollState()),
                ) {
                    if (contacts == null) {
                        Text(stringResource(R.string.chat_contact_card_loading))
                    } else if (contacts.isEmpty()) {
                        Text(stringResource(R.string.chat_contact_card_empty))
                    } else {
                        contacts.groupBy { contact -> letterLabel(contact.letter) }
                            .toSortedMap()
                            .forEach { (letter, group) ->
                                Text(
                                    text = letter,
                                    fontWeight = FontWeight.Medium,
                                    modifier = Modifier.padding(top = 12.dp, bottom = 4.dp),
                                )
                                group.forEach { contact ->
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable { onPick(contact) }
                                            .padding(vertical = 8.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        ChatAvatar(
                                            name = contact.name,
                                            seed = contact.avatarSeed,
                                            size = 36.dp,
                                            avatarPath = rememberContactAvatarPath(
                                                contact.id,
                                                contact.avatarPath,
                                            ),
                                        )
                                        Spacer(Modifier.width(12.dp))
                                        Text(text = contact.name)
                                    }
                                }
                            }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) }
            },
        )

        UiMode.Miuix -> GlassDialog(
            show = show,
            onDismissRequest = onDismiss,
            backdrop = LocalPageBackdrop.current,
            title = stringResource(R.string.chat_contact_card_pick),
        ) {
            Column(
                modifier = Modifier
                    .heightIn(max = 360.dp)
                    .verticalScroll(rememberScrollState()),
            ) {
                if (contacts == null) {
                    MiuixText(
                        text = stringResource(R.string.chat_contact_card_loading),
                        style = MiuixTheme.textStyles.paragraph,
                    )
                } else if (contacts.isEmpty()) {
                    MiuixText(
                        text = stringResource(R.string.chat_contact_card_empty),
                        style = MiuixTheme.textStyles.paragraph,
                    )
                } else {
                    contacts.groupBy { contact -> letterLabel(contact.letter) }
                        .toSortedMap()
                        .forEach { (letter, group) ->
                            MiuixText(
                                text = letter,
                                style = MiuixTheme.textStyles.footnote1,
                                modifier = Modifier.padding(top = 10.dp, bottom = 2.dp),
                            )
                            group.forEach { contact ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { onPick(contact) }
                                        .padding(vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    ChatAvatar(
                                        name = contact.name,
                                        seed = contact.avatarSeed,
                                        size = 36.dp,
                                        avatarPath = rememberContactAvatarPath(
                                            contact.id,
                                            contact.avatarPath,
                                        ),
                                    )
                                    Spacer(Modifier.width(12.dp))
                                    MiuixText(
                                        text = contact.name,
                                        style = MiuixTheme.textStyles.main,
                                    )
                                }
                            }
                        }
                }
            }
        }
    }
}

/** 首字母分组标签：A-Z 原样大写，其它统一归到 `#`（与联系人列表一致）。 */
private fun letterLabel(letter: Char): String {
    val upper = letter.uppercaseChar()
    return if (upper in 'A'..'Z') upper.toString() else "#"
}
