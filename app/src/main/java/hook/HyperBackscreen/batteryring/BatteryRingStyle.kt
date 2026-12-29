package hook.HyperBackscreen.batteryring

import androidx.annotation.StringRes
import hook.HyperBackscreen.R

/**
 * 电量线条的样式。
 *
 * [CONTOUR] 沿模组外缘显示电量，[TWIN] 依次填充下环和上环。
 * [INFO] 为两个镜头分别选择数据，每个镜头都使用完整一圈。
 */
internal enum class BatteryRingStyle(
    val prefValue: String,
    @get:StringRes val labelRes: Int,
) {
    CONTOUR("contour", R.string.battery_ring_style_contour),
    TWIN("twin", R.string.battery_ring_style_twin),
    INFO("info", R.string.battery_ring_style_info);

    companion object {
        /** 默认样式：升级上来的机器沿用原来的连体轮廓，观感不变。 */
        val DEFAULT = CONTOUR

        fun fromPref(value: String?): BatteryRingStyle =
            entries.firstOrNull { it.prefValue == value } ?: DEFAULT
    }
}
