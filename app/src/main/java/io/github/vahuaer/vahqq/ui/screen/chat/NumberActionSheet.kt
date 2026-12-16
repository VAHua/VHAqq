package io.github.vahuaer.vahqq.ui.screen.chat

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.provider.ContactsContract
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import io.github.vahuaer.vahqq.R
import io.github.vahuaer.vahqq.data.source.AppDataSources
import io.github.vahuaer.vahqq.ui.LocalUiMode
import io.github.vahuaer.vahqq.ui.UiMode
import io.github.vahuaer.vahqq.ui.component.miuix.glass.LocalPageBackdrop
import top.yukonga.miuix.kmp.glass.GlassDialog
import top.yukonga.miuix.kmp.glass.GlassDialogButton
import top.yukonga.miuix.kmp.basic.Text as MiuixText
import top.yukonga.miuix.kmp.theme.MiuixTheme
import io.github.vahuaer.vahqq.ui.navigation3.LocalNavigator
import io.github.vahuaer.vahqq.ui.navigation3.Route

/**
 * 聊天里识别出的「疑似 QQ 号 / 电话号码」被点击后的操作面板。
 *
 * 四项动作：复制、呼叫、添加到手机通讯录、找人/群。
 * 用普通 [Dialog] 实现（不用 ModalBottomSheet），这样 Material / Miuix 两套 UI 可以共用同一份。
 */
@Composable
internal fun NumberActionSheet(
    number: String,
    kind: LinkSpanKind,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val navigator = LocalNavigator.current
    val isPhone = kind == LinkSpanKind.PHONE
    val copiedHint = stringResource(R.string.chat_number_copied)
    val failedHint = stringResource(R.string.chat_number_action_failed)
    val addContactFailed = stringResource(R.string.chat_number_add_contact_failed)

    if (LocalUiMode.current == UiMode.Miuix) {
        // Miuix 风格：HyperOS 玻璃对话框 + 竖排操作按钮（与分组弹层同一套写法）。
        GlassDialog(
            show = true,
            onDismissRequest = onDismiss,
            backdrop = LocalPageBackdrop.current,
            title = number,
        ) {
            NumberActionButtonMiuix(stringResource(R.string.chat_number_copy)) {
                copyNumber(context, number)
                Toast.makeText(context, copiedHint, Toast.LENGTH_SHORT).show()
                onDismiss()
            }
            NumberActionButtonMiuix(stringResource(R.string.chat_number_call)) {
                onDismiss()
                if (!dialNumber(context, number, isPhone)) {
                    Toast.makeText(context, failedHint, Toast.LENGTH_SHORT).show()
                }
            }
            NumberActionButtonMiuix(stringResource(R.string.chat_number_add_contact)) {
                onDismiss()
                if (!addToContacts(context, number, isPhone)) {
                    Toast.makeText(context, addContactFailed, Toast.LENGTH_SHORT).show()
                }
            }
            NumberActionButtonMiuix(stringResource(R.string.chat_number_find)) {
                onDismiss()
                val opened = AppDataSources.hostPageSource?.openNativeAddContact(number) == true
                if (!opened) navigator.push(Route.GlobalSearch(number))
            }
        }
        return
    }

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.45f))
                .clickable(onClick = onDismiss),
            contentAlignment = Alignment.BottomCenter,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp)
                    .background(MaterialTheme.colorScheme.surface, RoundedCornerShape(20.dp))
                    .padding(vertical = 8.dp),
            ) {
                Text(
                    text = number,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 12.dp),
                )
                NumberActionRow(stringResource(R.string.chat_number_copy)) {
                    copyNumber(context, number)
                    Toast.makeText(context, copiedHint, Toast.LENGTH_SHORT).show()
                    onDismiss()
                }
                NumberActionRow(stringResource(R.string.chat_number_call)) {
                    onDismiss()
                    if (dialNumber(context, number, isPhone)) {
                        // 交给系统拨号盘，无需额外提示。
                    } else {
                        Toast.makeText(context, failedHint, Toast.LENGTH_SHORT).show()
                    }
                }
                NumberActionRow(stringResource(R.string.chat_number_add_contact)) {
                    onDismiss()
                    if (!addToContacts(context, number, isPhone)) {
                        Toast.makeText(context, addContactFailed, Toast.LENGTH_SHORT).show()
                    }
                }
                NumberActionRow(stringResource(R.string.chat_number_find)) {
                    onDismiss()
                    val opened = AppDataSources.hostPageSource?.openNativeAddContact(number) == true
                    if (!opened) navigator.push(Route.GlobalSearch(number))
                }
            }
        }
    }
}

@Composable
private fun NumberActionRow(text: String, onClick: () -> Unit) {
    Text(
        text = text,
        style = MaterialTheme.typography.bodyLarge,
        color = MaterialTheme.colorScheme.onSurface,
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 20.dp, vertical = 14.dp),
    )
}

private fun copyNumber(context: Context, number: String) {
    val manager = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
    manager?.setPrimaryClip(ClipData.newPlainText("ModernQQ number", number))
}

/** 电话号码走系统拨号盘；QQ 号只做复制/找人（不提供呼叫）。 */
private fun dialNumber(context: Context, number: String, isPhone: Boolean): Boolean {
    if (!isPhone) return false
    val intent = Intent(Intent.ACTION_DIAL, android.net.Uri.parse("tel:$number"))
        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    return runCatching { context.startActivity(intent) }.isSuccess
}

/** 打开系统「新建联系人」并把号码填进去。 */
private fun addToContacts(context: Context, number: String, isPhone: Boolean): Boolean {
    if (!isPhone) return false
    val intent = Intent(Intent.ACTION_INSERT).apply {
        type = ContactsContract.Contacts.CONTENT_TYPE
        putExtra(ContactsContract.Intents.Insert.PHONE, number)
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    return runCatching { context.startActivity(intent) }.isSuccess
}

@Composable
private fun NumberActionButtonMiuix(text: String, onClick: () -> Unit) {
    GlassDialogButton(onClick = onClick, modifier = Modifier.fillMaxWidth()) {
        MiuixText(text = text, style = MiuixTheme.textStyles.button)
    }
}
