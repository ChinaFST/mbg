package com.dy.colony.mvp.presenter;

import android.app.AlertDialog;
import android.app.Application;
import android.content.DialogInterface;
import android.util.Pair;

import androidx.annotation.StringRes;
import androidx.lifecycle.Lifecycle;
import androidx.lifecycle.OnLifecycleEvent;

import com.apkfuns.logutils.LogUtils;
import com.dy.colony.BuildConfig;
import com.dy.colony.Constants;
import com.dy.colony.MyAppLocation;
import com.dy.colony.R;
import com.dy.colony.app.utils.TestRecordDisplayUtils;
import com.dy.colony.app.service.UpLoadIntentService;
import com.dy.colony.app.utils.DataUtils;
import com.dy.colony.app.utils.DiaLogUtils;
import com.dy.colony.app.utils.FileUtils;
import com.dy.colony.greendao.DBHelper;
import com.dy.colony.mvp.model.entity.eventbus.TestRecordChangedEvent;
import com.dy.colony.greendao.beans.Detection_Record_FGGD_NC;
import com.dy.colony.greendao.beans.JTJPoint;
import com.dy.colony.greendao.daos.Detection_Record_FGGD_NCDao;
import com.dy.colony.greendao.daos.JTJPointDao;
import com.dy.colony.mvp.ui.adapter.TestRecordAdapter;
import com.jess.arms.integration.AppManager;
import com.jess.arms.di.scope.FragmentScope;
import com.jess.arms.mvp.BasePresenter;
import com.jess.arms.http.imageloader.ImageLoader;

import io.reactivex.Completable;
import io.reactivex.Observable;
import io.reactivex.android.schedulers.AndroidSchedulers;
import io.reactivex.disposables.SerialDisposable;
import io.reactivex.schedulers.Schedulers;
import me.jessyan.rxerrorhandler.core.RxErrorHandler;
import me.jessyan.rxerrorhandler.handler.ErrorHandleSubscriber;

import javax.inject.Inject;

import com.dy.colony.mvp.contract.TestRecordContract;
import com.jess.arms.utils.ArmsUtils;
import com.jess.arms.utils.RxLifecycleUtils;
import com.trello.rxlifecycle2.android.FragmentEvent;

import org.greenrobot.greendao.query.QueryBuilder;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

@FragmentScope
public class TestRecordPresenter extends BasePresenter<TestRecordContract.Model, TestRecordContract.View> {
    @Inject
    RxErrorHandler mErrorHandler;
    @Inject
    Application mApplication;
    @Inject
    ImageLoader mImageLoader;
    @Inject
    AppManager mAppManager;

    @Inject
    List<Detection_Record_FGGD_NC> mList;
    @Inject
    TestRecordAdapter mAdapter;

    private final SerialDisposable recordQuery = new SerialDisposable();
    private int nextPage;


    @Inject
    public TestRecordPresenter(TestRecordContract.Model model, TestRecordContract.View rootView) {
        super(model, rootView);
    }

    @Override
    public void onDestroy() {
        recordQuery.dispose();
        super.onDestroy();
        this.mErrorHandler = null;
        this.mAppManager = null;
        this.mImageLoader = null;
        this.mApplication = null;
        this.mList = null;
        this.mAdapter = null;
    }

