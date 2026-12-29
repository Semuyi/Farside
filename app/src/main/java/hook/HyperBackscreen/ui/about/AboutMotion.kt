package hook.HyperBackscreen.ui.about

internal object AboutMotion {
    const val TITLE_START = 0.45f

    fun progress(firstIndex: Int, offset: Int, spacerSize: Int): Float = when {
        firstIndex > 0 -> 1f
        spacerSize <= 0 -> 0f
        else -> (offset.toFloat() / spacerSize).coerceIn(0f, 1f)
    }

    enum class Part(private val start: Float, val end: Float) {
        VERSION(0.05f, 0.20f),
        NAME(0.20f, 0.35f),
        LOGO(0.35f, 0.50f);

        fun fraction(progress: Float): Float = ((progress - start) / (end - start)).coerceIn(0f, 1f)
    }
}
