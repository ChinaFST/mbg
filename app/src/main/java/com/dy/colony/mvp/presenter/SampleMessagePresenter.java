package com.dy.colony.mvp.presenter;

import android.app.Application;
import android.webkit.URLUtil;

import com.apkfuns.logutils.LogUtils;
import com.dy.colony.BuildConfig;
import com.dy.colony.MyAppLocation;
import com.dy.colony.R;
import com.dy.colony.app.utils.FileIOUtils;
import com.dy.colony.app.utils.JxlUtils;
import com.dy.colony.greendao.beans.FoodItemAndStandard;
import com.dy.colony.mvp.model.entity.OutMoudle;
import com.dy.colony.mvp.model.entity.UpdateFileMessage;
import com.dy.colony.mvp.ui.adapter.SampleMessageAdapter;
import com.google.gson.Gson;
import com.jess.arms.di.component.AppComponent;
import com.jess.arms.integration.AppManager;
import com.jess.arms.di.scope.ActivityScope;
import com.jess.arms.mvp.BasePresenter;
import com.jess.arms.http.imageloader.ImageLoader;

import io.reactivex.Observable;
import io.reactivex.ObservableEmitter;
import io.reactivex.ObservableOnSubscribe;
import io.reactivex.android.schedulers.AndroidSchedulers;
import io.reactivex.annotations.NonNull;
import io.reactivex.schedulers.Schedulers;
import me.jessyan.retrofiturlmanager.RetrofitUrlManager;
import me.jessyan.rxerrorhandler.core.RxErrorHandler;
import me.jessyan.rxerrorhandler.handler.ErrorHandleSubscriber;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.Response;
import okhttp3.ResponseBody;

import javax.inject.Inject;

import com.dy.colony.mvp.contract.SampleMessageContract;
import com.jess.arms.utils.ArmsUtils;
import com.jess.arms.utils.RxLifecycleUtils;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.util.List;

@ActivityScope
public class SampleMessagePresenter extends BasePresenter<SampleMessageContract.Model, SampleMessageContract.View> {
    @Inject
    RxErrorHandler mErrorHandler;
    @Inject
    Application mApplication;
    @Inject
    ImageLoader mImageLoader;
    @Inject
    AppManager mAppManager;
    @Inject
    Gson mGson;
    @Inject
    SampleMessageAdapter mAdapter;
    @Inject
    SampleListPager pager;

    @Inject
    public SampleMessagePresenter(SampleMessageContract.Model model, SampleMessageContract.View rootView) {
        super(model, rootView);
    }

    @Override
    public void onDestroy() {
        pager.dispose();
        super.onDestroy();
        this.mErrorHandler = null;
        this.mAppManager = null;
        this.mImageLoader = null;
        this.mApplication = null;
        this.mGson = null;
        this.mAdapter = null;
    }

    public void querySamples(String keyword, boolean refresh) {
        pager.load(mRootView, mAdapter, "", keyword, refresh, mModel::getFoodItemAndStandard);
    }

    public void inPutJxl(List<String> list, boolean b) {
        JxlUtils.inToXlsFoodAndItem(list, b)
                .doOnSubscribe(disposable -> {
                    mRootView.showSportDialog(MyAppLocation.myAppLocation.getString(R.string.importdata));
                })
                .subscribeOn(AndroidSchedulers.mainThread())
                .observeOn(AndroidSchedulers.mainThread())
                .doFinally(() -> {
                    mRootView.hideSportDialog();
                })
                .compose(RxLifecycleUtils.bindToLifecycle(mRootView))
                .subscribe(new ErrorHandleSubscriber<List<String>>(mErrorHandler) {
                    @Override
                    public void onNext(List<String> strings) {
                        String s = "";
                        for (int i = 0; i < strings.size(); i++) {
                            s = s + strings.get(i) + "\r\n";
                        }
                        ArmsUtils.snackbarText(s);
                        mRootView.onRefreshList();
                    }


                });
    }

    public void outPutJxl_other(String path, String filename, String sheetname) {

        mModel.getJXLs()
                .subscribeOn(Schedulers.io())
                .doOnSubscribe(disposable -> {
                    mRootView.showSportDialog(MyAppLocation.myAppLocation.getString(R.string.preparingdata));
                })
                .subscribeOn(AndroidSchedulers.mainThread())
                .observeOn(AndroidSchedulers.mainThread())
                .doFinally(() -> {
                    mRootView.hideSportDialog();
                })
                .compose(RxLifecycleUtils.bindToLifecycle(mRootView))
                .subscribe(new ErrorHandleSubscriber<List<OutMoudle>>(mErrorHandler) {
                    @Override
                    public void onNext(List<OutMoudle> moudles) {
                        mRootView.hideSportDialog();
                        if (moudles.size() <= 1) {
                            mRootView.showSportDialog(MyAppLocation.myAppLocation.getString(R.string.nodatatoexport));
                        } else {
                            out(path, filename, sheetname, moudles);
                        }
                    }

                });


    }

    private void out(String path, String filename, String sheetname, List<OutMoudle> moudles) {

        JxlUtils.outTo_xls_1Sheet(path, filename, sheetname, moudles).subscribeOn(Schedulers.io())
                .doOnSubscribe(disposable -> {
                    mRootView.showSportDialog(MyAppLocation.myAppLocation.getString(R.string.exportingdata));
                })
                .subscribeOn(AndroidSchedulers.mainThread())
                .observeOn(AndroidSchedulers.mainThread())
                .doFinally(() -> {
                    mRootView.hideSportDialog();
                })
                .compose(RxLifecycleUtils.bindToLifecycle(mRootView))
                .subscribe(new ErrorHandleSubscriber<Boolean>(mErrorHandler) {
                    @Override
                    public void onNext(Boolean aBoolean) {
                        LogUtils.d("onNext");
                    }

                    @Override
                    public void onComplete() {
                        LogUtils.d("onComplete");

                        mRootView.hideSportDialog();

                    }

                });

    }


}