package hook.HyperBackscreen.batteryring

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PathMeasure
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface

/** 设置页和背屏共用这两条轨道。镜头之间的左右空隙各放一个读数。 */
internal class LensRenderer(
    geometry: BatteryRingGeometry.Profile,
    private val layout: BatteryRingLayout,
) {
    private val bounds = geometry.moduleBounds()
    private val tracks = geometry.ringPaths(BatteryRingStyle.INFO, layout.ringScalePercent)
    private val measures = tracks.map { PathMeasure(it, true) }
    private val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
    }
    private val label = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER
        typeface = Typeface.create(Typeface.DEFAULT, layout.percentTextWeight, false)
    }
    private val path = Path()
    private val gradients = arrayOfNulls<LinearGradient>(2)
    private val lastColors = arrayOfNulls<RingColors>(2)
    private val boxes = tracks.map { p -> RectF().also { p.computeBounds(it, true) } }

    fun draw(
        canvas: Canvas, data: LensData, battery: Float, batteryColors: RingColors,
        musicColors: RingColors?, sweepPhase: Float?, aod: Float,
    ) {
        val settings = layout.lenses
        val visibility = if (layout.aodVisible) 1f else 1f - aod
        stroke.strokeWidth = BatteryRingAod.strokeAt(layout.ringStrokeWidth, layout.aodStrokeWidth, aod)
        for (i in tracks.indices) {
            val metric = settings.metric(i)
            if (metric == LensMetric.OFF) continue
            val reading = data.reading(metric, settings.stepGoal, battery)
            val palette = when (metric) {
                LensMetric.BATTERY -> batteryColors
                LensMetric.MUSIC -> musicColors ?: RingColors.solid(metric.color)
                else -> RingColors.solid(metric.color)
            }.map { BatteryRingAod.fade(BatteryRingAod.blend(it, BatteryRingAod.dimmed(it), aod), visibility) }
            val unavailable = reading == LensReading.Unavailable
            if (layout.ringTrackVisible || unavailable) {
                stroke.color = palette.track
                canvas.drawPath(tracks[i], stroke)
            }
            if (reading.fraction > 0f) {
                val stop = measures[i].length * reading.fraction
                val line = if (reading.fraction >= 1f) tracks[i] else {
                    path.reset()
                    measures[i].getSegment(0f, stop, path, true)
                    path
                }
                stroke.color = palette.start
                if (palette.start != palette.end) {
                    if (lastColors[i] != palette) {
                        lastColors[i] = palette
                        val box = boxes[i]
                        gradients[i] = LinearGradient(box.left, box.top, box.right, box.bottom,
                            palette.start, palette.end, Shader.TileMode.CLAMP)
                    }
                    stroke.color = Color.BLACK
                    stroke.shader = gradients[i]
                }
                canvas.drawPath(line, stroke)
                stroke.shader = null
                if (metric == LensMetric.BATTERY && sweepPhase != null && aod < 1f) {
                    stroke.color = BatteryRingAod.fade(palette.sweep, 1f - aod)
                    chargeSweepSegments(sweepPhase, listOf(stop)).forEach { (_, from, to) ->
                        path.reset()
                        measures[i].getSegment(from, to, path, true)
                        canvas.drawPath(path, stroke)
                    }
                }
            }
            if (settings.showValues) {
                val x = bounds.centerX() + bounds.width() * if (i == 0) -0.35f else 0.35f
                label.textSize = layout.percentTextSize.coerceAtMost(32).toFloat()
                val maximum = bounds.width() * 0.29f
                val width = label.measureText(reading.text)
                if (width > maximum) label.textSize *= maximum / width
                label.color = if (unavailable) BatteryRingAod.fade(palette.text, 0.55f) else palette.text
                if (layout.percentShadowEnabled && aod < 1f) applyPercentShadow(label, (1f - aod) * visibility)
                else label.clearShadowLayer()
                canvas.drawText(reading.text, x, bounds.centerY() - (label.ascent() + label.descent()) / 2, label)
            }
        }
    }
}
