package cat.armand.electricitat

import android.content.Context
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.time.LocalDate

/** Una hora del dia amb el seu preu en €/kWh. */
data class Hora(val etiqueta: String, val hora: Int, val preu: Double)

object Dades {
    private const val PREFS = "preus"

    /**
     * Torna els preus d'un dia. Primer mira la memòria del mòbil (els preus d'un dia
     * no canvien una vegada publicats); si no hi són, o si [forca] és cert, els descarrega.
     */
    fun obte(ctx: Context, dia: LocalDate, forca: Boolean): List<Hora>? {
        val prefs = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val clau = "d_$dia"
        if (!forca) {
            prefs.getString(clau, null)?.let { desa -> llig(desa)?.let { return it } }
        }
        val nous = try { descarrega(dia) } catch (e: Exception) { null }
        if (nous != null && nous.isNotEmpty()) {
            prefs.edit().putString(clau, escriu(nous)).apply()
            neteja(ctx, dia)
            return nous
        }
        // Sense connexió: tornem el que tinguérem guardat, si hi ha alguna cosa
        return prefs.getString(clau, null)?.let { llig(it) }
    }

    private fun descarrega(dia: LocalDate): List<Hora>? {
        val url = URL(
            "https://apidatos.ree.es/es/datos/mercados/precios-mercados-tiempo-real" +
                "?start_date=${dia}T00:00&end_date=${dia}T23:59&time_trunc=hour" +
                "&geo_trunc=electric_system&geo_limit=peninsular&geo_ids=8741"
        )
        val con = url.openConnection() as HttpURLConnection
        con.connectTimeout = 15000
        con.readTimeout = 15000
        con.setRequestProperty("Accept", "application/json")
        try {
            if (con.responseCode != 200) return null
            val text = con.inputStream.bufferedReader().use { it.readText() }
            return interpreta(text)
        } finally {
            con.disconnect()
        }
    }

    /** Llig la resposta de REE i agrupa per hores (per si vinguera en quarts d'hora). */
    private fun interpreta(text: String): List<Hora>? {
        val arrel = JSONObject(text)
        val inclosos = arrel.optJSONArray("included") ?: return null
        var serie: JSONObject? = null
        for (i in 0 until inclosos.length()) {
            val o = inclosos.getJSONObject(i)
            if (o.optString("id") == "1001" || o.optString("type").equals("PVPC", true)) {
                serie = o
                break
            }
        }
        if (serie == null) return null
        val valors = serie.optJSONObject("attributes")?.optJSONArray("values") ?: return null

        // clau = "2026-11-29T13" + desplaçament horari, per a distingir les dues "02" del canvi d'hora
        val grups = LinkedHashMap<String, MutableList<Double>>()
        for (i in 0 until valors.length()) {
            val v = valors.getJSONObject(i)
            val dt = v.optString("datetime")
            if (dt.length < 13) continue
            val clau = dt.substring(0, 13) + dt.takeLast(6)
            grups.getOrPut(clau) { mutableListOf() }.add(v.optDouble("value") / 1000.0)
        }
        return grups.map { (clau, preus) ->
            val hh = clau.substring(11, 13)
            Hora(hh, hh.toInt(), preus.average())
        }.ifEmpty { null }
    }

    private fun escriu(h: List<Hora>) = h.joinToString("|") { "${it.etiqueta};${it.preu}" }

    private fun llig(s: String): List<Hora>? = try {
        s.split("|").map {
            val (e, p) = it.split(";")
            Hora(e, e.toInt(), p.toDouble())
        }.ifEmpty { null }
    } catch (e: Exception) { null }

    /** Esborra dies antics perquè la memòria no cresca. */
    private fun neteja(ctx: Context, avui: LocalDate) {
        val prefs = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val limit = avui.minusDays(3)
        val ed = prefs.edit()
        for (k in prefs.all.keys) {
            val d = try { LocalDate.parse(k.removePrefix("d_")) } catch (e: Exception) { null }
            if (d != null && d.isBefore(limit)) ed.remove(k)
        }
        ed.apply()
    }

    /** Llindars per a classificar: el terç més barat és verd, el del mig groc i el més car roig. */
    fun llindars(h: List<Hora>): Pair<Double, Double> {
        val s = h.map { it.preu }.sorted()
        return Pair(s[s.size / 3], s[2 * s.size / 3])
    }

    fun nivell(preu: Double, ll: Pair<Double, Double>): Int =
        if (preu < ll.first) 0 else if (preu < ll.second) 1 else 2

    /** Índex d'inici de la franja de [n] hores seguides més barata, a partir de [des]. */
    fun millorFranja(h: List<Hora>, des: Int, n: Int): Int {
        var millor = -1
        var suma = Double.MAX_VALUE
        for (i in des.coerceAtLeast(0)..(h.size - n)) {
            val s = (i until i + n).sumOf { h[it].preu }
            if (s < suma) { suma = s; millor = i }
        }
        return millor
    }
}