    public void seach(String keyWord, String startTime, String stopTime, String testMoudle, String testResult, boolean pullToRefresh) {

        QueryBuilder<Detection_Record_FGGD_NC> builder = DBHelper.getDetection_Record_FGGD_NCDao(MyAppLocation.myAppLocation).queryBuilder();
        if (!keyWord.isEmpty()) {
            builder = builder.whereOr(
                    Detection_Record_FGGD_NCDao.Properties.Samplename.like("%" + keyWord + "%"),
                    Detection_Record_FGGD_NCDao.Properties.Samplenum.like("%" + keyWord + "%"),
                    Detection_Record_FGGD_NCDao.Properties.Inspector.like("%" + keyWord + "%"),
                    Detection_Record_FGGD_NCDao.Properties.Testsite.like("%" + keyWord + "%"),
                    Detection_Record_FGGD_NCDao.Properties.Prosecutedunits.like("%" + keyWord + "%"),
                    Detection_Record_FGGD_NCDao.Properties.Prosecutedunits_adress.like("%" + keyWord + "%"),
                    Detection_Record_FGGD_NCDao.Properties.Test_method.like("%" + keyWord + "%"),
                    Detection_Record_FGGD_NCDao.Properties.Test_project.like("%" + keyWord + "%"),
                    Detection_Record_FGGD_NCDao.Properties.SerialNumber.like("%" + keyWord + "%"));
        }

        if (!ArmsUtils.getString(MyAppLocation.myAppLocation, R.string.all).equals(startTime) && !"全部".equals(startTime)) {
            Long starte = DataUtils.getNowtimeYYIMMIDD(startTime);
            Long stop = DataUtils.getNowtimeYYIMMIDD(stopTime);

            //LogUtils.d(aLong);
            builder = builder.where(Detection_Record_FGGD_NCDao.Properties.Testingtime.between(starte, stop + 86400000));
        }

        if (TestRecordDisplayUtils.isColloidalGold(testMoudle)) {
            builder.where(Detection_Record_FGGD_NCDao.Properties.Test_moudle.in(TestRecordDisplayUtils.GOLD));
        } else if (TestRecordDisplayUtils.isSpectrophotometry(testMoudle)) {
            builder.where(Detection_Record_FGGD_NCDao.Properties.Test_moudle.in(TestRecordDisplayUtils.SPECTRO));
        }
        if (TestRecordDisplayUtils.PASS.contains(testResult)) {
            builder.where(Detection_Record_FGGD_NCDao.Properties.Decisionoutcome.in(TestRecordDisplayUtils.PASS));
        } else if (TestRecordDisplayUtils.FAIL.contains(testResult)) {
            builder.where(Detection_Record_FGGD_NCDao.Properties.Decisionoutcome.in(TestRecordDisplayUtils.FAIL));
        } else if (getString(R.string.other).equals(testResult)) {
            builder.where(Detection_Record_FGGD_NCDao.Properties.Decisionoutcome.notIn(TestRecordDisplayUtils.PASS),
                    Detection_Record_FGGD_NCDao.Properties.Decisionoutcome.notIn(TestRecordDisplayUtils.FAIL));
        }

        loadPage(builder, pullToRefresh);
    }

    public void loadMore(boolean pullToRefresh) {
        loadPage(null, pullToRefresh);
    }

    public void cancelRecordQuery() {
        recordQuery.set(null);
    }

    private void loadPage(QueryBuilder<Detection_Record_FGGD_NC> builder, boolean refresh) {
        cancelRecordQuery();
        int page = refresh ? 0 : nextPage;
        if (refresh) {
            mRootView.showLoading();
        } else {
            mRootView.startLoadMore();
        }

        Observable<List<Detection_Record_FGGD_NC>> records = builder == null
                ? mModel.getDetection_Record_FGGD_NC_LoadMore(page, Constants.page_num)
                : mModel.getDetection_Record_FGGD_NC_Seach(builder, page, Constants.page_num);
        records.subscribeOn(Schedulers.io())
                .map(items -> Pair.create(items, builder == null
                        ? DBHelper.getDetection_Record_FGGD_NCDao(MyAppLocation.myAppLocation).count()
                        : builder.count()))
                .observeOn(AndroidSchedulers.mainThread())
                .compose(RxLifecycleUtils.bindUntilEvent(mRootView, FragmentEvent.DESTROY_VIEW))
                .doFinally(() -> {
                    if (refresh) {
                        mRootView.hideLoading();
                    } else {
                        mRootView.endLoadMore();
                    }
                })
                .doOnSubscribe(recordQuery::set)
                .subscribe(new ErrorHandleSubscriber<Pair<List<Detection_Record_FGGD_NC>, Long>>(mErrorHandler) {
                    @Override
                    public void onNext(Pair<List<Detection_Record_FGGD_NC>, Long> result) {
                        nextPage = page + 1;
                        if (refresh) mList.clear();
                        int start = mList.size();
                        for (Detection_Record_FGGD_NC item : result.first) {
                            item.checkState = false;
                            item.setSn(String.valueOf(mList.size() + 1));
                            mList.add(item);
                        }
                        if (refresh) {
                            mAdapter.notifyDataSetChanged();
                        } else if (!result.first.isEmpty()) {
                            mAdapter.notifyItemRangeInserted(start, result.first.size());
                        }
                        long count = result.second;
                        if (mList.size() >= count || result.first.size() < Constants.page_num) {
                            mRootView.sethasLoadedAllItemstrue();
                        } else {
                            mRootView.sethasLoadedAllItemsfase();
                        }
                        mRootView.setRecordCount(count);
                    }
                });
    }

    public void deleteData() {
        List<Detection_Record_FGGD_NC> checkData = new ArrayList<>();
        List<Detection_Record_FGGD_NC> data = mAdapter.getData();
        for (int i = 0; i < data.size(); i++) {
            Detection_Record_FGGD_NC nc = data.get(i);
            if (nc.checkState) {
                checkData.add(nc);
            }

        }
        if (checkData.size() == 0) {
            ArmsUtils.snackbarText(mApplication.getString(R.string.hint_pleaceselecedeletedata));
            return;
        }
        makeDeleteChose(checkData);
    }

