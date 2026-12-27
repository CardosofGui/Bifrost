package dev.bifrost.core

import kotlinx.serialization.Serializable

@Serializable
data class AppRef(val bundleId: String, val name: String)

enum class ScopeMode { ONLY_SELECTED, ALL_EXCEPT_SELECTED }

@Serializable
data class AppScope(
    val mode: ScopeMode = ScopeMode.ONLY_SELECTED,
    val apps: List<AppRef> = emptyList(),
) {
    fun allows(bundleId: String): Boolean {
        if (bundleId.isBlank()) return false
        val listed = apps.any { it.bundleId == bundleId }
        return when (mode) {
            ScopeMode.ONLY_SELECTED -> listed
            ScopeMode.ALL_EXCEPT_SELECTED -> !listed
        }
    }

    fun withAllowed(app: AppRef, allowed: Boolean): AppScope {
        if (allows(app.bundleId) == allowed) return this
        val shouldList = allowed == (mode == ScopeMode.ONLY_SELECTED)
        val others = apps.filterNot { it.bundleId == app.bundleId }
        return copy(apps = if (shouldList) others + app else others)
    }
}
