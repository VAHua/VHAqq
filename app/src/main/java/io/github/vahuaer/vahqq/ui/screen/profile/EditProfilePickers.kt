package io.github.vahuaer.vahqq.ui.screen.profile

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import io.github.vahuaer.vahqq.R
import io.github.vahuaer.vahqq.ui.LocalUiMode
import io.github.vahuaer.vahqq.ui.UiMode
import io.github.vahuaer.vahqq.ui.component.miuix.glass.LocalPageBackdrop
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import top.yukonga.miuix.kmp.basic.Text as MiuixText
import top.yukonga.miuix.kmp.glass.GlassDialog
import top.yukonga.miuix.kmp.glass.GlassDialogButton
import top.yukonga.miuix.kmp.theme.MiuixTheme

/**
 * 「编辑资料」里生日 / 地区的选择弹层。
 *
 * 说明：这两项宿主没有可用的读写接口（`UserProfile` 不含它们，Kernel 也没暴露），
 * 所以先做成本地选择器，选完写 `EditProfileExtras`（本机生效、跨重启保留）。
 * 地区用省级列表（QQ 的原生资料页是两级联动，这里简化到省，选完可再手动补市）。
 */
internal val RegionOptions: List<String> = listOf(
    "北京", "上海", "天津", "重庆",
    "河北", "山西", "辽宁", "吉林", "黑龙江",
    "江苏", "浙江", "安徽", "福建", "江西", "山东",
    "河南", "湖北", "湖南", "广东", "海南",
    "四川", "贵州", "云南", "陕西", "甘肃", "青海",
    "内蒙古", "广西", "西藏", "宁夏", "新疆",
    "香港", "澳门", "台湾",
    "海外",
)

/** 生日选择：两套 UI 都用 Material 的日期选择器（Miuix 没有等价组件），保证行为一致。 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun EditProfileBirthdayPicker(
    show: Boolean,
    onDismiss: () -> Unit,
    onPick: (String) -> Unit,
) {
    if (!show) return
    val state = rememberDatePickerState()
    DatePickerDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(
                onClick = {
                    val millis = state.selectedDateMillis
                    if (millis != null) {
                        val text = SimpleDateFormat("yyyy年M月d日", Locale.CHINA).format(Date(millis))
                        onPick(text)
                    }
                    onDismiss()
                },
            ) { Text(stringResource(R.string.done)) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) }
        },
    ) {
        DatePicker(state = state)
    }
}

/** 地区选择：Material 用 AlertDialog，Miuix 用玻璃对话框，列表内容一致。 */
@Composable
internal fun EditProfileRegionPicker(
    show: Boolean,
    current: String,
    onDismiss: () -> Unit,
    onPick: (String) -> Unit,
) {
    if (!show) return
    when (LocalUiMode.current) {
        UiMode.Material -> AlertDialog(
            onDismissRequest = onDismiss,
            title = { Text(stringResource(R.string.edit_profile_region)) },
            text = {
                Column(
                    modifier = Modifier
                        .heightIn(max = 380.dp)
                        .verticalScroll(rememberScrollState()),
                ) {
                    RegionOptions.forEach { region ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onPick(region) }
                                .padding(vertical = 4.dp),
                        ) {
                            RadioButton(selected = region == current, onClick = { onPick(region) })
                            Text(
                                text = region,
                                modifier = Modifier.padding(top = 12.dp, start = 4.dp),
                            )
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) }
            },
        )

        UiMode.Miuix -> {
            val backdrop = LocalPageBackdrop.current
            GlassDialog(
                show = true,
                onDismissRequest = onDismiss,
                backdrop = backdrop,
                title = stringResource(R.string.edit_profile_region),
            ) {
                Column(
                    modifier = Modifier
                        .heightIn(max = 420.dp)
                        .verticalScroll(rememberScrollState()),
                ) {
                    RegionOptions.forEach { region ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onPick(region) }
                                .padding(vertical = 10.dp, horizontal = 4.dp),
                        ) {
                            MiuixText(
                                text = region,
                                style = MiuixTheme.textStyles.body1,
                            )
                        }
                    }
                }
                GlassDialogButton(onClick = onDismiss, modifier = Modifier.fillMaxWidth()) {
                    MiuixText(text = stringResource(R.string.cancel), style = MiuixTheme.textStyles.button)
                }
            }
        }
    }
}
