package cat.armand.electricitat

import android.app.Activity
import android.graphics.Typeface
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.widget.LinearLayout
import android.widget.TextView
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale

class MainActivity : Activity() {

    private val zona: ZoneId = ZoneId.of("Europe/Madrid")
    private val loc: Locale = Locale.forLanguageTag("ca-ES")

    private var avui: List<Hora>? = null
    private var dema: List<Hora>? = null
    private var diaAvui: LocalDate? = null
    private var mostraDema = false
    private var carregant = false

    private lateinit var subtitol: TextView
    private lateinit var araEtiqueta: TextView
    private lateinit var araPreu: TextView
    private lateinit var araNivell: TextView
    private lateinit var araDetall: TextView
    private lateinit var botoAvui: TextView
    private lateinit var botoDema: TextView
    private lateinit var seleccio: TextView
    private lateinit var grafic: Grafic
    private lateinit var minPreu: TextView
    private lateinit var minHora: TextView
    private lateinit var mitjaPreu: TextView
    private lateinit var maxPreu: TextView
    private lateinit var maxHora: TextView
    private lateinit var franjaTitol: TextView
    private lateinit var franja: TextView
    private lateinit var franjaDetall: TextView
    private lateinit var llista: LinearLayout
    private lateinit var estat: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        subtitol = findViewById(R.id.subtitol)
        araEtiqueta = findViewById(R.id.araEtiqueta)
        araPreu = findViewById(R.id.araPreu)
        araNivell = findViewById(R.id.araNivell)
        araDetall = findViewById(R.id.araDetall)
        botoAvui = findViewById(R.id.botoAvui)
        botoDema = findViewById(R.id.botoDema)
        seleccio = findViewById(R.id.seleccio)
        grafic = findViewById(R.id.grafic)
        minPreu = findViewById(R.id.minPreu)
        minHora = findViewById(R.id.minHora)
        mitjaPreu = findViewById(R.id.mitjaPreu)
        maxPreu = findViewById(R.id.maxPreu)
        maxHora = findViewById(R.id.maxHora)
        franjaTitol = findViewById(R.id.franjaTitol)
        franja = findViewById(R.id.franja)
        franjaDetall = findViewById(R.id.franjaDetall)
        llista = findViewById(R.id.llista)
        estat = findViewById(R.id.estat)

