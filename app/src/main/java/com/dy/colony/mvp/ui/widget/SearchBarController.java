package com.dy.colony.mvp.ui.widget;

import android.content.Context;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.KeyEvent;
import android.view.MenuItem;
import android.view.View;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputMethodManager;
import android.widget.EditText;

import androidx.activity.OnBackPressedCallback;
import androidx.activity.OnBackPressedDispatcherOwner;
import androidx.appcompat.widget.Toolbar;

import com.dy.colony.R;

/** 只管理搜索栏交互。查询及分页由页面负责。 */
public final class SearchBarController implements TextWatcher {
    private static final long DELAY_MS = 300;
    private static final String STATE = "keyword";
    private final View bar, title, back;
    private final EditText input;
    private final InputMethodManager keyboard;
    private final OnBackPressedCallback backCallback = new OnBackPressedCallback(false) {
        @Override
        public void handleOnBackPressed() {
            close();
        }
    };

    public interface Listener {
        void onSearch(String keyword);
    }

    private final Listener listener;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Runnable pending = this::submit;
    private MenuItem searchItem;
    private String applied = "";

    public SearchBarController(Toolbar toolbar, View title, View back, Bundle state, Listener listener) {
        this.title = title;
        this.back = back;
        this.listener = listener;
        bar = toolbar.findViewById(R.id.record_search);
        input = bar.findViewById(R.id.record_keyword);
        keyboard = (InputMethodManager) toolbar.getContext().getSystemService(Context.INPUT_METHOD_SERVICE);
        if (state != null && state.containsKey(STATE)) {
            setOpen(true);
            input.setText(state.getString(STATE, ""));
            input.setSelection(input.length());
        }
        bar.findViewById(R.id.record_close_search).setOnClickListener(v -> close());
        input.addTextChangedListener(this);
        input.setOnEditorActionListener((v, action, event) -> {
            if (action == EditorInfo.IME_ACTION_SEARCH || (event != null
                    && event.getKeyCode() == KeyEvent.KEYCODE_ENTER && event.getAction() == KeyEvent.ACTION_DOWN)) {
                submit();
                hideKeyboard();
                return true;
            }
            return false;
        });
    }

    public void bindBack(OnBackPressedDispatcherOwner owner) {
        owner.getOnBackPressedDispatcher().addCallback(owner, backCallback);
    }

    public void bind(MenuItem item) {
        searchItem = item;
        item.setVisible(!isOpen());
        item.setOnMenuItemClickListener(clicked -> {
            open();
            return true;
        });
    }

    public void saveState(Bundle out) {
        if (isOpen()) out.putString(STATE, input.getText().toString());
    }

    public boolean isOpen() {
        return bar.getVisibility() == View.VISIBLE;
    }

    private void setOpen(boolean open) {
        backCallback.setEnabled(open);
        title.setVisibility(open ? View.GONE : View.VISIBLE);
        if (back != null) back.setVisibility(open ? View.GONE : View.VISIBLE);
        if (searchItem != null) searchItem.setVisible(!open);
        bar.setVisibility(open ? View.VISIBLE : View.GONE);
    }

    public void open() {
        setOpen(true);
        input.requestFocus();
        keyboard.showSoftInput(input, InputMethodManager.SHOW_IMPLICIT);
    }

    public void hideKeyboard() {
        if (input.hasFocus()) {
            keyboard.hideSoftInputFromWindow(input.getWindowToken(), 0);
            input.clearFocus();
        }
    }

    public void close() {
        handler.removeCallbacks(pending);
        hideKeyboard();
        setOpen(false);
        input.setText("");
        listener.onSearch(commitKeyword());
    }

    public boolean handleBackPressed() {
        if (!isOpen()) return false;
        close();
        return true;
    }

    public String getKeyword() {
        return input.getText().toString().trim();
    }

    /** 筛选或下拉刷新时一并提交当前输入，避免延迟任务重复查询。 */
    public String commitKeyword() {
        handler.removeCallbacks(pending);
        applied = getKeyword();
        return applied;
    }

    public boolean hasPendingInput() {
        return !applied.equals(getKeyword());
    }

    private void submit() {
        handler.removeCallbacks(pending);
        if (hasPendingInput()) listener.onSearch(commitKeyword());
    }

    @Override
    public void afterTextChanged(Editable text) {
        if (!isOpen()) return;
        handler.removeCallbacks(pending);
        if (text.length() == 0) submit();
        else handler.postDelayed(pending, DELAY_MS);
    }

    @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
    @Override public void onTextChanged(CharSequence s, int start, int before, int count) {}

    public void release() {
        backCallback.remove();
        handler.removeCallbacks(pending);
        input.removeTextChangedListener(this);
        input.setOnEditorActionListener(null);
        bar.findViewById(R.id.record_close_search).setOnClickListener(null);
        if (searchItem != null) searchItem.setOnMenuItemClickListener(null);
    }
}
