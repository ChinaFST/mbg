package com.dy.colony.mvp.ui.activity;

import android.os.Bundle;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.dy.colony.R;
import com.dy.colony.mvp.ui.fragment.TestRecordFragment;
import com.jess.arms.base.BaseActivity;
import com.jess.arms.di.component.AppComponent;

/** 从检测页面进入时复用首页的记录列表，返回时保留检测页面。 */
public class TestRecordNewActivity extends BaseActivity {

    @Override
    public void setupActivityComponent(@NonNull AppComponent appComponent) {
        // 记录列表由 Fragment 注入。
    }

    @Override
    public boolean useEventBus() {
        return false;
    }

    @Override
    public int initView(@Nullable Bundle savedInstanceState) {
        return R.layout.activity_testrecordnew;
    }

    @Override
    public void initData(@Nullable Bundle savedInstanceState) {
        if (getSupportFragmentManager().findFragmentById(R.id.fragment_container) == null) {
            TestRecordFragment records = TestRecordFragment.newInstance();
            Bundle args = new Bundle();
            args.putBoolean("standalone", true);
            records.setArguments(args);
            getSupportFragmentManager().beginTransaction().add(R.id.fragment_container, records).commitNow();
        }
    }
}
