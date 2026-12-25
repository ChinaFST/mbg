package com.dy.colony.mvp.presenter;

import android.app.Application;

import com.dy.colony.R;
import com.dy.colony.mvp.ui.widget.SelectionEmptyView;
import com.dy.colony.mvp.model.entity.base.BaseProjectMessage;
import com.dy.colony.mvp.ui.adapter.ChoseProjectMessageAdapter;
import com.jess.arms.integration.AppManager;
import com.jess.arms.di.scope.ActivityScope;
import com.jess.arms.mvp.BasePresenter;
import com.jess.arms.http.imageloader.ImageLoader;

import io.reactivex.Observable;
import io.reactivex.disposables.SerialDisposable;
import io.reactivex.annotations.NonNull;
import me.jessyan.rxerrorhandler.core.RxErrorHandler;
import me.jessyan.rxerrorhandler.handler.ErrorHandleSubscriber;

import javax.inject.Inject;

import com.dy.colony.mvp.contract.ChoseProjectContract;
import com.jess.arms.utils.ArmsUtils;
import com.jess.arms.utils.RxLifecycleUtils;

import java.util.List;

@ActivityScope
public class ChoseProjectPresenter extends BasePresenter<ChoseProjectContract.Model, ChoseProjectContract.View> {
    @Inject
    RxErrorHandler mErrorHandler;
    @Inject
    Application mApplication;
    @Inject
    ImageLoader mImageLoader;
    @Inject
    AppManager mAppManager;

    @Inject
    List<BaseProjectMessage> mTestItemList;
    @Inject
    ChoseProjectMessageAdapter mAdapter;

    private final SerialDisposable query = new SerialDisposable();

    @Inject
    public ChoseProjectPresenter(ChoseProjectContract.Model model, ChoseProjectContract.View rootView) {
        super(model, rootView);
    }

    @Override
    public void onDestroy() {
        query.dispose();
        super.onDestroy();
        this.mErrorHandler = null;
        this.mAppManager = null;
        this.mImageLoader = null;
        this.mApplication = null;
    }

    public void loadProject(String from, String... keyword) {
        Observable<List<? extends BaseProjectMessage>> source;
        if ("fggd".equals(from)) {
            source = mModel.loadFGGDitem(0, keyword);
        } else if ("jtj".equals(from)) {
            source = mModel.loadJTJitem(2, keyword);
        } else {
            ArmsUtils.snackbarText("参数错误");
            mRootView.killMyself();
            return;
        }
        SelectionEmptyView.show(mAdapter, R.string.loading);
        source.compose(RxLifecycleUtils.bindToLifecycle(mRootView))
                .doOnError(error -> {
                    mTestItemList.clear();
                    SelectionEmptyView.show(mAdapter, R.string.selection_load_failed);
                    mAdapter.notifyDataSetChanged();
                    mRootView.showProjectCount(0);
                })
                .doOnSubscribe(query::set)
                .subscribe(new ErrorHandleSubscriber<List<? extends BaseProjectMessage>>(mErrorHandler) {
                    @Override
                    public void onNext(@NonNull List<? extends BaseProjectMessage> projects) {
                        mTestItemList.clear();
                        mTestItemList.addAll(projects);
                        SelectionEmptyView.completed(mAdapter, keyword.length > 0);
                        mAdapter.notifyDataSetChanged();
                        mRootView.showProjectCount(projects.size());
                    }
                });
    }
}
