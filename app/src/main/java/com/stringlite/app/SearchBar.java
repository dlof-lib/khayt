package com.stringlite.app;

import android.app.Activity;
import android.content.Context;
import android.graphics.drawable.GradientDrawable;
import android.text.Editable;
import android.text.InputFilter;
import android.text.InputType;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.View;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputMethodManager;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.function.Consumer;

/** A rounded search field: magnifier, words, and a cross that empties it. */
final class SearchBar extends LinearLayout {
    final EditText input;
    private final TextView cross;
    private final GradientDrawable paper = new GradientDrawable();

    SearchBar(Activity a, String hint, String words, Consumer<String> typed, Consumer<String> submit) {
        super(a);
        setGravity(Gravity.CENTER_VERTICAL);
        setMinimumHeight(Ui.dp(a, 52));
        setPadding(Ui.dp(a, 16), 0, Ui.dp(a, 4), 0);
        paper.setColor(0xFFFFFFFF);
        paper.setCornerRadius(Ui.dp(a, 26));
        paper.setStroke(Ui.dp(a, 1), 0xFFEDE4CC);
        setBackground(paper);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.setMargins(Ui.dp(a, 3), Ui.dp(a, 4), Ui.dp(a, 3), Ui.dp(a, 6));
        setLayoutParams(lp);

        ImageView glass = new ImageView(a);
        glass.setImageResource(R.drawable.ic_ui_search);
        glass.setColorFilter(0xFF756B58);
        addView(glass, new LinearLayout.LayoutParams(Ui.dp(a, 20), Ui.dp(a, 20)));

        input = new EditText(a);
        input.setBackground(null);
        input.setSingleLine(true);
        input.setInputType(InputType.TYPE_CLASS_TEXT);
        input.setImeOptions(EditorInfo.IME_ACTION_SEARCH);
        input.setFilters(new InputFilter[]{new InputFilter.LengthFilter(60)});
        input.setHint(hint);
        input.setHintTextColor(0xFF968C78);
        input.setTextColor(0xFF1F1B16);
        input.setTextSize(15);
        input.setPadding(Ui.dp(a, 10), Ui.dp(a, 8), Ui.dp(a, 10), Ui.dp(a, 8));
        input.setText(words);
        input.setSelection(input.length());
        addView(input, new LinearLayout.LayoutParams(0, -2, 1));

        cross = Ui.text(a, "✕", 16, false);
        cross.setTextColor(0xFF756B58);
        cross.setGravity(Gravity.CENTER);
        cross.setContentDescription("مسح البحث");
        cross.setVisibility(words.isEmpty() ? INVISIBLE : VISIBLE);
        addView(cross, new LinearLayout.LayoutParams(Ui.dp(a, 48), Ui.dp(a, 48)));

        cross.setOnClickListener(v -> {
            input.setText("");
            focus();
        });
        input.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {
            }

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
                cross.setVisibility(s.length() == 0 ? INVISIBLE : VISIBLE);
                typed.accept(s.toString().trim());
            }

            @Override
            public void afterTextChanged(Editable s) {
            }
        });
        input.setOnEditorActionListener((v, action, event) -> {
            if (event != null && event.getAction() != android.view.KeyEvent.ACTION_DOWN) return true;
            hideKeyboard();
            submit.accept(input.getText().toString().trim());
            return true;
        });
        input.setOnFocusChangeListener((v, on) -> paper.setStroke(Ui.dp(a, on ? 2 : 1), on ? Ui.ACCENT : 0xFFEDE4CC));
    }

    /** A bar that only opens the search page, for other screens. */
    static SearchBar door(Activity a, String hint, Runnable open) {
        SearchBar bar = new SearchBar(a, hint, "", w -> { }, w -> { });
        bar.input.setFocusable(false);
        View.OnClickListener go = v -> open.run();
        bar.input.setOnClickListener(go);
        bar.setOnClickListener(go);
        return bar;
    }

    void focus() {
        input.requestFocus();
        input.post(() -> keyboard().showSoftInput(input, InputMethodManager.SHOW_IMPLICIT));
    }

    void hideKeyboard() {
        keyboard().hideSoftInputFromWindow(getWindowToken(), 0);
        input.clearFocus();
    }

    private InputMethodManager keyboard() {
        return (InputMethodManager) getContext().getSystemService(Context.INPUT_METHOD_SERVICE);
    }
}
