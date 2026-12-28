package dev.bifrost.app.overlay

import dev.bifrost.app.platform.Selection
import dev.bifrost.core.Language
import dev.bifrost.core.TextAction

data class OfferContext(
    val selection: Selection,
    val source: Language,
    val target: Language,
    val text: String = selection.text,
    val previous: OverlayState.Result? = null,
)

sealed interface Operation {
    data class Translate(val target: Language) : Operation
    data class Improve(val action: TextAction) : Operation
}

sealed interface OverlayState {
    data object Hidden : OverlayState

    sealed interface Visible : OverlayState {
        val context: OfferContext
    }

    data class Offer(override val context: OfferContext) : Visible
    data class ChooseLanguage(override val context: OfferContext) : Visible
    data class ChooseAction(override val context: OfferContext, val actions: List<TextAction>) : Visible
    data class Working(override val context: OfferContext, val operation: Operation) : Visible
    data class Result(
        override val context: OfferContext,
        val operation: Operation,
        val text: String,
        val notice: String? = null,
    ) : Visible
    data class Editing(val result: Result) : Visible {
        override val context get() = result.context
    }
    data class Failure(override val context: OfferContext, val operation: Operation, val message: String) : Visible
}

fun OverlayState.Result.toTranslationContext(detected: Language?): OfferContext {
    val source = detected ?: context.source
    val target = if (context.target == source) context.source else context.target
    return context.copy(source = source, target = target, text = text, previous = this)
}

fun OverlayState.Result.toImprovementContext(): OfferContext {
    val translation = operation as? Operation.Translate ?: return context
    return context.copy(source = translation.target, target = context.source, text = text, previous = this)
}

interface OverlayActions {
    fun improve(result: OverlayState.Result)
    fun edit(result: OverlayState.Result)
    fun finishEditing(result: OverlayState.Result)
    fun chooseLanguage(context: OfferContext)
    fun chooseAction(context: OfferContext)
    fun run(context: OfferContext, operation: Operation)
    fun translate(result: OverlayState.Result)
    fun goBack(context: OfferContext)
    fun replace(result: OverlayState.Result)
    fun copy(result: OverlayState.Result)
    fun createAction()
    fun manageActions()
    fun close()
}
