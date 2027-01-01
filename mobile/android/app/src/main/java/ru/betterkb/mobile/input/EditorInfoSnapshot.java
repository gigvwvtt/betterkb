package ru.betterkb.mobile.input;

/** Immutable snapshot of the current EditorInfo field metadata. */
public final class EditorInfoSnapshot {
    public final int inputType;
    public final int imeOptions;
    public final int actionId;
    public final String actionLabel;
    public final String packageName;

    public EditorInfoSnapshot(int inputType, int imeOptions, int actionId,
                              String actionLabel, String packageName) {
        this.inputType = inputType;
        this.imeOptions = imeOptions;
        this.actionId = actionId;
        this.actionLabel = actionLabel == null ? "" : actionLabel;
        this.packageName = packageName == null ? "" : packageName;
    }

    public boolean hasActionLabel() {
        return !actionLabel.isEmpty();
    }

    public boolean multiline() {
        return EnterKeyAction.isMultilineText(inputType);
    }

    public boolean noEnterAction() {
        return EnterKeyAction.hasNoEnterAction(imeOptions);
    }

    public EnterKeyAction.Decision decision() {
        return EnterKeyAction.decide(inputType, imeOptions, actionId, hasActionLabel());
    }
}
