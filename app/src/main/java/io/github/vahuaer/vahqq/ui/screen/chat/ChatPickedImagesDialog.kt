package io.github.vahuaer.vahqq.ui.screen.chat

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Image
import androidx.compose.material3.Button
import androidx.compose.material3.Icon as MaterialIcon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text as MaterialText
import androidx.compose.material3.TextButton as MaterialTextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.vahuaer.vahqq.R
import io.github.vahuaer.vahqq.ui.LocalUiMode
import io.github.vahuaer.vahqq.ui.UiMode
import io.github.vahuaer.vahqq.ui.component.material.ExpressiveAlertDialog
import io.github.vahuaer.vahqq.ui.component.miuix.glass.LocalPageBackdrop
import io.github.vahuaer.vahqq.ui.component.rememberLocalImage
import top.yukonga.miuix.kmp.basic.Icon as MiuixIcon
import top.yukonga.miuix.kmp.basic.Text as MiuixText
import top.yukonga.miuix.kmp.basic.TextButton as MiuixTextButton
import top.yukonga.miuix.kmp.glass.GlassDialog
import top.yukonga.miuix.kmp.glass.GlassDialogButton
import top.yukonga.miuix.kmp.glass.GlassDialogButtonRole
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.extended.Image
import top.yukonga.miuix.kmp.theme.MiuixTheme
import java.io.File

/** 相册选中、发送前待处理的一张图片（可被 QQ 图片编辑器替换路径）。 */
internal data class PickedImageDraft(
    val path: String,
    val width: Int,
    val height: Int,
    val edited: Boolean = false,
)

/**
 * 相册选图后的发送前确认层：列出已选图片，每张可打开 QQ 自带图片编辑器（裁剪/涂鸦/马赛克），
 * 确认后统一发送。两套 UI 视觉各自实现，交互一致。
 */
@Composable
internal fun PickedImagesEditDialog(
    images: List<PickedImageDraft>,
    onEdit: (Int) -> Unit,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    if (images.isEmpty()) return
    when (LocalUiMode.current) {
        UiMode.Material -> PickedImagesEditDialogMaterial(images, onEdit, onConfirm, onDismiss)
        UiMode.Miuix -> PickedImagesEditDialogMiuix(images, onEdit, onConfirm, onDismiss)
    }
}

@Composable
private fun PickedImagesEditDialogMaterial(
    images: List<PickedImageDraft>,
    onEdit: (Int) -> Unit,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    ExpressiveAlertDialog(show = true, onDismissRequest = onDismiss) {
        MaterialText(
            text = stringResource(R.string.chat_image_edit_dialog_title),
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onSurface,
        )
        Spacer(Modifier.height(6.dp))
        MaterialText(
            text = stringResource(R.string.chat_image_edit_dialog_summary, images.size),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(12.dp))
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 280.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            images.forEachIndexed { index, draft ->
                PickedImageRowMaterial(draft = draft, onEdit = { onEdit(index) })
            }
        }
        Spacer(Modifier.height(12.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.End,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            MaterialTextButton(onClick = onDismiss) {
                MaterialText(stringResource(R.string.cancel))
            }
            Spacer(Modifier.width(8.dp))
            Button(onClick = onConfirm) {
                MaterialText(
                    stringResource(R.string.chat_image_edit_dialog_send, images.size),
                )
            }
        }
    }
}

@Composable
private fun PickedImageRowMaterial(draft: PickedImageDraft, onEdit: () -> Unit) {
    val bitmap = rememberLocalImage(draft.path, maxDimension = 256)
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(64.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant),
            contentAlignment = Alignment.Center,
        ) {
            if (bitmap != null) {
                Image(
                    bitmap = bitmap,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.matchParentSize(),
                )
            } else {
                MaterialIcon(
                    imageVector = Icons.Filled.Image,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            MaterialText(
                text = File(draft.path).name,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            MaterialText(
                text = if (draft.edited) {
                    stringResource(R.string.chat_image_edit_dialog_edited)
                } else {
                    "${draft.width} × ${draft.height}"
                },
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
            )
        }
        Spacer(Modifier.width(8.dp))
        MaterialTextButton(onClick = onEdit) {
            MaterialText(stringResource(R.string.chat_image_edit_dialog_edit))
        }
    }
}

@Composable
private fun PickedImagesEditDialogMiuix(
    images: List<PickedImageDraft>,
    onEdit: (Int) -> Unit,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    GlassDialog(
        show = true,
        onDismissRequest = onDismiss,
        backdrop = LocalPageBackdrop.current,
        title = stringResource(R.string.chat_image_edit_dialog_title),
        summary = stringResource(R.string.chat_image_edit_dialog_summary, images.size),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 280.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            images.forEachIndexed { index, draft ->
                PickedImageRowMiuix(draft = draft, onEdit = { onEdit(index) })
            }
        }
        Spacer(Modifier.height(14.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            GlassDialogButton(
                onClick = onDismiss,
                modifier = Modifier.weight(1f),
            ) {
                MiuixText(
                    text = stringResource(R.string.cancel),
                    style = MiuixTheme.textStyles.button,
                )
            }
            GlassDialogButton(
                onClick = onConfirm,
                modifier = Modifier.weight(1f),
                role = GlassDialogButtonRole.Primary,
            ) {
                MiuixText(
                    text = stringResource(R.string.chat_image_edit_dialog_send, images.size),
                    style = MiuixTheme.textStyles.button,
                )
            }
        }
    }
}

@Composable
private fun PickedImageRowMiuix(draft: PickedImageDraft, onEdit: () -> Unit) {
    val colorScheme = MiuixTheme.colorScheme
    val bitmap = rememberLocalImage(draft.path, maxDimension = 256)
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(64.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(colorScheme.surfaceVariant),
            contentAlignment = Alignment.Center,
        ) {
            if (bitmap != null) {
                Image(
                    bitmap = bitmap,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.matchParentSize(),
                )
            } else {
                MiuixIcon(
                    imageVector = MiuixIcons.Image,
                    contentDescription = null,
                    tint = colorScheme.onSurfaceVariantSummary,
                )
            }
        }
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            MiuixText(
                text = File(draft.path).name,
                fontSize = 14.sp,
                color = colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            MiuixText(
                text = if (draft.edited) {
                    stringResource(R.string.chat_image_edit_dialog_edited)
                } else {
                    "${draft.width} × ${draft.height}"
                },
                fontSize = 12.sp,
                color = colorScheme.onSurfaceVariantSummary,
                maxLines = 1,
            )
        }
        Spacer(Modifier.width(8.dp))
        MiuixTextButton(
            text = stringResource(R.string.chat_image_edit_dialog_edit),
            onClick = onEdit,
        )
    }
}
