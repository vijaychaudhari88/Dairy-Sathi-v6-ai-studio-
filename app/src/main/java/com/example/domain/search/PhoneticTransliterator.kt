package com.example.domain.search

import com.example.data.local.DataStorePrefs
import com.example.data.local.DairySathiDatabase
import com.example.data.local.SearchHistoryEntry
import com.example.data.local.entities.AnimalEntity
import com.example.data.local.entities.EvpProtocolEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.Locale
import kotlin.math.min

object PhoneticTransliterator {
    private val gujaratiMap = mapOf(
        'અ' to "a", 'આ' to "aa", 'ઇ' to "i", 'ઈ' to "ee", 'ઉ' to "u", 'ઊ' to "oo",
        'એ' to "e", 'ઐ' to "ai", 'ઓ' to "o", 'ઔ' to "au",
        'ક' to "k", 'ખ' to "kh", 'ગ' to "g", 'ઘ' to "gh",
        'ચ' to "ch", 'છ' to "chh", 'જ' to "j", 'ઝ' to "jh",
        'ટ' to "t", 'ઠ' to "th", 'ડ' to "d", 'ઢ' to "dh", 'ણ' to "n",
        'ત' to "t", 'થ' to "th", 'દ' to "d", 'ધ' to "dh", 'ન' to "n",
        'પ' to "p", 'ફ' to "f", 'બ' to "b", 'ભ' to "bh", 'મ' to "m",
        'ય' to "y", 'ર' to "r", 'લ' to "l", 'વ' to "v",
        'શ' to "sh", 'ષ' to "sh", 'સ' to "s", 'હ' to "h", 'ળ' to "l",
        'ા' to "a", 'િ' to "i", 'ી' to "i", 'ુ' to "u", 'ૂ' to "u",
        'ે' to "e", 'ૈ' to "ai", 'ો' to "o", 'ૌ' to "au", 'ં' to "n", '્' to ""
    )

    private val hindiMap = mapOf(
        'अ' to "a", 'आ' to "aa", 'इ' to "i", 'ई' to "ee", 'उ' to "u", 'ऊ' to "oo",
        'ए' to "e", 'ऐ' to "ai", 'ओ' to "o", 'औ' to "au",
        'क' to "k", 'ख' to "kh", 'ग' to "g", 'घ' to "gh",
        'च' to "ch", 'छ' to "chh", 'ज' to "j", 'झ' to "jh",
        'ट' to "t", 'ठ' to "th", 'ड' to "d", 'ढ' to "dh", 'ण' to "n",
        'त' to "t", 'थ' to "th", 'द' to "d", 'ध' to "dh", 'न' to "n",
        'प' to "p", 'फ' to "f", 'ब' to "b", 'भ' to "bh", 'म' to "m",
        'य' to "y", 'र' to "r", 'ल' to "l", 'व' to "v",
        'श' to "sh", 'ष' to "sh", 'स' to "s", 'ह' to "h",
        'ा' to "a", 'ि' to "i", 'ी' to "i", 'ु' to "u", 'ू' to "u",
        'े' to "e", 'ै' to "ai", 'ो' to "o", 'ौ' to "au", 'ं' to "n", '्' to ""
    )

    private val synonymAliases = mapOf(
        "kamdhenu" to listOf("kamdhenu", "kamadhenu", "કામધેનુ", "कामधेनु"),
        "ganga" to listOf("ganga", "gunga", "ગંગા", "गंगा"),
        "lakshmi" to listOf("lakshmi", "laxmi", "લક્ષ્મી", "लक्ष्मी"),
        "radha" to listOf("radha", "રાધા", "राधा"),
        "kali" to listOf("kali", "kaali", "કાળી", "काली"),
        "bhuri" to listOf("bhuri", "ભૂરી", "भूरी"),
        "dholi" to listOf("dholi", "ધોળી", "सफेद")
    )

    fun toRomanPhonetic(input: String): String {
        val sb = StringBuilder(input.length * 2)
        for (ch in input) {
            when {
                gujaratiMap.containsKey(ch) -> sb.append(gujaratiMap[ch])
                hindiMap.containsKey(ch) -> sb.append(hindiMap[ch])
                ch.isLetterOrDigit() || ch.isWhitespace() -> sb.append(ch.lowercaseChar())
            }
        }
        return sb.toString().replace(Regex("\\s+"), " ").trim()
    }

