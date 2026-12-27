package dev.bifrost.core

import kotlinx.serialization.Serializable

@Serializable
data class AppRef(val bundleId: String, val name: String)

enum class ScopeMode { ONLY_SELECTED, ALL_EXCEPT_SELECTED }

@Serializable
data class AppScope(
    val mode: ScopeMode = ScopeMode.ONLY_SELECTED,
    val allowed: List<AppRef> = emptyList(),
    val blocked: List<AppRef> = emptyList(),
) {
    val listed: List<AppRef>
        get() = when (mode) {
            ScopeMode.ONLY_SELECTED -> allowed
            ScopeMode.ALL_EXCEPT_SELECTED -> blocked
        }

    fun allows(bundleId: String): Boolean {
        if (bundleId.isBlank()) return false
        val isListed = listed.any { it.bundleId == bundleId }
        return isListed == (mode == ScopeMode.ONLY_SELECTED)
    }

    fun withAllowed(app: AppRef, allow: Boolean): AppScope {
        if (allows(app.bundleId) == allow) return this
        return if (allow == (mode == ScopeMode.ONLY_SELECTED)) withListed(listed + app) else withoutApp(app)
    }

    fun withoutApp(app: AppRef) = withListed(listed.filterNot { it.bundleId == app.bundleId })

    private fun withListed(apps: List<AppRef>) = when (mode) {
        ScopeMode.ONLY_SELECTED -> copy(allowed = apps)
        ScopeMode.ALL_EXCEPT_SELECTED -> copy(blocked = apps)
    }
}
