package com.dy.colony.mvp.contract;

import android.app.Activity;

import com.jess.arms.mvp.IView;

public interface SampleListView extends IView {
    Activity getActivity();
    void startLoadMore();
    void endLoadMore();
    void setShowPgeText(String text);
    void sethasLoadedAllItemsfase();
    void sethasLoadedAllItemstrue();
}
