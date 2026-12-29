package hook.HyperBackscreen.ui.function

import hook.HyperBackscreen.ui.components.DialogButtonRow
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import hook.HyperBackscreen.R
import top.yukonga.miuix.kmp.basic.NumberPicker

/**
 * 「定时关闭背屏」的时间选择：小时 + 分钟两列，整分钟可选。
 *
 * 结果按「当天第几分钟」回传，格式化交给 `RearScreenSchedule.format`，
 * 避免两边各写一份补零逻辑。
 */
@Composable
internal fun RearScreenScheduleTimeDialog(
    minutes: Int,
    onHour: (Int) -> Unit,
    onMinute: (Int) -> Unit,
    onApply: () -> Unit,
    onCancel: () -> Unit
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            NumberPicker(
                value = minutes / 60,
                onValueChange = onHour,
                range = 0..23,
                modifier = Modifier.weight(1f)
            )
            NumberPicker(
                value = minutes % 60,
                onValueChange = onMinute,
                range = 0..59,
                modifier = Modifier.weight(1f)
            )
        }
        DialogButtonRow(
            modifier = Modifier.padding(top = 12.dp),
            secondaryText = stringResource(R.string.common_cancel),
            onSecondary = onCancel,
            primaryText = stringResource(R.string.common_confirm),
            onPrimary = onApply
        )
    }
}
