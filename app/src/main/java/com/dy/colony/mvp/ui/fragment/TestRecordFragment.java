package com.dy.colony.mvp.ui.fragment;

import android.app.AlertDialog;
import android.content.Intent;
import android.content.res.Configuration;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.Spinner;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.widget.Toolbar;
import androidx.recyclerview.widget.RecyclerView;
import androidx.swiperefreshlayout.widget.SwipeRefreshLayout;

import com.apkfuns.logutils.LogUtils;
import com.chad.library.adapter.base.BaseQuickAdapter;
import com.dy.colony.Constants;
import com.dy.colony.R;
import com.dy.colony.mvp.model.entity.eventbus.TestRecordChangedEvent;
import com.dy.colony.mvp.ui.widget.PageCountHint;
import com.dy.colony.mvp.ui.widget.SearchBarController;
import com.dy.colony.di.component.DaggerTestRecordComponent;
import com.dy.colony.greendao.beans.Detection_Record_FGGD_NC;
import com.dy.colony.mvp.contract.IBackPressed;
import com.dy.colony.mvp.contract.TestRecordContract;
import com.dy.colony.mvp.presenter.TestRecordPresenter;
import com.dy.colony.mvp.ui.activity.TestRecordMessageActivity;
import com.dy.colony.mvp.ui.adapter.TestRecordAdapter;
import com.dy.colony.mvp.ui.widget.MyDatePickerDialog;
import com.google.android.material.appbar.AppBarLayout;
import com.jess.arms.base.BaseFragment;
import com.jess.arms.di.component.AppComponent;
import com.jess.arms.utils.ArmsUtils;
import com.paginate.Paginate;

import org.greenrobot.eventbus.Subscribe;
import org.greenrobot.eventbus.ThreadMode;

import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.Date;
import java.util.List;

import javax.inject.Inject;

import butterknife.BindView;
import butterknife.OnClick;
import dmax.dialog.SpotsDialog;

import static com.jess.arms.utils.Preconditions.checkNotNull;

public class TestRecordFragment extends BaseFragment<TestRecordPresenter> implements TestRecordContract.View, SwipeRefreshLayout.OnRefreshListener, IBackPressed {
    @Inject
    RecyclerView.LayoutManager mLayoutManager;
    @Inject
    AlertDialog mSportDialog;
    @Inject
    TestRecordAdapter mAdapter;
    @Inject
    List<Detection_Record_FGGD_NC> mDetection_record_fggd_ncs;
    @BindView(R.id.re_allcheck)
    CheckBox mAllcheck;
    @BindView(R.id.re_recyclerView)
    RecyclerView mRecyclerView;
    @BindView(R.id.re_swipeRefreshLayout)
    SwipeRefreshLayout mSwipeRefreshLayout;
    @BindView(R.id.re_showpage)
    TextView mShowpage;
    @BindView(R.id.record_title)
    TextView mToolbarTitle;
    @BindView(R.id.record_toolbar)
    Toolbar mToolbar;
    @BindView(R.id.record_search)
    View mSearchBar;
    @BindView(R.id.record_keyword)
    EditText mKeywordInput;
    @BindView(R.id.toolbar_container)
    FrameLayout mToolbarContainer;
    @BindView(R.id.toolbarly)
    AppBarLayout mToolbarly;
    @BindView(R.id.test_moudle)
    Spinner mTestMoudle;
    @BindView(R.id.layout_moudle)
    LinearLayout mLayoutMoudle;
    @BindView(R.id.test_project)
    Button mTestProject;
    @BindView(R.id.test_time)
    Button mTestTime;
    @BindView(R.id.layout_time)
    LinearLayout mLayoutTime;
    @BindView(R.id.test_result)
    Spinner mTestResult;
    @BindView(R.id.layout_result)
    LinearLayout mLayoutResult;
    @Inject
    List<Detection_Record_FGGD_NC> mList;
    private SearchBarController search;
    private Bundle restoredState;
    private Paginate mPaginate;
    private String keyWord = "";
    private boolean isLoadingMore;
    private boolean hasLoadedAllItems;
    private long recordCount;
    private int modulePosition;
    private int resultPosition;
    private boolean recordsChanged;
    private final Runnable refreshChangedRecords = this::refreshIfVisible;