    private void makeDeleteChose(List<Detection_Record_FGGD_NC> checkData) {
        AlertDialog.Builder dialog = new AlertDialog.Builder(mRootView.getActivity());
        dialog.setTitle(R.string.hint);
        dialog.setMessage(mApplication.getString(R.string.areyousuredelete) + checkData.size() + mApplication.getString(R.string.testresultitem));
        dialog.setPositiveButton(MyAppLocation.myAppLocation.getString(R.string.delete), new DialogInterface.OnClickListener() {
            @Override
            public void onClick(DialogInterface dialog, int which) {
                mRootView.showSportDialog(MyAppLocation.myAppLocation.getString(R.string.deleteing));
                Completable.fromAction(() -> deleteRecords(checkData))
                        .subscribeOn(Schedulers.io())
                        .observeOn(AndroidSchedulers.mainThread())
                        .compose(RxLifecycleUtils.bindUntilEvent(mRootView, FragmentEvent.DESTROY_VIEW))
                        .subscribe(mRootView::hideSportDialog, error -> {
                            mRootView.hideSportDialog();
                            mRootView.showMessage(error.getMessage() == null
                                    ? mApplication.getString(R.string.unknow_error) : error.getMessage());
                        });
            }
        });
        dialog.setNegativeButton(MyAppLocation.myAppLocation.getString(R.string.cancel), new DialogInterface.OnClickListener() {
            @Override
            public void onClick(DialogInterface dialog, int which) {
            }
        });
        dialog.show();
    }

    private static void deleteRecords(List<Detection_Record_FGGD_NC> records) {
        Application app = MyAppLocation.myAppLocation;
        Detection_Record_FGGD_NCDao recordsDao = DBHelper.getDetection_Record_FGGD_NCDao(app);
        JTJPointDao pointsDao = DBHelper.getJTJPointDao(app);
        boolean changed = false;
        try {
            for (Detection_Record_FGGD_NC entity : records) {
                String code = entity.getSysCode();
                if (TestRecordDisplayUtils.isColloidalGold(entity.getTest_Moudle())) {
                    FileUtils.deleteBitmapByUUID_LEVEL1(code);
                    FileUtils.deleteBitmapByUUID_LEVEL2(code);
                }
                recordsDao.delete(entity);
                changed = true;
                for (JTJPoint point : pointsDao.queryBuilder().where(JTJPointDao.Properties.Uuid.eq(code)).list()) {
                    pointsDao.delete(point);
                }
            }
        } finally {
            if (changed) TestRecordChangedEvent.post();
        }
    }

    public void uploadData() {
        List<Detection_Record_FGGD_NC> checkData = new ArrayList<>();
        List<Detection_Record_FGGD_NC> isuped = new ArrayList<>();
        List<Detection_Record_FGGD_NC> data = mAdapter.getData();
        for (int i = 0; i < data.size(); i++) {
            Detection_Record_FGGD_NC entity = data.get(i);

            Detection_Record_FGGD_NC nc = (Detection_Record_FGGD_NC) entity;
            if (nc.checkState) {
                String decisionoutcome = nc.getDecisionoutcome();

                if (!getString(R.string.ok).equals(decisionoutcome) && !getString(R.string.ng).equals(decisionoutcome)) {
                    ArmsUtils.snackbarText(getString(R.string.testresult) + "：" + getString(R.string.Upload_not_supported));
                    continue;
                }
                // LogUtils.d(new Gson().toJson(nc));
                checkData.add(nc);

                if (nc.getIsupload() == 1) {
                    //checkData.remove(nc);
                    isuped.add(nc);
                }

            }

        }
        if (checkData.size() == 0) {
            ArmsUtils.snackbarText(getString(R.string.sel_need_test_record));
            return;
        }

        if (!BuildConfig.DEBUG) {
            if (isuped.size() == checkData.size()) {
                ArmsUtils.snackbarText(getString(R.string.selected_data_has_upload));
                return;
            }
        }

        //list 倒叙
        Collections.reverse(checkData);
        uploadByIntentService(checkData);
    }


    private String getString(@StringRes int id) {
        return mRootView.getActivity().getString(id);
    }

    private void uploadByIntentService(List<Detection_Record_FGGD_NC> data) {
        LogUtils.d("uploadByIntentService");
        for (int i = 0; i < data.size(); i++) {
            Detection_Record_FGGD_NC nc = data.get(i);
            UpLoadIntentService.startUpLoad(mRootView.getActivity(), nc.getId());
        }
    }
}
