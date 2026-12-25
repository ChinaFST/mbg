package com.dy.colony.mvp.ui.activity;

import android.Manifest;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.res.Configuration;
import android.graphics.Color;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Environment;
import android.provider.Settings;
import android.util.Log;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.activity.OnBackPressedCallback;
import androidx.annotation.Nullable;
import androidx.core.app.ActivityCompat;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.fragment.app.Fragment;
import androidx.fragment.app.FragmentManager;
import androidx.fragment.app.FragmentTransaction;

import com.apkfuns.logutils.LogUtils;
import com.dy.colony.R;
import com.dy.colony.app.utils.FileUtils;
import com.dy.colony.app.utils.PermissionUtils;
import com.dy.colony.di.component.DaggerHomeComponent;
import com.dy.colony.language.LanguageUtils;
import com.dy.colony.mvp.contract.HomeContract;
import com.dy.colony.mvp.contract.IBackPressed;
import com.dy.colony.mvp.presenter.HomePresenter;
import com.dy.colony.mvp.ui.fragment.MainFragment;
import com.dy.colony.mvp.ui.fragment.SettingFragment;
import com.dy.colony.mvp.ui.fragment.TestRecordFragment;
import com.jess.arms.base.BaseActivity;
import com.jess.arms.di.component.AppComponent;
import com.jess.arms.utils.ArmsUtils;

import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import butterknife.BindView;
import butterknife.OnClick;

import static com.jess.arms.utils.Preconditions.checkNotNull;

public class HomeActivity extends BaseActivity<HomePresenter> implements HomeContract.View {

    @BindView(R.id.fragment_container)
    FrameLayout mFragmentContainer;
    @BindView(R.id.bottom_bar)
    LinearLayout mBottomBar;
    @BindView(R.id.nav_main)
    LinearLayout mNavMain;
    @BindView(R.id.nav_record)
    LinearLayout mNavRecord;
    @BindView(R.id.nav_settings)
    LinearLayout mNavSettings;


    private static final String TAG_MAIN = "main";
    private static final String TAG_TEST_RECORD = "test_record";
    private static final String TAG_SETTING = "setting";
    private static final String SELECT_TAB = "select_tab";
    private int selectedTab;
    private Locale displayedLocale;
    private FragmentManager mFragmentManager;
    private MainFragment mMainFragment;
    private SettingFragment mSettingFragment;
    private TestRecordFragment mTestRecordFragment;
    private Fragment mCurrentFragment;
    private long mExitTime = 0;

    @Override
    public void setupActivityComponent(@NonNull AppComponent appComponent) {
        DaggerHomeComponent //如找不到该类,请编译一下项目
                .builder()
                .appComponent(appComponent)
                .view(this)
                .build()
                .inject(this);
    }

    @Override
    public int initView(@Nullable Bundle savedInstanceState) {
        return R.layout.activity_home; //如果你不需要框架帮你设置 setContentView(id) 需要自行设置,请返回 0
    }

    @Override
    public void initData(@Nullable Bundle savedInstanceState) {
        applyBottomBarWindowInsets();
        if (savedInstanceState == null) checkAppPermissions();
        mFragmentManager = getSupportFragmentManager();
        displayedLocale = LanguageUtils.getLocale(getResources().getConfiguration());
        mMainFragment = (MainFragment) mFragmentManager.findFragmentByTag(TAG_MAIN);
        mTestRecordFragment = (TestRecordFragment) mFragmentManager.findFragmentByTag(TAG_TEST_RECORD);
        mSettingFragment = (SettingFragment) mFragmentManager.findFragmentByTag(TAG_SETTING);
        int tabIndex = getIntent() == null ? 0 : getIntent().getIntExtra(SELECT_TAB, 0);
        if (savedInstanceState != null) {
            tabIndex = savedInstanceState.getInt(SELECT_TAB, tabIndex);
        }
        showFragment(tabIndex);
        getOnBackPressedDispatcher().addCallback(this, new OnBackPressedCallback(true) {
            @Override
            public void handleOnBackPressed() {
                if (mCurrentFragment instanceof IBackPressed && ((IBackPressed) mCurrentFragment).onBackPressed()) {
                    return;
                }
                _exit();
            }
        });
        //GpioUtils.writeGpioDirectly("/sys/class/gpiocontrol/gpiocontrol/gpiocontrol150",1+"");
        // GpioUtils.writeGpioWithSu("/sys/class/gpiocontrol/gpiocontrol/gpiocontrol150",1+"");
    }

    @Override
    protected void onSaveInstanceState(@NonNull Bundle outState) {
        outState.putInt(SELECT_TAB, selectedTab);
        super.onSaveInstanceState(outState);
    }

