package com.capri.notebook

import android.content.Context
import android.graphics.Typeface
import androidx.compose.runtime.*
import androidx.compose.ui.text.font.FontFamily
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/** Штрих ручки. Координаты нормированы на ширину страницы. */
class Ink(val color: Int, val w: Float, val pts: ArrayList<Float> = ArrayList())

class Page(text: String = "") {
    var text by mutableStateOf(text)
    val strokes = ArrayList<Ink>()
    var tick by mutableIntStateOf(0)
    fun bump() { tick++ }
}

class Book {
    val pages = mutableStateListOf<Page>()
    var index by mutableIntStateOf(0)
    var dirty by mutableIntStateOf(0)
    fun touch() { dirty++ }
}

fun Book.toJson(): String {
    val arr = JSONArray()
    for (p in pages) {
        val o = JSONObject()
        o.put("t", p.text)
        val sa = JSONArray()
        for (s in p.strokes) {
            val so = JSONObject()
            so.put("c", s.color)
            so.put("w", s.w.toDouble())
            val pa = JSONArray()
            for (v in s.pts) pa.put(v.toDouble())
            so.put("p", pa)
            sa.put(so)
        }
        o.put("s", sa)
        arr.put(o)
    }
    return JSONObject().put("pages", arr).put("i", index).toString()
}

fun bookFromJson(s: String?): Book {
    val b = Book()
    try {
        if (s != null) {
            val root = JSONObject(s)
            val arr = root.getJSONArray("pages")
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                val p = Page(o.optString("t", ""))
                val sa = o.optJSONArray("s")
                if (sa != null) {
                    for (j in 0 until sa.length()) {
                        val so = sa.getJSONObject(j)
                        val pa = so.getJSONArray("p")
                        val pts = ArrayList<Float>(pa.length())
                        for (k in 0 until pa.length()) pts.add(pa.getDouble(k).toFloat())
                        p.strokes.add(Ink(so.getInt("c"), so.getDouble("w").toFloat(), pts))
                    }
                }
                b.pages.add(p)
            }
            b.index = root.optInt("i", 0)
        }
    } catch (e: Exception) {
    }
    if (b.pages.isEmpty()) b.pages.add(Page())
    b.index = b.index.coerceIn(0, b.pages.lastIndex)
    return b
}

enum class Mode { OPENING, NOTEBOOK, BURN, DEATH_COVER, GOON_OPENING, GOON }

class Store(ctx: Context) {
    private val dir: File = ctx.filesDir
    private val notes = File(dir, "notes.json")

    val book: Book = bookFromJson(if (notes.exists()) notes.readText() else null)
    var mode by mutableStateOf(Mode.OPENING)
    var goon by mutableStateOf<Book?>(null)
    var busy = false
    val rejected = HashSet<String>()
    private var session: Vault.Session? = null

    fun saveNormal() {
        try {
            val tmp = File(dir, "notes.json.tmp")
            tmp.writeText(book.toJson())
            if (!tmp.renameTo(notes)) { notes.writeText(book.toJson()); tmp.delete() }
        } catch (e: Exception) {
        }
    }

    /** Тяжёлая часть (PBKDF2 + расшифровка) — вызывать в фоне. */
    fun prepare(phrase: String): Pair<Vault.Session, Book> {
        val s = Vault.open(dir, phrase)
        val txt = try { s.load() } catch (e: Exception) { null }
        return s to bookFromJson(txt)
    }

    fun attach(p: Pair<Vault.Session, Book>): Boolean {
        if (!busy) return false
        session = p.first
        goon = p.second
        return true
    }

    fun saveGoon() {
        val s = session
        val g = goon
        if (s != null && g != null) try { s.save(g.toJson()) } catch (e: Exception) { }
    }

    /** Выход из Goon Note: всё сохраняется (зашифрованным) и прячется. */
    fun lock() {
        saveGoon()
        session = null
        goon = null
        busy = false
        mode = Mode.NOTEBOOK
    }

    fun onStopped() {
        saveNormal()
        busy = false
        if (mode != Mode.NOTEBOOK && mode != Mode.OPENING) lock()
    }
}

object Fonts {
    var hand: FontFamily = FontFamily.Cursive
    var gothic: FontFamily = FontFamily.Serif
    var title: FontFamily = FontFamily.Serif

    fun init(ctx: Context) {
        hand = load(ctx, "fonts/hand.ttf") ?: FontFamily.Cursive
        gothic = load(ctx, "fonts/gothic.ttf") ?: FontFamily.Serif
        title = load(ctx, "fonts/title.ttf") ?: FontFamily.Serif
    }

    private fun load(ctx: Context, path: String): FontFamily? = try {
        FontFamily(Typeface.createFromAsset(ctx.assets, path))
    } catch (e: Exception) {
        null
    }
}
