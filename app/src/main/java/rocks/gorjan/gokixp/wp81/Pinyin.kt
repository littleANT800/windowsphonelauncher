package rocks.gorjan.gokixp.wp81

import android.icu.text.Transliterator
import java.text.Normalizer

internal object Pinyin {
    private val marks = Regex("\\p{M}+")
    private val token = Regex("[a-z0-9]+")
    private val converter = object : ThreadLocal<Transliterator?>() {
        override fun initialValue(): Transliterator? =
            runCatching { Transliterator.getInstance("Han-Latin") }.getOrNull()
    }

    data class Reading(val full: String, val initials: String)

    fun reading(text: String): Reading? {
        if (text.codePoints().noneMatch(::isHan)) return null
        val converted = converter.get()?.transliterate(text) ?: return null
        val plain = Normalizer.normalize(converted, Normalizer.Form.NFD)
            .replace(marks, "").lowercase()
        val words = token.findAll(plain).map { it.value }.toList()
        if (words.isEmpty()) return null
        return Reading(words.joinToString(""), words.joinToString("") { it.take(1) })
    }

    fun sortKey(label: String): String {
        val name = label.trimStart()
        if (name.isEmpty() || !isHan(name.codePointAt(0))) {
            return name.lowercase()
        }
        return reading(name)?.full ?: name.lowercase()
    }

    private fun isHan(codePoint: Int): Boolean =
        Character.UnicodeScript.of(codePoint) == Character.UnicodeScript.HAN
}