    @Subscribe(threadMode = ThreadMode.MAIN)
    public void onRecordsChanged(TestRecordChangedEvent event) {
        recordsChanged = true;
        if (search != null && isResumed() && !isHidden()) {
            mRecyclerView.removeCallbacks(refreshChangedRecords);
            mRecyclerView.postDelayed(refreshChangedRecords, 100);
        }
    }

    private void refreshIfVisible() {
        if (recordsChanged && search != null && isResumed() && !isHidden()) {
            mRecyclerView.scrollToPosition(0);
            queryRecords(true);
        }
    }

    @Override
    public void onResume() {
        super.onResume();
        refreshIfVisible();
    }

    @Override
    public void onPause() {
        if (search != null) search.hideKeyboard();
        super.onPause();
    }

    @Subscribe(threadMode = ThreadMode.MAIN)
    public void onEvent(Detection_Record_FGGD_NC nc) {
        if (search == null) return;
        String code = nc.getSysCode();
        List<Detection_Record_FGGD_NC> data = mAdapter.getData();
        for (int i = 0; i < data.size(); i++) {
            Detection_Record_FGGD_NC entity = data.get(i);
            if (((Detection_Record_FGGD_NC) entity).getSysCode().equals(code)) {
                mDetection_record_fggd_ncs.set(i, nc);
                mAdapter.notifyItemChanged(i);
                return;
            }

        }
    }

    public static TestRecordFragment newInstance() {
        TestRecordFragment fragment = new TestRecordFragment();
        return fragment;
    }

    @Override
    public void setupFragmentComponent(@NonNull AppComponent appComponent) {
        DaggerTestRecordComponent //如找不到该类,请编译一下项目
                .builder()
                .appComponent(appComponent)
                .view(this)
                .build()
                .inject(this);
    }

