package com.example.domain

import android.icu.text.Transliterator
import android.os.Build
import java.util.concurrent.ConcurrentHashMap

/**
 * Lightweight smart search matcher supporting:
 * - Direct substring matching (Chinese / Latin / package name)
 * - Space-insensitive matching
 * - Full pinyin & pinyin initials on Android 10+ (e.g. "weixin" or "wx" -> "微信")
 */
object AppSearchMatcher {
    private val pinyinCache = ConcurrentHashMap<String, Pair<String, String>>()

    private val transliterator: Transliterator? by lazy {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            runCatching { Transliterator.getInstance("Han-Latin; Latin-ASCII") }.getOrNull()
        } else {
            null
        }
    }

    fun matches(appLabel: String, packageName: String, rawQuery: String): Boolean {
        val q = rawQuery.trim().lowercase()
        if (q.isEmpty()) return true

        val labelLower = appLabel.lowercase()
        if (labelLower.contains(q) || labelLower.replace(" ", "").contains(q.replace(" ", ""))) {
            return true
        }
        if (packageName.lowercase().contains(q)) {
            return true
        }

        val (fullPinyin, initials) = getPinyinPair(appLabel)
        if (fullPinyin.isNotEmpty()) {
            val compactQ = q.replace(" ", "")
            if (fullPinyin.contains(compactQ) || initials.contains(compactQ)) {
                return true
            }
        }
        return false
    }

    private fun getPinyinPair(text: String): Pair<String, String> {
        pinyinCache[text]?.let { return it }
        val tr = transliterator ?: return ("" to "")
        val latin = runCatching { tr.transliterate(text).lowercase() }.getOrDefault("")
        val words = latin.split(Regex("[^a-z0-9]+")).filter { it.isNotEmpty() }
        val full = words.joinToString("")
        val initials = words.joinToString("") { it.first().toString() }
        val pair = full to initials
        pinyinCache[text] = pair
        return pair
    }
}
