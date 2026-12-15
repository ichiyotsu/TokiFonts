package com.ichiyotsu.tokifonts

import java.text.Normalizer
import java.util.Locale

internal data class FontFilenameSuggestion(val familyId: String, val familyName: String, val filename: String)

private fun filename(value: String) = value.trim().replace('\\', '/').substringAfterLast('/')
private fun normalized(value: String) = Normalizer.normalize(value.trim(), Normalizer.Form.NFKC).lowercase(Locale.ROOT)
private fun compact(value: String) = value.filter(Char::isLetterOrDigit)

private class FilenameQuery(query: String) {
    private val regular = normalized(filename(query))
    private val packed = compact(regular)
    fun rank(name: String): Int? {
        if (packed.isEmpty()) return null
        val file = normalized(name)
        val token = compact(file)
        return when {
            file == regular -> 0
            token == packed -> 1
            file.startsWith(regular) -> 2
            token.startsWith(packed) -> 3
            file.contains(regular) -> 4
            token.contains(packed) -> 5
            else -> null
        }
    }
}

private fun FontFace.searchableFilenames() =
    sequenceOf(fileName, exportName, innerName, path, mirrorPath)
        .map(::filename).filter(String::isNotBlank).distinctBy(::normalized)

internal fun FontFamily.matchesFontSearch(query: String): Boolean {
    val term = normalized(query)
    if (term.isEmpty()) return true
    val matcher = FilenameQuery(query)
    // Preserve the metadata search (family names, alias, weights, and tags).
    val metadata = sequenceOf(name, nameEn, alias, summary, credit, tags.joinToString(" ")) +
        faces.asSequence().map { listOf(it.weightName, it.weightLabel, it.optical).joinToString(" ") }
    return metadata.any { normalized(it).contains(term) } ||
        faces.any { face -> face.searchableFilenames().any { matcher.rank(it) != null } }
}

internal fun suggestFontFilenames(families: List<FontFamily>, query: String, limit: Int = 4): List<FontFilenameSuggestion> {
    if (limit <= 0 || query.isBlank()) return emptyList()
    val matcher = FilenameQuery(query)
    return families.asSequence().flatMap { family ->
        family.faces.asSequence().flatMap { face ->
            face.searchableFilenames().mapNotNull { name ->
                matcher.rank(name)?.let { it to FontFilenameSuggestion(family.id, family.name, name) }
            }
        }
    }.sortedWith(compareBy<Pair<Int, FontFilenameSuggestion>> { it.first }
        .thenBy { it.second.filename.length }.thenBy { normalized(it.second.filename) })
        .distinctBy { (_, suggestion) -> suggestion.familyId to normalized(suggestion.filename) }
        .take(limit).map { it.second }.toList()
}
