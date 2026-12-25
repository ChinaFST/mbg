package com.dy.colony.mvp.presenter;

import android.app.Application;

import com.dy.colony.greendao.beans.Company_Point;
import com.dy.colony.mvp.model.entity.base.BaseUntilMessage;
import com.dy.colony.mvp.ui.adapter.ChooseSampleAdapter;
import com.jess.arms.integration.AppManager;
import com.jess.arms.di.scope.ActivityScope;
import com.jess.arms.mvp.BasePresenter;
import com.jess.arms.http.imageloader.ImageLoader;

import javax.inject.Inject;

import com.dy.colony.mvp.contract.ChoseSampleContract;

@ActivityScope
public class ChoseSamplePresenter extends BasePresenter<ChoseSampleContract.Model, ChoseSampleContract.View> {
    @Inject
    Application mApplication;
    @Inject
    ImageLoader mImageLoader;
    @Inject
    AppManager mAppManager;

    @Inject
    ChooseSampleAdapter mAdapter;

    @Inject
    SampleListPager pager;

    @Inject
    public ChoseSamplePresenter(ChoseSampleContract.Model model, ChoseSampleContract.View rootView) {
        super(model, rootView);
    }

    @Override
    public void onDestroy() {
        pager.dispose();
        super.onDestroy();
        this.mAppManager = null;
        this.mImageLoader = null;
        this.mApplication = null;
    }


    public void querySamples(String keyword, String projectName, String from, boolean refresh) {
        pager.load(mRootView, mAdapter, projectName, keyword, refresh,
                (page, size, builder) -> mModel.getSample(page, size, builder, from));
    }
}
