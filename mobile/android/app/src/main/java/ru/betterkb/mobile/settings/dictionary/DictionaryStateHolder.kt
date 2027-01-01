package ru.betterkb.mobile.settings.dictionary

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import ru.betterkb.mobile.R
import ru.betterkb.mobile.settings.core.AppEvent
import ru.betterkb.mobile.settings.core.AppEventBus
import ru.betterkb.mobile.settings.core.EffectBus
import ru.betterkb.mobile.settings.core.KeyboardNotifier
import ru.betterkb.mobile.settings.core.SettingsLogger
import ru.betterkb.mobile.settings.core.StringProvider
import ru.betterkb.mobile.settings.core.UiEffect

/** Owns dictionary tabs, filtering, mutations and import/export effects. */
class DictionaryStateHolder(
    private val scope: CoroutineScope,
    private val gateway: DictionaryGateway,
    private val notifier: KeyboardNotifier,
    private val logger: SettingsLogger,
    private val strings: StringProvider,
    private val effects: EffectBus,
    appEvents: AppEventBus
) {
    private val _state = MutableStateFlow(DictionaryUiState())
    val state: StateFlow<DictionaryUiState> = _state.asStateFlow()
    private val filterCache = DictionaryFilterCache()
    private var filterJob: Job? = null

    init {
        scope.launch {
            appEvents.events.collect { event ->
                if (event == AppEvent.EngineReady || event == AppEvent.ProfileChanged) refresh()
            }
        }
    }

    fun onAction(action: DictionaryAction) {
        when (action) {
            is DictionaryAction.QueryChanged -> queryChanged(action.query)
            DictionaryAction.Submit -> submit()
            is DictionaryAction.SelectTab -> selectTab(action.index)
            is DictionaryAction.Block -> block(action.word)
            is DictionaryAction.Unblock -> unblock(action.word)
            is DictionaryAction.Forget -> forget(action.word)
            DictionaryAction.RequestForgetAll ->
                _state.value = DictionaryReducer.requestForgetAll(_state.value)
            DictionaryAction.DismissForgetAll ->
                _state.value = DictionaryReducer.dismissForgetAll(_state.value)
            DictionaryAction.ConfirmForgetAll -> forgetAllLearned()
            DictionaryAction.OpenTransfer -> effects.emit(UiEffect.OpenDictionaryTransfer)
        }
    }

    fun refresh() {
        val next = build(_state.value, _state.value.tab, _state.value.query) ?: return
        _state.value = next
    }

    fun closeTransient() {
        filterJob?.cancel()
        _state.value = DictionaryReducer.dismissForgetAll(_state.value)
    }

    private fun source(tab: Int): List<String>? = when (tab) {
        1 -> gateway.blockedWords()
        2 -> gateway.learnedWords()
        else -> gateway.userWords()
    }

    private fun counts(): List<Int>? {
        val user = gateway.userWords() ?: return null
        return listOf(
            user.size,
            gateway.blockedWords()?.size ?: 0,
            gateway.learnedWords()?.size ?: 0
        )
    }

    private fun build(state: DictionaryUiState, tab: Int, query: String): DictionaryUiState? {
        val targetTab = tab.coerceIn(0, 2)
        val source = source(targetTab) ?: return null
        val counts = counts() ?: return null
        val items = filterCache.filter(source, targetTab, DictionaryModel.normalize(query))
        return DictionaryReducer.withView(state, targetTab, query, items, source.size, counts)
    }

    private fun queryChanged(query: String) {
        filterJob?.cancel()
        _state.value = DictionaryReducer.withQuery(_state.value, query)
        if (gateway.userWords() == null) return
        val tab = _state.value.tab
        filterJob = scope.launch {
            delay(120)
            val current = _state.value
            val next = build(current, tab, query) ?: return@launch
            _state.value = next
        }
    }

    private fun selectTab(index: Int) {
        val target = index.coerceIn(0, 2)
        val prev = _state.value.tab
        filterJob?.cancel()
        val next = build(_state.value, target, _state.value.query) ?: return
        _state.value = next
        if (prev != target) logger.event("dictionary.tab", "from=$prev to=$target")
    }

    private fun submit() {
        val dict = _state.value
        val word = DictionaryModel.normalize(dict.query)
        if (word.isEmpty()) {
            toast(R.string.variant_final_dict_empty_input)
            return
        }
        val user = gateway.userWords() ?: return
        val blocked = gateway.blockedWords() ?: emptyList()
        val learned = gateway.learnedWords() ?: emptyList()
        val result = DictionaryModel.classify(word, user, blocked, learned)
        if (result == DictionaryModel.AddResult.NEW_WORD) {
            if (!gateway.addWord(word)) {
                toast(R.string.variant_final_dict_add_failed, word)
                return
            }
            gateway.flushState()
            filterCache.invalidate()
            logger.event("dictionary.add", "ok=true")
            notifier.settingsChanged()
            val next = build(_state.value, 0, "") ?: _state.value
            _state.value = DictionaryReducer.withQuery(next, "")
            toast(R.string.variant_final_dict_added, word)
            return
        }
        val targetTab = DictionaryModel.tabForResult(result)
        val next = build(_state.value, targetTab, word)
        if (next != null) _state.value = next
        when (result) {
            DictionaryModel.AddResult.EXISTS_USER ->
                toast(R.string.variant_final_dict_exists_user, word)
            DictionaryModel.AddResult.EXISTS_BLOCKED ->
                toast(R.string.variant_final_dict_exists_blocked, word)
            DictionaryModel.AddResult.EXISTS_LEARNED ->
                toast(R.string.variant_final_dict_exists_learned, word)
            else -> {}
        }
    }

    private fun block(word: String) {
        if (!gateway.blockWord(word)) {
            toast(R.string.variant_final_dict_add_failed, word)
            return
        }
        if (DictionaryModel.containsIgnoreCase(gateway.userWords(), word)) {
            gateway.removeWord(word)
        }
        gateway.removeLearnedWord(word)
        gateway.flushState()
        filterCache.invalidate()
        logger.event("dictionary.block", "ok=true")
        notifier.settingsChanged()
        toast(R.string.variant_final_dict_blocked, word)
        refresh()
    }

    private fun unblock(word: String) {
        if (!gateway.unblockWord(word)) {
            toast(R.string.variant_final_dict_add_failed, word)
            return
        }
        gateway.flushState()
        filterCache.invalidate()
        logger.event("dictionary.unblock", "ok=true")
        notifier.settingsChanged()
        toast(R.string.variant_final_dict_unblocked, word)
        refresh()
    }

    private fun forget(word: String) {
        val tab = _state.value.tab
        val ok = if (tab == 2) gateway.removeLearnedWord(word) else gateway.removeWord(word)
        if (!ok) {
            toast(R.string.variant_final_dict_add_failed, word)
            return
        }
        gateway.flushState()
        filterCache.invalidate()
        logger.event("dictionary.forget", "ok=true")
        notifier.settingsChanged()
        toast(R.string.variant_final_dict_forgotten, word)
        refresh()
    }

    private fun forgetAllLearned() {
        _state.value = DictionaryReducer.dismissForgetAll(_state.value)
        if (gateway.clearLearnedWords()) {
            gateway.flushState()
            filterCache.invalidate()
            logger.event("dictionary.forget_all", "ok=true")
            notifier.settingsChanged()
            toast(R.string.variant_final_dict_forget_all_done)
            refresh()
        }
    }

    private fun toast(res: Int, vararg args: Any) {
        effects.emit(UiEffect.Toast(strings.get(res, *args)))
    }
}
