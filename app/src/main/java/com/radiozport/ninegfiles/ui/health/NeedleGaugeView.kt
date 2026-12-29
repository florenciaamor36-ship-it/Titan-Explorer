package com.radiozport.ninegfiles.ui.health

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.util.AttributeSet
import android.view.View
import androidx.core.content.ContextCompat
import com.radiozport.ninegfiles.R
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin
import android.text.TextPaint
import android.text.TextUtils

/** Original candy-styled half-dial with a moving needle. Values are supplied by the OS monitor. */
class NeedleGaugeView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : View(context, attrs, defStyleAttr) {

    private val density = resources.displayMetrics.density
    private val arcPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeCap = Paint.Cap.ROUND }
    private val tickPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeCap = Paint.Cap.ROUND }
    private val needlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeCap = Paint.Cap.ROUND }
    private val hubPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { textAlign = Paint.Align.CENTER }
    private val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { textAlign = Paint.Align.CENTER }
    private val detailPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { textAlign = Paint.Align.CENTER }
    private val rect = RectF()
    private var label = ""
    private var detail = ""
    private var value: Int? = null
    private var accent = ContextCompat.getColor(context, R.color.md_theme_primary)
    private var progress = 0f
    private var maximum = 100

    init {
        accessibilityLiveRegion = ACCESSIBILITY_LIVE_REGION_POLITE
        contentDescription = "Medidor"
    }

    fun setReading(title: String, reading: Int?, detailText: String, accentColor: Int, maximumValue: Int = 100) {
        label = title
        maximum = maximumValue.coerceAtLeast(1)
        value = reading?.coerceIn(0, maximum)
        detail = detailText
        accent = accentColor
        progress = value?.div(maximum.toFloat()) ?: 0f
        contentDescription = if (value == null) "$label: no disponible. $detail" else "$label: ${value} de $maximum. $detail"
        invalidate()
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val desiredWidth = (170 * density).toInt()
        val desiredHeight = (164 * density).toInt()
        setMeasuredDimension(resolveSize(desiredWidth, widthMeasureSpec), resolveSize(desiredHeight, heightMeasureSpec))
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val w = width.toFloat()
        val h = height.toFloat()
        val cx = w / 2f
        val cy = h * .59f
        val radius = min(w * .36f, h * .40f)
        val stroke = 11f * density
        rect.set(cx - radius, cy - radius, cx + radius, cy + radius)

        labelPaint.color = ContextCompat.getColor(context, R.color.md_theme_onSurface)
        labelPaint.textSize = 13f * density
        labelPaint.typeface = android.graphics.Typeface.create("sans-serif-medium", android.graphics.Typeface.BOLD)
        canvas.drawText(label, cx, 17f * density, labelPaint)

        arcPaint.strokeWidth = stroke
        arcPaint.color = ContextCompat.getColor(context, R.color.md_theme_outlineVariant)
        canvas.drawArc(rect, 180f, 180f, false, arcPaint)

        if (value != null) {
            val sweep = progress * 180f
            arcPaint.color = accent
            canvas.drawArc(rect, 180f, sweep, false, arcPaint)
        }

        tickPaint.color = ContextCompat.getColor(context, R.color.md_theme_onSurfaceVariant)
        tickPaint.strokeWidth = 1.4f * density
        for (i in 0..10) {
            val angle = Math.toRadians((180.0 + i * 18.0))
            val inner = radius - 12f * density
            val outer = radius - if (i % 2 == 0) 4f * density else 7f * density
            canvas.drawLine(
                cx + cos(angle).toFloat() * inner,
                cy + sin(angle).toFloat() * inner,
                cx + cos(angle).toFloat() * outer,
                cy + sin(angle).toFloat() * outer,
                tickPaint
            )
        }

        if (value != null) {
            val angle = Math.toRadians(180.0 + progress * 180.0)
            val tip = radius * .77f
            needlePaint.color = ContextCompat.getColor(context, R.color.md_theme_onSurface)
            needlePaint.strokeWidth = 3f * density
            needlePaint.setShadowLayer(2f * density, 0f, 1f * density, 0x44000000)
            canvas.drawLine(cx, cy, cx + cos(angle).toFloat() * tip, cy + sin(angle).toFloat() * tip, needlePaint)
            needlePaint.clearShadowLayer()
        }

        hubPaint.color = ContextCompat.getColor(context, R.color.md_theme_secondary)
        canvas.drawCircle(cx, cy, 7f * density, hubPaint)
        hubPaint.color = ContextCompat.getColor(context, R.color.md_theme_surface)
        canvas.drawCircle(cx, cy, 3f * density, hubPaint)

        textPaint.color = value?.let { accent } ?: ContextCompat.getColor(context, R.color.md_theme_onSurfaceVariant)
        textPaint.textSize = 22f * density
        textPaint.typeface = android.graphics.Typeface.create("sans-serif", android.graphics.Typeface.BOLD)
        canvas.drawText(value?.let { if (maximum == 100) "$it%" else "$it/$maximum" } ?: "N/D", cx, h - 28f * density, textPaint)

        detailPaint.color = ContextCompat.getColor(context, R.color.md_theme_onSurfaceVariant)
        detailPaint.textSize = 10f * density
        detailPaint.typeface = android.graphics.Typeface.create("sans-serif", android.graphics.Typeface.NORMAL)
        val maxWidth = w - 16f * density
        val clipped = TextUtils.ellipsize(detail, TextPaint().apply {
            textSize = detailPaint.textSize
            typeface = detailPaint.typeface
        }, maxWidth, TextUtils.TruncateAt.END).toString()
        canvas.drawText(clipped, cx, h - 8f * density, detailPaint)
    }
}
