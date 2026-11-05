package se.anders.athenalauncher.domain

import se.anders.athenalauncher.data.apps.AppInfo

/**
 * FR-020: ranks prefix > word-prefix > substring; ties by launch count (most used first), then alphabetical.
 * A blank query returns no results. Results are never launched automatically (FR-024).
 */
object SearchEngine {
    fun search(apps: List<AppInfo>, query: String, launchCounts: Map<String, Int>): List<AppInfo> =
        search(apps, query, launchCounts, AppInfo::normalizedLabel, AppInfo::key)

    /** Generic form so the ranking can be unit-tested without Android types. */
    fun <T> search(
        items: List<T>,
        query: String,
        launchCounts: Map<String, Int>,
        normalizedLabel: (T) -> String,
        key: (T) -> String,
    ): List<T> {
        val q = normalizeForSearch(query).trim()
        if (q.isEmpty()) return emptyList()
        return items
            .mapNotNull { item -> rank(normalizedLabel(item), q)?.let { item to it } }
            .sortedWith(
                compareBy<Pair<T, Int>> { it.second }
                    .thenByDescending { launchCounts[key(it.first)] ?: 0 }
                    .thenBy { normalizedLabel(it.first) }
                    .thenBy { key(it.first) },
            )
            .map { it.first }
    }

    private fun rank(label: String, query: String): Int? = when {
        label.startsWith(query) -> 0
        label.split(Regex("[^\\p{L}\\p{N}]+")).any { it.startsWith(query) } -> 1
        label.contains(query) -> 2
        else -> null
    }
}
