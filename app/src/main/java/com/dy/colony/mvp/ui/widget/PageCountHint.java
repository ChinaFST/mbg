package com.dy.colony.mvp.ui.widget;

import android.content.Context;
import android.view.MotionEvent;
import android.view.View;
import android.widget.TextView;

import androidx.recyclerview.widget.RecyclerView;

import com.dy.colony.Constants;
import com.dy.colony.R;

public final class PageCountHint {
    private PageCountHint() {}

    public static void bind(RecyclerView list, TextView hint) {
        list.addOnItemTouchListener(new RecyclerView.SimpleOnItemTouchListener() {
            @Override
            public boolean onInterceptTouchEvent(RecyclerView rv, MotionEvent event) {
                int action = event.getActionMasked();
                if (action == MotionEvent.ACTION_DOWN || action == MotionEvent.ACTION_MOVE) {
                    hint.setVisibility(View.VISIBLE);
                } else if (action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_CANCEL) {
                    hint.setVisibility(View.GONE);
                }
                return false;
            }
        });
    }

    public static String format(Context context, long count) {
        long pages = (count + Constants.page_num - 1) / Constants.page_num;
        return context.getString(R.string.general) + pages + context.getString(R.string.page)
                + count + context.getString(R.string.item);
    }
}