    @Override
    public View initView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        // FragmentActivityCreated 回调可能已清空保存状态，在创建视图时先取出。
        restoredState = savedInstanceState;
        return inflater.inflate(R.layout.fragment_testrecord, container, false);
    }


    @Override
    public boolean onBackPressed() {
        return search != null && search.handleBackPressed();
    }

    @Override
    public void onConfigurationChanged(@NonNull Configuration newConfig) {
        super.onConfigurationChanged(newConfig);
        View view = getView();
        if (view == null) return;
        view.<TextView>findViewById(R.id.label_module).setText(R.string.testmoudle);
        view.<TextView>findViewById(R.id.label_project).setText(R.string.testproject);
        view.<TextView>findViewById(R.id.label_time).setText(R.string.testtime_);
        view.<TextView>findViewById(R.id.label_result).setText(R.string.result);
        view.<TextView>findViewById(R.id.header_number).setText(R.string.str_number);
        view.<TextView>findViewById(R.id.header_sample).setText(R.string.samplename);
        view.<TextView>findViewById(R.id.header_project).setText(R.string.testproject);
        view.<TextView>findViewById(R.id.header_result).setText(R.string.testresult);
        view.<TextView>findViewById(R.id.header_time).setText(R.string.testtime);
        view.<TextView>findViewById(R.id.header_unit).setText(R.string.inspectedunit);
        view.<TextView>findViewById(R.id.header_operator).setText(R.string.testpeople);
        view.<TextView>findViewById(R.id.header_details).setText(R.string.details);
        mToolbarTitle.setText(R.string.test_record);
        mToolbar.getMenu().findItem(R.id.action_search).setTitle(R.string.seach);
        mToolbar.getMenu().findItem(R.id.menu_delete_testitem).setTitle(R.string.delete);
        mToolbar.getMenu().findItem(R.id.menu_upload_testitem).setTitle(R.string.upload);
        mKeywordInput.setHint(R.string.pleaceinputkeyword);
        mSearchBar.findViewById(R.id.record_close_search)
                .setContentDescription(getString(R.string.close_record_search));
        mTestProject.setText(R.string.all);
        if (stoptime == null || stoptime.isEmpty()) {
            starttime = getString(R.string.all);
            mTestTime.setText(starttime);
        }
        initSpinner();
        mAdapter.getEmptyView().<TextView>findViewById(R.id.tv_empty).setText(R.string.nomore_data);
        if (mAdapter.getFooterLayoutCount() > 0) {
            mAdapter.getFooterLayout().<TextView>findViewById(R.id.showmessage).setText(R.string.nomore_data);
        }
        setRecordCount(recordCount);
        mAdapter.notifyDataSetChanged();
    }

    @Override
    public void initData(@Nullable Bundle savedInstanceState) {
        if (restoredState != null) savedInstanceState = restoredState;
        restoredState = null;
        initRecycle();
        initToolbar(savedInstanceState);
        starttime = getString(R.string.all);
        if (savedInstanceState != null) {
            modulePosition = savedInstanceState.getInt("module");
            resultPosition = savedInstanceState.getInt("result");
            if (savedInstanceState.containsKey("start")) {
                starttime = savedInstanceState.getString("start");
                stoptime = savedInstanceState.getString("stop");
                mTestTime.setText(starttime.equals(stoptime) ? starttime : starttime + "-\n" + stoptime);
            }
        }
        initSpinner();
        queryRecords(true);
        initPaginate();
    }

    @Override
    public void onSaveInstanceState(@NonNull Bundle outState) {
        super.onSaveInstanceState(outState);
        outState.putInt("module", modulePosition);
        outState.putInt("result", resultPosition);
        if (stoptime != null && !stoptime.isEmpty()) {
            outState.putString("start", starttime);
            outState.putString("stop", stoptime);
        }
        if (search != null) search.saveState(outState);
    }

    private void initToolbar(Bundle state) {
        View back = mToolbar.findViewById(R.id.record_back);
        if (getArguments() != null && getArguments().getBoolean("standalone")) {
            back.setVisibility(View.VISIBLE);
            back.setOnClickListener(v -> requireActivity().finish());
        } else {
            back = null;
        }
        search = new SearchBarController(mToolbar, mToolbarTitle, back, state, keyword -> queryRecords(true));
        if (back != null) search.bindBack(requireActivity());
        mToolbar.inflateMenu(R.menu.testrecord_toobar_menu);
        mToolbar.getMenu().findItem(R.id.menu_upload_testitem).setVisible(!Constants.IS_OFFLINE_MODE);
        search.bind(mToolbar.getMenu().findItem(R.id.action_search));
        mToolbar.setOnMenuItemClickListener(item -> {
            switch (item.getItemId()) {
                case R.id.menu_delete_testitem:
                    mPresenter.deleteData();
                    return true;
                case R.id.menu_upload_testitem:
                    mPresenter.uploadData();
                    return true;
                default:
                    return false;
            }
        });
    }

    private void initSpinner() {
        mTestMoudle.setOnItemSelectedListener(null);
        mTestResult.setOnItemSelectedListener(null);
        customSpinner(1, mTestResult);
        customSpinner(0, mTestMoudle);
        mTestMoudle.setSelection(modulePosition);
        mTestResult.setSelection(resultPosition);
        AdapterView.OnItemSelectedListener listener = new AdapterView.OnItemSelectedListener() {
            @Override
            public void onItemSelected(AdapterView<?> parent, View view, int position, long id) {
                int module = mTestMoudle.getSelectedItemPosition();
                int result = mTestResult.getSelectedItemPosition();
                if (module == modulePosition && result == resultPosition) return;
                modulePosition = module;
                resultPosition = result;
                queryRecords(true);
            }

            @Override
            public void onNothingSelected(AdapterView<?> parent) {
            }
        };
        mTestMoudle.setOnItemSelectedListener(listener);
        mTestResult.setOnItemSelectedListener(listener);
    }

    private void customSpinner(int type, Spinner spinner) {
        String[] moudles;
        if (type == 1) {
            moudles = getResources().getStringArray(R.array.results);
        } else {
            moudles = getResources().getStringArray(R.array.moudles);
        }

        ArrayAdapter<String> arrayAdapter1 = new ArrayAdapter<String>(getContext(), R.layout.spinner_item_main, moudles);
        arrayAdapter1.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        spinner.setAdapter(arrayAdapter1);
    }

    private boolean hasQueryConditions() {
        return !keyWord.isEmpty() || modulePosition != 0 || resultPosition != 0
                || (stoptime != null && !stoptime.isEmpty());
    }

    private void queryRecords(boolean refresh) {
        if (refresh) {
            recordsChanged = false;
            mRecyclerView.removeCallbacks(refreshChangedRecords);
            keyWord = search.commitKeyword();
            mAllcheck.setChecked(false);
            hasLoadedAllItems = false;
            mAdapter.removeAllFooterView();
        }
        if (hasQueryConditions()) {
            mPresenter.seach(keyWord, starttime, stoptime, mTestMoudle.getSelectedItem().toString(),
                    mTestResult.getSelectedItem().toString(), refresh);
        } else {
            mPresenter.loadMore(refresh);
        }
    }

    @Override
    public void onHiddenChanged(boolean hidden) {
        super.onHiddenChanged(hidden);
        if (hidden && search != null) search.hideKeyboard();
        if (!hidden) refreshIfVisible();
    }

    @Override
    public void onDestroyView() {
        mRecyclerView.removeCallbacks(refreshChangedRecords);
        mPresenter.cancelRecordQuery();
        if (mPaginate != null) {
            mPaginate.unbind();
            mPaginate = null;
        }
        search.release();
        search = null;
        mToolbar.findViewById(R.id.record_back).setOnClickListener(null);
        mToolbar.setOnMenuItemClickListener(null);
        mTestMoudle.setOnItemSelectedListener(null);
        mTestResult.setOnItemSelectedListener(null);
        mSwipeRefreshLayout.setOnRefreshListener(null);
        mAdapter.setOnItemClickListener(null);
        mRecyclerView.setAdapter(null);
        mRecyclerView.setLayoutManager(null);
        hideSportDialog();
        super.onDestroyView();
    }

    private void initRecycle() {
        mSwipeRefreshLayout.setOnRefreshListener(this);
        ArmsUtils.configRecyclerView(mRecyclerView, mLayoutManager);
        mAdapter.setEmptyView(R.layout.emptyview, (ViewGroup) mRecyclerView.getParent());
        mRecyclerView.setAdapter(mAdapter);
        // 快速切换查询时，避免旧动画仍占用 BaseQuickAdapter 复用的空视图和页脚。
        mRecyclerView.setItemAnimator(null);
        PageCountHint.bind(mRecyclerView, mShowpage);

        mAdapter.setOnItemClickListener(new BaseQuickAdapter.OnItemClickListener() {
            @Override
            public void onItemClick(BaseQuickAdapter adapter, View view, int position) {
                Detection_Record_FGGD_NC item = mAdapter.getData().get(position);
                Intent intent = new Intent(getActivity(), TestRecordMessageActivity.class);
                Bundle extras = new Bundle();
                extras.putParcelable("data", item);
                intent.putExtras(extras);
                startActivity(intent);
            }
        });
    }

    private void initPaginate() {
        if (mPaginate == null) {
            Paginate.Callbacks callbacks = new Paginate.Callbacks() {
                @Override
                public void onLoadMore() {
                    if (!isLoading() && !hasLoadedAllItems) queryRecords(false);
                }

                @Override
                public boolean isLoading() {
                    return isLoadingMore || search.hasPendingInput();
                }

                @Override
                public boolean hasLoadedAllItems() {
                    // LogUtils.d("hasLoadedAllItems");
                    return hasLoadedAllItems;
                }
            };

            mPaginate = Paginate.with(mRecyclerView, callbacks)
                    //预加载两页，在数据量大的时候加载会很慢
                    //.setLoadingTriggerThreshold(Constants.page_num * 2)
                    .setLoadingTriggerThreshold(0)
                    .addLoadingListItem(false)
                    .build();
        }
    }

    @Override
    public void setData(@Nullable Object data) {

    }

    /**
     * 开始加载更多
     */
    @Override
    public void startLoadMore() {
        isLoadingMore = true;
    }

    /**
     * 结束加载更多
     */
    @Override
    public void endLoadMore() {
        isLoadingMore = false;
    }

    @Override
    public void showAlertDialog() {
        if (!mSportDialog.isShowing()) {
            getActivity().runOnUiThread(new Runnable() {
                @Override
                public void run() {
                    mSportDialog.show();
                }
            });
        }
    }

    @Override
    public void hindAlertDialog() {
        if (mSportDialog.isShowing()) {
            getActivity().runOnUiThread(new Runnable() {
                @Override
                public void run() {
                    mSportDialog.dismiss();
                }
            });
        }
    }

    @Override
    public void setRecordCount(long count) {
        recordCount = count;
        mShowpage.setText(PageCountHint.format(requireContext(), count));
    }

    @Override
    public void sethasLoadedAllItemstrue() {
        hasLoadedAllItems = true;
        if (mAdapter.getData().isEmpty()) return;
        View inflate = LayoutInflater.from(getActivity()).inflate(R.layout.footview_layout, null);
        TextView id = (TextView) inflate.findViewById(R.id.showmessage);
        id.setText(getString(R.string.nomore_data));
        mAdapter.addFooterView(inflate);
    }

    @Override
    public void sethasLoadedAllItemsfase() {
        hasLoadedAllItems = false;
    }

    @Override
    public void showLoading() {
        // LogUtils.d("showLoading");
        isLoadingMore = true;
        mSwipeRefreshLayout.setRefreshing(true);

    }

    @Override
    public void hideLoading() {

        isLoadingMore = false;
        mSwipeRefreshLayout.setRefreshing(false);

    }

    @Override
    public void showSportDialog(String title) {
        LogUtils.d(title);
        //尝试先消除上次的dialog 避免弹框不消失
        if (mSportDialog != null) {
            if (mSportDialog.isShowing()) {
                mSportDialog.dismiss();
            }
        }
        mSportDialog = new SpotsDialog.Builder().setContext(getActivity()).setCancelable(false).build();
        mSportDialog.setMessage(title);
        mSportDialog.show();
    }

    @Override
    public void hideSportDialog() {
        if (mSportDialog != null) {
            if (mSportDialog.isShowing()) {
                mSportDialog.dismiss();
            }
        }
    }


    @Override
    public void onRefresh() {
        queryRecords(true);
    }

    @OnClick({R.id.test_time, R.id.re_allcheck})
    public void onClick(View view) {
        switch (view.getId()) {

            case R.id.test_time:
                choseTime1();
                break;
            case R.id.re_allcheck:
                LogUtils.d("全选");
                List<Detection_Record_FGGD_NC> data = mAdapter.getData();
                for (int i = 0; i < data.size(); i++) {
                    Detection_Record_FGGD_NC entity = data.get(i);
                    ((Detection_Record_FGGD_NC) entity).checkState = mAllcheck.isChecked();
                }
                mAdapter.notifyDataSetChanged();
                break;
        }
    }

    private String starttime;
    private String stoptime;

    private void choseTime1() {
        MyDatePickerDialog myDatePickerDialog = new MyDatePickerDialog(getActivity(), AlertDialog.THEME_HOLO_LIGHT);
        myDatePickerDialog.setOnImgDialogListener(new MyDatePickerDialog.OnImgDialogListener() {
            @Override
            public void onItemImg(int year1_start, int month1_start, int day1_start, int year1_stop, int month1_stop, int day1_stop, String type) {
                LogUtils.d(year1_start + "年" + month1_start + "月" + day1_start + "日" + year1_stop + "年" + month1_stop + "月" + day1_stop + "日" + type);
                Calendar calendarstart = Calendar.getInstance();
                calendarstart.set(year1_start, month1_start, day1_start);
                Calendar calendarstop = Calendar.getInstance();
                calendarstop.set(year1_stop, month1_stop, day1_stop);


                Date time1 = calendarstart.getTime();
                Date time2 = calendarstop.getTime();

                if (time1.getTime() > time2.getTime()) {
                    starttime = getTime(time2);
                    stoptime = getTime(time1);
                    mTestTime.setText(starttime + "-\n" + stoptime);
                } else if (time1.getTime() < time2.getTime()) {
                    starttime = getTime(time1);
                    stoptime = getTime(time2);
                    mTestTime.setText(starttime + "-\n" + stoptime);

                } else {
                    starttime = getTime(time1);
                    stoptime = getTime(time2);
                    mTestTime.setText(starttime);
                }


                queryRecords(true);
            }

            @Override
            public void cancle() {
                starttime = getString(R.string.all);
                stoptime = "";
                mTestTime.setText(R.string.all);

                queryRecords(true);
            }
        });
        myDatePickerDialog.myShow();
    }


    private String getTime(Date date) {
        SimpleDateFormat df = new SimpleDateFormat("yyyy/MM/dd");
        return df.format(date);
    }

    @Override
    public void showMessage(@NonNull String message) {
        checkNotNull(message);
        ArmsUtils.snackbarText(message);
    }

    @Override
    public void launchActivity(@NonNull Intent intent) {
        checkNotNull(intent);
        ArmsUtils.startActivity(intent);
    }

    @Override
    public void killMyself() {

    }
}