    @Override
    public void onConfigurationChanged(@NonNull Configuration newConfig) {
        super.onConfigurationChanged(newConfig);
        Locale locale = LanguageUtils.getLocale(getResources().getConfiguration());
        if (displayedLocale == null || LanguageUtils.isSameLanguage(displayedLocale, locale)) return;
        displayedLocale = locale;
        this.<TextView>findViewById(R.id.label_nav_main).setText(R.string.home);
        this.<TextView>findViewById(R.id.label_nav_record).setText(R.string.test_record);
        this.<TextView>findViewById(R.id.label_nav_settings).setText(R.string.settings);
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        if (intent != null && intent.hasExtra(SELECT_TAB)) {
            int tabIndex = intent.getIntExtra(SELECT_TAB, 0);
            showFragment(tabIndex);
        }
    }

    /**
     * targetSdk 35+ 强制边到边绘制，底部栏需主动避开系统导航栏，否则会与三键/手势条重合。
     */
    private void applyBottomBarWindowInsets() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
            getWindow().setNavigationBarColor(Color.WHITE);
        }
        WindowCompat.getInsetsController(getWindow(), getWindow().getDecorView())
                .setAppearanceLightNavigationBars(true);

        final int padLeft = mBottomBar.getPaddingLeft();
        final int padTop = mBottomBar.getPaddingTop();
        final int padRight = mBottomBar.getPaddingRight();
        final int padBottom = mBottomBar.getPaddingBottom();
        ViewCompat.setOnApplyWindowInsetsListener(mBottomBar, (v, windowInsets) -> {
            Insets navInsets = windowInsets.getInsets(WindowInsetsCompat.Type.navigationBars());
            v.setPadding(padLeft, padTop, padRight, padBottom + navInsets.bottom);
            return windowInsets;
        });
        ViewCompat.requestApplyInsets(mBottomBar);
    }

    private void checkAppPermissions() {
        PermissionUtils.requestAppInitPermissions(this, new PermissionUtils.Callback() {
            @Override
            public void onGranted(List<String> grantedPermissions, boolean all) {
                FileUtils.initPathlevel1();
                FileUtils.initPathlevel2();
            }

            @Override
            public void onDenied(List<String> deniedPermissions, boolean never) {
                LogUtils.d("Permission denied: " + deniedPermissions);
                if (never) {
                    ArmsUtils.snackbarText("请在系统设置中授予必要权限");
                }
            }
        });
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, @NonNull String[] permissions, @NonNull int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        LogUtils.d("onRequestPermissionsResult");
    }

    @Override
    public void showLoading() {

    }

    @Override
    public void hideLoading() {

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
        finish();
    }

    @OnClick({R.id.nav_main, R.id.nav_record, R.id.nav_settings})
    public void onViewClicked(View view) {
        switch (view.getId()) {
            case R.id.nav_main:
                showFragment(0);
                break;
            case R.id.nav_record:
                showFragment(1);
                break;
            case R.id.nav_settings:
                showFragment(2);
                break;

            default:
                break;
        }
    }


    private void showFragment(int index) {
        selectedTab = index;
        FragmentTransaction transaction = mFragmentManager.beginTransaction();
        hideFragments(transaction);
        mNavMain.setSelected(false);
        mNavRecord.setSelected(false);
        mNavSettings.setSelected(false);
        switch (index) {
            case 0:
                mNavMain.setSelected(true);
                if (mMainFragment == null) {
                    mMainFragment = MainFragment.newInstance();
                    transaction.add(R.id.fragment_container, mMainFragment, TAG_MAIN);
                } else {
                    transaction.show(mMainFragment);
                }
                mCurrentFragment = mMainFragment;
                break;

            case 1:
                mNavRecord.setSelected(true);
                if (mTestRecordFragment == null) {
                    mTestRecordFragment = TestRecordFragment.newInstance();
                    transaction.add(R.id.fragment_container, mTestRecordFragment, TAG_TEST_RECORD);
                } else {
                    transaction.show(mTestRecordFragment);
                }
                mCurrentFragment = mTestRecordFragment;
                break;
            case 2:
                mNavSettings.setSelected(true);
                if (mSettingFragment == null) {
                    mSettingFragment = SettingFragment.newInstance();
                    transaction.add(R.id.fragment_container, mSettingFragment, TAG_SETTING);
                } else {
                    transaction.show(mSettingFragment);
                }
                mCurrentFragment = mSettingFragment;
                break;
        }
        transaction.commit();
    }

    private void hideFragments(FragmentTransaction transaction) {
        if (mMainFragment != null) transaction.hide(mMainFragment);
        if (mTestRecordFragment != null) transaction.hide(mTestRecordFragment);
        if (mSettingFragment != null) transaction.hide(mSettingFragment);
    }

    /**
     * 退出
     */
    private void _exit() {
        if (System.currentTimeMillis() - mExitTime > 2000) {
            Toast.makeText(getApplicationContext(), getString(R.string.hint_exit_app), Toast.LENGTH_SHORT).show();
            mExitTime = System.currentTimeMillis();
        } else {
            ArmsUtils.exitApp();
        }
    }


}
