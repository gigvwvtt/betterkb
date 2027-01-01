package ru.betterkb.mobile.settings.dictionary;

import android.view.View;
import android.view.animation.DecelerateInterpolator;

import com.google.android.material.tabs.TabLayout;

import java.util.List;

import ru.betterkb.mobile.R;
import ru.betterkb.mobile.settings.core.Screen;
import ru.betterkb.mobile.settings.ui.SettingsSection;

/** Dictionary add, block/unblock, forget and forget-all actions. */
public final class DictionaryWordsSection extends SettingsSection {
    private final DictionaryTabsSection tabs;
    private final DictionaryListSection list;

    public DictionaryWordsSection(ru.betterkb.mobile.settings.ui.SettingsFeature owner,
            DictionaryTabsSection tabs, DictionaryListSection list) {
        super(owner);
        this.tabs = tabs;
        this.list = list;
    }

    void submitDictionaryQuery() {
        String raw = list.dictSearchEdit != null && list.dictSearchEdit.getText() != null
                ? list.dictSearchEdit.getText().toString() : tabs.dictQuery;
        String word = DictionaryModel.normalize(raw);
        if (word.isEmpty()) {
            trace("dictionary.add_result", "result=empty reason=empty_input");
            toast(getString(R.string.variant_final_dict_empty_input));
            return;
        }
        DictionaryModel.AddResult result = DictionaryModel.classify(
                word, engine.userWords(), engine.blockedWords(), engine.learnedWords());
        if (result == DictionaryModel.AddResult.NEW_WORD) {
            if (!engine.addWord(word)) {
                trace("dictionary.add_failed", "reason=engine_rejected");
                toast(getString(R.string.variant_final_dict_add_failed, word));
                return;
            }
            engine.flushState();
            tabs.dictLowerDirty = true;
            trace("dictionary.add", "ok=true");
            notifyService();
            tabs.dictQuery = "";
            if (list.dictSearchEdit != null) list.dictSearchEdit.setText("");
            tabs.dictTab = 0;
            tabs.refreshDictionaryTabs();
            tabs.selectDictTabInternal(0, 1);
            toast(getString(R.string.variant_final_dict_added, word));
            return;
        }
        int targetTab = DictionaryModel.tabForResult(result);
        trace("dictionary.add_result", "result=" + result.name() + " tab=" + targetTab);
        tabs.dictQuery = word;
        if (list.dictSearchEdit != null) {
            list.dictSearchEdit.setText(word);
            list.dictSearchEdit.setSelection(list.dictSearchEdit.getText().length());
        }
        tabs.refreshDictionaryTabs();
        tabs.selectDictTabInternal(targetTab, targetTab > tabs.dictTab ? 1 : (targetTab < tabs.dictTab ? -1 : 0));
        if (result == DictionaryModel.AddResult.EXISTS_USER) {
            toast(getString(R.string.variant_final_dict_exists_user, word));
        } else if (result == DictionaryModel.AddResult.EXISTS_BLOCKED) {
            toast(getString(R.string.variant_final_dict_exists_blocked, word));
        } else if (result == DictionaryModel.AddResult.EXISTS_LEARNED) {
            toast(getString(R.string.variant_final_dict_exists_learned, word));
        }
    }

    void blockDictionaryWord(String word) {
        if (!engine.blockWord(word)) {
            trace("dictionary.block_failed", "reason=engine_rejected");
            toast(getString(R.string.variant_final_dict_add_failed, word));
            return;
        }
        if (containsWord(engine.userWords(), word)) engine.removeWord(word);
        engine.removeLearnedWord(word);
        engine.flushState();
        tabs.dictLowerDirty = true;
        trace("dictionary.block", "ok=true");
        notifyService();
        toast(getString(R.string.variant_final_dict_blocked, word));
        tabs.refreshDictionaryTabs();
        tabs.refreshDictionaryAdapter(true);
    }

    void unblockDictionaryWord(String word) {
        if (!engine.unblockWord(word)) {
            trace("dictionary.unblock_failed", "reason=engine_rejected");
            toast(getString(R.string.variant_final_dict_add_failed, word));
            return;
        }
        engine.flushState();
        tabs.dictLowerDirty = true;
        trace("dictionary.unblock", "ok=true");
        notifyService();
        toast(getString(R.string.variant_final_dict_unblocked, word));
        tabs.refreshDictionaryTabs();
        tabs.refreshDictionaryAdapter(true);
    }

    void forgetDictionaryWord(String word) {
        boolean ok = tabs.dictTab == 2 ? engine.removeLearnedWord(word) : engine.removeWord(word);
        if (!ok) {
            trace("dictionary.forget_failed", "tab=" + tabs.dictTab + " reason=engine_rejected");
            toast(getString(R.string.variant_final_dict_add_failed, word));
            return;
        }
        engine.flushState();
        tabs.dictLowerDirty = true;
        trace("dictionary.forget", "ok=true");
        notifyService();
        toast(getString(R.string.variant_final_dict_forgotten, word));
        tabs.refreshDictionaryTabs();
        tabs.refreshDictionaryAdapter(true);
    }

    void confirmForgetAllLearned() {
        showConfirmDialog(getString(R.string.variant_final_dict_forget_all_confirm_title),
                getString(R.string.variant_final_dict_forget_all_confirm_message),
                getString(R.string.variant_final_dict_forget_all_confirm_ok), true, () -> {
                    if (engine.clearLearnedWords()) {
                        engine.flushState();
                        tabs.dictLowerDirty = true;
                        trace("dictionary.forget_all", "ok=true");
                        notifyService();
                        toast(getString(R.string.variant_final_dict_forget_all_done));
                        tabs.refreshDictionaryTabs();
                        tabs.refreshDictionaryAdapter(true);
                    } else {
                        trace("dictionary.forget_all", "ok=false reason=engine_rejected");
                    }
                });
    }

    boolean containsWord(List<String> words, String word) {
        return DictionaryModel.containsIgnoreCase(words, word);
    }
}
