package dev.bifrost.app.ui

import dev.bifrost.core.BuiltInAction
import dev.bifrost.core.TextAction

val TextAction.icon: BifrostIcon
    get() = when (builtIn) {
        BuiltInAction.PROFESSIONAL -> BifrostIcon.BRIEFCASE
        BuiltInAction.CLEARER -> BifrostIcon.SPARKLES
        BuiltInAction.SHORTER -> BifrostIcon.LINES
        BuiltInAction.GRAMMAR -> BifrostIcon.SPELL_CHECK
        null -> BifrostIcon.LIST
    }
