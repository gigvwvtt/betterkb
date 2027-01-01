package ru.betterkb.mobile.settings.dictionary

import ru.betterkb.mobile.settings.core.EngineSession

/** Narrow engine boundary for user/blocked/learned dictionary words. */
interface DictionaryGateway {
    fun userWords(): List<String>?
    fun blockedWords(): List<String>?
    fun learnedWords(): List<String>?
    fun addWord(word: String): Boolean
    fun removeWord(word: String): Boolean
    fun blockWord(word: String): Boolean
    fun unblockWord(word: String): Boolean
    fun removeLearnedWord(word: String): Boolean
    fun clearLearnedWords(): Boolean
    fun flushState()
}

class EngineDictionaryGateway(private val session: EngineSession) : DictionaryGateway {
    override fun userWords(): List<String>? = session.engine()?.userWords()
    override fun blockedWords(): List<String>? = session.engine()?.blockedWords()
    override fun learnedWords(): List<String>? = session.engine()?.learnedWords()
    override fun addWord(word: String): Boolean = session.engine()?.addWord(word) ?: false
    override fun removeWord(word: String): Boolean = session.engine()?.removeWord(word) ?: false
    override fun blockWord(word: String): Boolean = session.engine()?.blockWord(word) ?: false
    override fun unblockWord(word: String): Boolean = session.engine()?.unblockWord(word) ?: false
    override fun removeLearnedWord(word: String): Boolean =
        session.engine()?.removeLearnedWord(word) ?: false
    override fun clearLearnedWords(): Boolean = session.engine()?.clearLearnedWords() ?: false
    override fun flushState() {
        session.engine()?.flushState()
    }
}