        botoAvui.setOnClickListener { mostraDema = false; pinta() }
        botoDema.setOnClickListener {
            if (dema != null) { mostraDema = true; pinta() }
        }
        findViewById<View>(R.id.refresca).setOnClickListener { carrega(true) }
        grafic.enSeleccionar = { i -> mostraSeleccio(i) }
    }

    override fun onResume() {
        super.onResume()
        carrega(false)
    }

    private fun ara(): ZonedDateTime = ZonedDateTime.now(zona)

    private fun carrega(forca: Boolean) {
        if (carregant) return
        carregant = true
        estat.text = "Carregant preus…"
        val hui = ara().toLocalDate()
        Thread {
            val a = Dades.obte(this, hui, forca)
            // Els preus de demà es publiquen cap a les 20:15; abans no cal insistir
            val d = Dades.obte(this, hui.plusDays(1), forca)
            runOnUiThread {
                carregant = false
                if (!isFinishing) {
                    diaAvui = hui
                    avui = a
                    dema = d
                    if (d == null) mostraDema = false
                    pinta()
                }
            }
        }.start()
    }

    private fun preu(p: Double) = String.format(loc, "%.3f", p)
    private fun rang(h: Int) = String.format(loc, "%02d–%02d h", h, (h + 1) % 24)

    private fun colorNivell(n: Int) = getColor(
        when (n) { 0 -> R.color.verd; 1 -> R.color.groc; else -> R.color.roig }
    )

    private fun nomNivell(n: Int) = when (n) { 0 -> "Barat"; 1 -> "Normal"; else -> "Car" }

    private fun indexActual(h: List<Hora>): Int {
        val ara = ara().hour
        return h.indexOfFirst { it.hora == ara }
    }

    private fun pinta() {
        val hui = diaAvui ?: ara().toLocalDate()
        val fmt = DateTimeFormatter.ofPattern("EEEE d 'de' MMMM", loc)

        // Pestanyes
        val tinta = getColor(R.color.tinta)
        val tintaOn = getColor(R.color.accent_text)
        botoAvui.setBackgroundResource(if (!mostraDema) R.drawable.bg_pill_on else R.drawable.bg_pill_off)
        botoAvui.setTextColor(if (!mostraDema) tintaOn else tinta)
        botoDema.setBackgroundResource(if (mostraDema) R.drawable.bg_pill_on else R.drawable.bg_pill_off)
        botoDema.setTextColor(if (mostraDema) tintaOn else tinta)
        botoDema.alpha = if (dema != null) 1f else 0.45f
        botoDema.text = if (dema != null) "Demà" else "Demà (a les 20:15)"

        // Preu d'ara (sempre del dia d'avui)
        val a = avui
        if (a != null) {
            val ll = Dades.llindars(a)
            val i = indexActual(a)
            if (i >= 0) {
                val h = a[i]
                val niv = Dades.nivell(h.preu, ll)
                araEtiqueta.text = "Ara · ${rang(h.hora)}"
                araPreu.text = "${preu(h.preu)} €/kWh"
                araNivell.text = nomNivell(niv)
                araNivell.background.mutate().setTint(colorNivell(niv))
                araNivell.visibility = View.VISIBLE
                val mitja = a.map { it.preu }.average()
                val dif = (h.preu - mitja) / mitja * 100
                araDetall.text = if (dif >= 0)
                    String.format(loc, "%.0f %% per damunt de la mitjana del dia", dif)
                else
                    String.format(loc, "%.0f %% per davall de la mitjana del dia", -dif)
                if (i + 1 < a.size) {
                    araDetall.append("\nA les ${a[i + 1].etiqueta}:00 → ${preu(a[i + 1].preu)} €/kWh")
                }
            }
            estat.text = "Font: Red Eléctrica (REE) · terme d'energia del PVPC 2.0TD (península), sense impostos"
        } else {
            araEtiqueta.text = "Ara"
            araPreu.text = "—"
            araNivell.visibility = View.GONE
            araDetall.text = ""
            estat.text = "No s'han pogut carregar els preus. Comprova la connexió i toca ↻"
        }

        // Dia que es mostra
        val dades = if (mostraDema) dema else avui
        val dia = if (mostraDema) hui.plusDays(1) else hui
        subtitol.text = dia.format(fmt).replaceFirstChar { it.uppercase(loc) }
        llista.removeAllViews()
        if (dades == null || dades.isEmpty()) {
            grafic.hores = emptyList()
            return
        }

        val ll = Dades.llindars(dades)
        val actual = if (mostraDema) -1 else indexActual(dades)
        grafic.color = { h -> colorNivell(Dades.nivell(h.preu, ll)) }
        grafic.hores = dades
        grafic.actual = actual
        seleccio.text = "Toca o arrossega sobre les barres per veure cada hora"

        val min = dades.minBy { it.preu }
        val max = dades.maxBy { it.preu }
        minPreu.text = preu(min.preu)
        minHora.text = rang(min.hora)
        maxPreu.text = preu(max.preu)
        maxHora.text = rang(max.hora)
        mitjaPreu.text = preu(dades.map { it.preu }.average())

        // Millor franja de 3 hores (per a hui, només les que encara no han passat)
        val des = if (actual >= 0) actual else 0
        val f = Dades.millorFranja(dades, des, 3)
        franjaTitol.text = if (mostraDema) "Millor franja de 3 hores demà" else "Millor franja de 3 hores (d'ací en avant)"
        if (f >= 0) {
            val mitjaF = (f until f + 3).map { dades[it].preu }.average()
            franja.text = String.format(loc, "%02d:00 – %02d:00", dades[f].hora, (dades[f + 2].hora + 1) % 24)
            franjaDetall.text = "Mitjana ${preu(mitjaF)} €/kWh · per a la rentadora, el rentaplats o carregar el cotxe"
        } else {
            franja.text = "—"
            franjaDetall.text = "Ja queden menys de 3 hores hui. Mira la pestanya de demà."
        }

        // Llista hora a hora
        val maxim = max.preu
        dades.forEachIndexed { i, h -> llista.addView(fila(h, i == actual, maxim, ll)) }
    }

    private fun mostraSeleccio(i: Int) {
        val dades = (if (mostraDema) dema else avui) ?: return
        if (i !in dades.indices) return
        val h = dades[i]
        val niv = Dades.nivell(h.preu, Dades.llindars(dades))
        seleccio.text = "${rang(h.hora)}:  ${preu(h.preu)} €/kWh · ${nomNivell(niv)}"
    }

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()

    private fun fila(h: Hora, esActual: Boolean, maxim: Double, ll: Pair<Double, Double>): View {
        val niv = Dades.nivell(h.preu, ll)
        val fila = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, dp(7), 0, dp(7))
        }
        val hora = TextView(this).apply {
            text = rang(h.hora)
            textSize = 14f
            setTextColor(getColor(if (esActual) R.color.tinta else R.color.tinta2))
            if (esActual) setTypeface(typeface, Typeface.BOLD)
        }
        fila.addView(hora, LinearLayout.LayoutParams(dp(78), LinearLayout.LayoutParams.WRAP_CONTENT))

        val pes = (h.preu / maxim).toFloat().coerceIn(0.04f, 1f)
        val barra = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        val ple = View(this).apply {
            setBackgroundResource(R.drawable.bg_pill_on)
            background.mutate().setTint(colorNivell(niv))
        }
        barra.addView(ple, LinearLayout.LayoutParams(0, dp(12), pes))
        barra.addView(View(this), LinearLayout.LayoutParams(0, dp(12), 1f - pes + 0.0001f))
        fila.addView(barra, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))

        val valor = TextView(this).apply {
            text = preu(h.preu)
            textSize = 15f
            gravity = Gravity.END
            setTextColor(getColor(R.color.tinta))
            setTypeface(typeface, if (esActual) Typeface.BOLD else Typeface.NORMAL)
        }
        fila.addView(valor, LinearLayout.LayoutParams(dp(64), LinearLayout.LayoutParams.WRAP_CONTENT))

        if (esActual) {
            fila.setBackgroundColor(getColor(R.color.linia))
        }
        return fila
    }
}
