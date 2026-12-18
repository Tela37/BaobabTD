package td.teladoum.baobab.utils;

import android.text.Editable;
import android.text.TextWatcher;
import android.widget.EditText;

public class CapitalizeTextWatcher implements TextWatcher {

    private final EditText editText;
    private boolean mIsFormatting;

    public CapitalizeTextWatcher(EditText editText) {
        this.editText = editText;
    }

    @Override
    public void beforeTextChanged(CharSequence s, int start, int count, int after) {}

    @Override
    public void onTextChanged(CharSequence s, int start, int before, int count) {}

    @Override
    public void afterTextChanged(Editable s) {
        if (mIsFormatting) return;
        mIsFormatting = true;

        String text = s.toString();
        if (!text.isEmpty()) {
            StringBuilder sb = new StringBuilder();
            boolean capitalizeNext = true;
            for (int i = 0; i < text.length(); i++) {
                char c = text.charAt(i);
                if (capitalizeNext && Character.isLetter(c)) {
                    sb.append(Character.toUpperCase(c));
                    capitalizeNext = false;
                } else {
                    sb.append(c);
                }
                if (c == '.' || c == '!' || c == '?') {
                    capitalizeNext = true;
                }
            }
            String capitalized = sb.toString();
            if (!capitalized.equals(text)) {
                int selStart = editText.getSelectionStart();
                int selEnd = editText.getSelectionEnd();
                editText.setText(capitalized);
                try {
                    editText.setSelection(Math.min(selStart, capitalized.length()), Math.min(selEnd, capitalized.length()));
                } catch (Exception ignored) {}
            }
        }

        mIsFormatting = false;
    }
}