    fun buildAnimalPhoneticTokens(name: String, earTag: String, breed: String): String {
        val base = "$name $earTag $breed"
        val roman = toRomanPhonetic(base)
        val extra = synonymAliases.entries
            .filter { (key, list) ->
                roman.contains(key) || list.any { base.contains(it, ignoreCase = true) }
            }
            .flatMap { it.value }
            .joinToString(" ")
        return "$base $roman $extra".trim()
    }

    fun levenshtein(a: String, b: String): Int {
        val s1 = a.lowercase(Locale.ENGLISH)
        val s2 = b.lowercase(Locale.ENGLISH)
        if (s1 == s2) return 0
        if (s1.isEmpty()) return s2.length
        if (s2.isEmpty()) return s1.length
        val prev = IntArray(s2.length + 1) { it }
        val curr = IntArray(s2.length + 1)
        for (i in s1.indices) {
            curr[0] = i + 1
            for (j in s2.indices) {
                val cost = if (s1[i] == s2[j]) 0 else 1
                curr[j + 1] = min(min(curr[j] + 1, prev[j + 1] + 1), prev[j] + cost)
            }
            System.arraycopy(curr, 0, prev, 0, prev.size)
        }
        return prev[s2.length]
    }
}

enum class SearchScope {
    ALL, HERD, EVP, TXNS
}

data class GlobalSearchResult(
    val animals: List<AnimalEntity> = emptyList(),
    val evpProtocols: List<EvpProtocolEntity> = emptyList(),
    val recentSearches: List<SearchHistoryEntry> = emptyList()
)

class GlobalSearchEngine(
    private val db: DairySathiDatabase,
    private val prefs: DataStorePrefs
) {
    suspend fun search(
        farmerId: String,
        rawQuery: String,
        scope: SearchScope = SearchScope.ALL,
        recordHistory: Boolean = false
    ): GlobalSearchResult = withContext(Dispatchers.IO) {
        val q = rawQuery.trim()
        val recents = prefs.getRecentSearches()
        if (q.isEmpty()) {
            return@withContext GlobalSearchResult(recentSearches = recents)
        }
        if (recordHistory && q.length >= 2) {
            prefs.addSearchQuery(q, scope.name)
        }

        val sanitizedFts = buildSafeFtsPrefixQuery(q)
        val animals = if (scope == SearchScope.ALL || scope == SearchScope.HERD) {
            val ftsHits = if (sanitizedFts.isNotBlank()) {
                runCatching { db.herdBreedingDao().searchAnimalsFts(farmerId, sanitizedFts) }.getOrDefault(emptyList())
            } else emptyList()

            if (ftsHits.isNotEmpty()) {
                ftsHits
            } else {
                val romanQ = PhoneticTransliterator.toRomanPhonetic(q)
                db.herdBreedingDao().getAllAnimalsOnce(farmerId).filter { animal ->
                    animal.name.contains(q, ignoreCase = true) ||
                        animal.earTag.contains(q, ignoreCase = true) ||
                        animal.breed.contains(q, ignoreCase = true) ||
                        animal.phoneticTokens.contains(romanQ, ignoreCase = true) ||
                        PhoneticTransliterator.levenshtein(animal.name, q) <= 1 ||
                        PhoneticTransliterator.levenshtein(animal.earTag, q) <= 1
                }.take(40)
            }
        } else emptyList()

        val evps = if (scope == SearchScope.ALL || scope == SearchScope.EVP) {
            val ftsEvp = if (sanitizedFts.isNotBlank()) {
                runCatching { db.healthMilkFinanceDao().searchEvpFts(sanitizedFts) }.getOrDefault(emptyList())
            } else emptyList()
            ftsEvp
        } else emptyList()

        GlobalSearchResult(
            animals = animals,
            evpProtocols = evps,
            recentSearches = recents
        )
    }

    private fun buildSafeFtsPrefixQuery(raw: String): String {
        val tokens = raw.split(Regex("\\s+"))
            .map { token ->
                PhoneticTransliterator.toRomanPhonetic(token)
                    .replace(Regex("[^a-z0-9]"), "")
            }
            .filter { it.isNotBlank() }
        if (tokens.isEmpty()) return ""
        return tokens.joinToString(" ") { "${it}*" }
    }
}
