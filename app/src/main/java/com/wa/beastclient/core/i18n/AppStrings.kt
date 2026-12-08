package com.wa.beastclient.core.i18n

import android.content.Context
import android.content.res.Resources
import androidx.annotation.PluralsRes
import androidx.annotation.StringRes
import com.wa.beastclient.R
import com.wa.beastclient.ui.theme.LocaleHelper
import java.io.File

/**
 * Looks up translated text from anywhere: composables, view models, services
 * and notification code.
 *
 * The application context is wrapped with the language picked at process
 * start, so it goes stale after the user changes App Language. This keeps the
 * raw base context and re-wraps it whenever the chosen language (or the system
 * language) changes.
 */
object AppStrings {
    @Volatile private var baseContext: Context? = null
    @Volatile private var cached: Pair<String, Context>? = null

    fun init(base: Context) {
        baseContext = base
        cached = null
    }

    /** Test-only: forget the bound context so later tests fall back to plain strings. */
    @androidx.annotation.VisibleForTesting
    fun resetForTests() {
        baseContext = null
        cached = null
    }

    fun localizedContext(): Context? {
        val base = baseContext ?: return null
        val key = LocaleHelper.getSavedLanguage(base) + "|" +
            Resources.getSystem().configuration.locales.toLanguageTags()
        cached?.let { (k, ctx) -> if (k == key) return ctx }
        val ctx = LocaleHelper.wrapContext(base)
        cached = key to ctx
        return ctx
    }

    fun get(@StringRes id: Int, vararg args: Any?): String {
        val ctx = localizedContext() ?: return JvmFallback.get(id, *args)
        return if (args.isEmpty()) ctx.getString(id) else ctx.getString(id, *args)
    }

    /**
     * Plain JVM unit tests have no Android context or resources. There we read
     * the English text straight from values/strings.xml so code under test
     * still returns real strings. The app itself never reaches this path.
     */
    /** Pluralised lookup so counts read naturally in every language. */
    fun getQuantity(@PluralsRes id: Int, quantity: Int): String {
        val ctx = localizedContext() ?: return JvmFallback.getQuantity(id, quantity)
        // Pass the count as the format argument too, so "%1$d chats" is substituted.
        return ctx.resources.getQuantityString(id, quantity, quantity)
    }
    private object JvmFallback {
        private val english: Map<String, String> by lazy { load() }
        private val englishPlurals: Map<String, Map<String, String>> by lazy { loadPlurals() }
        private val names: Map<Int, String> by lazy {
            R.string::class.java.fields.associate { it.getInt(null) to it.name }
        }
        private val pluralNames: Map<Int, String> by lazy {
            R.plurals::class.java.fields.associate { it.getInt(null) to it.name }
        }

        fun get(id: Int, vararg args: Any?): String {
            val raw = names[id]?.let { english[it] } ?: return ""
            return if (args.isEmpty()) raw else String.format(raw, *args)
        }

        fun getQuantity(id: Int, quantity: Int): String {
            val forms = pluralNames[id]?.let { englishPlurals[it] } ?: return quantity.toString()
            val form = if (quantity == 1) forms["one"] ?: forms["other"] else forms["other"] ?: forms["one"]
            return form.orEmpty().replace("%1\$d", quantity.toString())
        }

        private fun load(): Map<String, String> {
            val file = listOf("src/main/res/values/strings.xml", "app/src/main/res/values/strings.xml")
                .map(::File).firstOrNull { it.isFile } ?: return emptyMap()
            val doc = javax.xml.parsers.DocumentBuilderFactory.newInstance()
                .newDocumentBuilder().parse(file)
            val nodes = doc.getElementsByTagName("string")
            val out = HashMap<String, String>(nodes.length)
            for (i in 0 until nodes.length) {
                val el = nodes.item(i) as org.w3c.dom.Element
                val raw = el.textContent.let { if (it.length > 1 && it.startsWith("\"") && it.endsWith("\"")) it.substring(1, it.length - 1) else it }
                out[el.getAttribute("name")] = unescape(raw)
            }
            return out
        }

        /** Reads the "other" form of each <plurals> block from the default values file. */
        private fun loadPlurals(): Map<String, Map<String, String>> {
            val file = listOf("src/main/res/values/strings.xml", "app/src/main/res/values/strings.xml")
                .map(::File).firstOrNull { it.isFile } ?: return emptyMap()
            val doc = javax.xml.parsers.DocumentBuilderFactory.newInstance()
                .newDocumentBuilder().parse(file)
            val nodes = doc.getElementsByTagName("plurals")
            val out = HashMap<String, Map<String, String>>(nodes.length)
            for (i in 0 until nodes.length) {
                val el = nodes.item(i) as org.w3c.dom.Element
                val items = el.getElementsByTagName("item")
                val forms = HashMap<String, String>()
                for (j in 0 until items.length) {
                    val item = items.item(j) as org.w3c.dom.Element
                    forms[item.getAttribute("quantity")] = unescape(item.textContent)
                }
                out[el.getAttribute("name")] = forms
            }
            return out
        }

        private fun unescape(s: String): String = s
            .replace("\\n", "\n")
            .replace("\\t", "\t")
            .replace("\\\"", "\"")
            .replace("\\'", "'")
    }
}

/** Translated string for [id], formatted with [args] when given. */
fun appString(@StringRes id: Int, vararg args: Any?): String = AppStrings.get(id, *args)
