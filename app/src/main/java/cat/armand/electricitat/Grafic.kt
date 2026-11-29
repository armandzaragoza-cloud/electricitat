package cat.armand.electricitat

import android.content.Context
import android.graphics.Canvas
import android.graphics.DashPathEffect
import android.graphics.Paint
import android.graphics.RectF
import android.util.AttributeSet
import android.view.MotionEvent
import android.view.View
import java.util.Locale

/** Gràfic de barres de les 24 hores. Es pot tocar o arrossegar el dit per a vore cada preu. */
class Grafic(ctx: Context, attrs: AttributeSet?) : View(ctx, attrs) {

    var hores: List<Hora> = emptyList()
        set(v) { field = v; seleccio = -1; invalidate() }
    var actual = -1
        set(v) { field = v; invalidate() }
    var color: (Hora) -> Int = { 0xFF888888.toInt() }
    var enSeleccionar: ((Int) -> Unit)? = null
    var seleccio = -1
        private set

    private val d = resources.displayMetrics.density
    private val loc: Locale = Locale.forLanguageTag("ca-ES")
    private val pBarra = Paint(Paint.ANTI_ALIAS_FLAG)
    private val pText = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textSize = 11 * d; textAlign = Paint.Align.CENTER; color = ctx.getColor(R.color.tinta2)
    }
    private val pValor = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textSize = 13 * d; textAlign = Paint.Align.CENTER; isFakeBoldText = true
        color = ctx.getColor(R.color.tinta)
    }
    private val pMitja = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE; strokeWidth = 1.5f * d
        pathEffect = DashPathEffect(floatArrayOf(6 * d, 4 * d), 0f)
        color = ctx.getColor(R.color.tinta2)
    }
    private val pMarc = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE; strokeWidth = 2.5f * d; color = ctx.getColor(R.color.tinta)
    }
    private val r = RectF()

    override fun onDraw(c: Canvas) {
        super.onDraw(c)
        val n = hores.size
        if (n == 0) return
        val dalt = 24 * d
        val baix = height - 20 * d
        val amp = width.toFloat() / n
        val maxim = hores.maxOf { it.preu } * 1.05
        val escala = ((baix - dalt) / maxim).toFloat()
        val radi = 3 * d

        for (i in 0 until n) {
            val h = hores[i]
            val y = baix - (h.preu * escala).toFloat()
            r.set(i * amp + amp * 0.14f, y, (i + 1) * amp - amp * 0.14f, baix)
            pBarra.color = color(h)
            pBarra.alpha = if (seleccio >= 0 && seleccio != i) 100 else 255
            c.drawRoundRect(r, radi, radi, pBarra)
            if (i == actual) c.drawRoundRect(r, radi, radi, pMarc)
            if (h.hora % 3 == 0) c.drawText(h.etiqueta, i * amp + amp / 2, height - 4 * d, pText)
        }

        val mitja = hores.map { it.preu }.average()
        val ym = baix - (mitja * escala).toFloat()
        c.drawLine(0f, ym, width.toFloat(), ym, pMitja)

        val idx = if (seleccio >= 0) seleccio else actual
        if (idx in hores.indices) {
            val h = hores[idx]
            val y = baix - (h.preu * escala).toFloat()
            val text = String.format(loc, "%.3f", h.preu)
            val mig = pValor.measureText(text) / 2
            val x = (idx * amp + amp / 2).coerceAtMost(width - mig).coerceAtLeast(mig)
            c.drawText(text, x, (y - 7 * d).coerceAtLeast(14 * d), pValor)
        }
    }

    override fun onTouchEvent(e: MotionEvent): Boolean {
        if (hores.isEmpty()) return false
        when (e.actionMasked) {
            MotionEvent.ACTION_DOWN, MotionEvent.ACTION_MOVE -> {
                parent?.requestDisallowInterceptTouchEvent(true)
                val i = (e.x / (width.toFloat() / hores.size)).toInt().coerceIn(0, hores.size - 1)
                if (i != seleccio) {
                    seleccio = i
                    enSeleccionar?.invoke(i)
                    invalidate()
                }
            }
            MotionEvent.ACTION_UP -> {
                parent?.requestDisallowInterceptTouchEvent(false)
                performClick()
            }
            MotionEvent.ACTION_CANCEL -> parent?.requestDisallowInterceptTouchEvent(false)
        }
        return true
    }

    override fun performClick(): Boolean {
        super.performClick()
        return true
    }
}
