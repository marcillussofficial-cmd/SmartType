package com.exofy.smarttype;

import android.inputmethodservice.InputMethodService;
import android.os.SystemClock;
import android.text.InputType;
import android.view.KeyEvent;
import android.view.View;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputConnection;

/** The real keyboard. Android starts this whenever SmartType is the selected input method. */
public class SmartTypeService extends InputMethodService implements KeyboardView.Listener {

    private KeyboardView kv;
    private long lastSpace;

    @Override
    public View onCreateInputView() {
        kv = new KeyboardView(this);
        kv.setListener(this);
        applyPrefs();
        return kv;
    }

    @Override
    public boolean onEvaluateFullscreenMode() {
        return false;
    }

    @Override
    public void onStartInputView(EditorInfo info, boolean restarting) {
        super.onStartInputView(info, restarting);
        if (kv == null) return;
        applyPrefs();
        if (!restarting) {
            lastSpace = 0;
            int cls = info.inputType & InputType.TYPE_MASK_CLASS;
            boolean numeric = cls == InputType.TYPE_CLASS_NUMBER
                    || cls == InputType.TYPE_CLASS_PHONE
                    || cls == InputType.TYPE_CLASS_DATETIME;
            kv.setLayer(numeric ? KeyboardView.LAYER_NUM : KeyboardView.LAYER_ABC);
            kv.setShift(KeyboardView.OFF);
        }
        kv.setEnterLabel(enterLabel(info));
        updateShift();
    }

    @Override
    public void onFinishInputView(boolean finishingInput) {
        super.onFinishInputView(finishingInput);
        if (kv != null) kv.cancelTouches();
    }

    @Override
    public void onUpdateSelection(int oldSelStart, int oldSelEnd, int newSelStart, int newSelEnd,
                                  int candStart, int candEnd) {
        super.onUpdateSelection(oldSelStart, oldSelEnd, newSelStart, newSelEnd, candStart, candEnd);
        updateShift();
    }

    private void applyPrefs() {
        kv.setStyle(Prefs.isDark(this), Prefs.size(this), Prefs.bool(this, "preview"), Prefs.bool(this, "haptics"));
    }

    private String enterLabel(EditorInfo info) {
        if (info == null || (info.imeOptions & EditorInfo.IME_FLAG_NO_ENTER_ACTION) != 0) return "return";
        switch (info.imeOptions & EditorInfo.IME_MASK_ACTION) {
            case EditorInfo.IME_ACTION_GO: return "go";
            case EditorInfo.IME_ACTION_SEARCH: return "search";
            case EditorInfo.IME_ACTION_SEND: return "send";
            case EditorInfo.IME_ACTION_NEXT: return "next";
            case EditorInfo.IME_ACTION_DONE: return "done";
            default: return "return";
        }
    }

    /** Capital letter at the start of a sentence, like a phone. */
    private void updateShift() {
        if (kv == null || kv.getShift() == KeyboardView.CAPS) return;
        if (!Prefs.bool(this, "autoCap")) return;
        InputConnection ic = getCurrentInputConnection();
        EditorInfo ei = getCurrentInputEditorInfo();
        if (ic == null || ei == null) return;
        int it = ei.inputType;
        int variation = it & InputType.TYPE_MASK_VARIATION;
        boolean plainText = (it & InputType.TYPE_MASK_CLASS) == InputType.TYPE_CLASS_TEXT
                && variation != InputType.TYPE_TEXT_VARIATION_PASSWORD
                && variation != InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD
                && variation != InputType.TYPE_TEXT_VARIATION_WEB_PASSWORD
                && variation != InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS
                && variation != InputType.TYPE_TEXT_VARIATION_WEB_EMAIL_ADDRESS
                && variation != InputType.TYPE_TEXT_VARIATION_URI;
        int mode = plainText ? ic.getCursorCapsMode(it | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES) : 0;
        kv.setShift(mode != 0 ? KeyboardView.ONCE : KeyboardView.OFF);
    }

    @Override
    public void onChar(String s) {
        InputConnection ic = getCurrentInputConnection();
        if (ic == null) return;
        lastSpace = 0;
        ic.commitText(s, 1);
        updateShift();
    }

    @Override
    public void onDelete() {
        InputConnection ic = getCurrentInputConnection();
        if (ic == null) return;
        lastSpace = 0;
        CharSequence selected = ic.getSelectedText(0);
        if (selected != null && selected.length() > 0) {
            ic.commitText("", 1);
        } else {
            CharSequence before = ic.getTextBeforeCursor(1, 0);
            if (before == null || before.length() == 0) sendDownUpKeyEvents(KeyEvent.KEYCODE_DEL);
            else ic.deleteSurroundingTextInCodePoints(1, 0);
        }
        updateShift();
    }

    @Override
    public void onSpace() {
        InputConnection ic = getCurrentInputConnection();
        if (ic == null) return;
        long now = SystemClock.uptimeMillis();
        CharSequence selected = ic.getSelectedText(0);
        boolean noSelection = selected == null || selected.length() == 0;
        if (Prefs.bool(this, "dotSpace") && noSelection && lastSpace != 0 && now - lastSpace < 700) {
            CharSequence before = ic.getTextBeforeCursor(2, 0);
            if (before != null && before.length() == 2 && before.charAt(1) == ' '
                    && Character.isLetterOrDigit(before.charAt(0))) {
                ic.beginBatchEdit();
                ic.deleteSurroundingText(1, 0);
                ic.commitText(". ", 1);
                ic.endBatchEdit();
                lastSpace = 0;
                updateShift();
                return;
            }
        }
        ic.commitText(" ", 1);
        lastSpace = now;
        updateShift();
    }

    @Override
    public void onEnter() {
        InputConnection ic = getCurrentInputConnection();
        if (ic == null) return;
        lastSpace = 0;
        EditorInfo ei = getCurrentInputEditorInfo();
        boolean handled = false;
        if (ei != null && (ei.imeOptions & EditorInfo.IME_FLAG_NO_ENTER_ACTION) == 0) {
            int action = ei.imeOptions & EditorInfo.IME_MASK_ACTION;
            if (action != EditorInfo.IME_ACTION_NONE && action != EditorInfo.IME_ACTION_UNSPECIFIED) {
                handled = sendDefaultEditorAction(true);
            }
        }
        if (!handled) sendDownUpKeyEvents(KeyEvent.KEYCODE_ENTER);
        updateShift();
    }
}
