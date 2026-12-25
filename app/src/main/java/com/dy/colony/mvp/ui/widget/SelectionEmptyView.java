package com.dy.colony.mvp.ui.widget;

import android.widget.TextView;

import androidx.annotation.StringRes;

import com.chad.library.adapter.base.BaseQuickAdapter;
import com.dy.colony.R;

public final class SelectionEmptyView {
    private SelectionEmptyView() {}

    public static void show(BaseQuickAdapter<?, ?> adapter, @StringRes int message) {
        TextView label = adapter.getEmptyView().findViewById(R.id.tv_empty);
        label.setText(message);
    }

    public static void completed(BaseQuickAdapter<?, ?> adapter, boolean searching) {
        show(adapter, searching ? R.string.selection_no_matches : R.string.selection_empty);
    }
}
