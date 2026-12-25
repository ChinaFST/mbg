package com.dy.colony.mvp.ui.fragment;

import android.content.Intent;
import android.content.res.Configuration;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.ImageButton;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.cardview.widget.CardView;

import com.dy.colony.R;
import com.dy.colony.di.component.DaggerMainComponent;
import com.dy.colony.mvp.contract.MainContract;
import com.dy.colony.mvp.presenter.MainPresenter;
import com.dy.colony.mvp.ui.activity.EditorProjectActivity;
import com.dy.colony.mvp.ui.activity.FGGD_TestActivity;
import com.dy.colony.mvp.ui.activity.JTJ_TestActivity;
import com.dy.colony.mvp.ui.activity.SampleMessageActivity;
import com.jess.arms.base.BaseFragment;
import com.jess.arms.di.component.AppComponent;

import butterknife.BindView;
import butterknife.OnClick;

public class MainFragment extends BaseFragment<MainPresenter> implements MainContract.View {
    @BindView(R.id.card_1)
    CardView card_1;
    @BindView(R.id.card_2)
    CardView card_2;
    @BindView(R.id.fl_jtj)
    FrameLayout fl_jtj;
    @BindView(R.id.fl_fggd)
    FrameLayout fl_fggd;

    public static MainFragment newInstance() {
        return new MainFragment();
    }

    @Override
    public void setupFragmentComponent(@NonNull AppComponent appComponent) {
        DaggerMainComponent //如找不到该类,请编译一下项目
                .builder()
                .appComponent(appComponent)
                .view(this)
                .build()
                .inject(this);
    }

    @Override
    public View initView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_main, container, false);
    }

    @Override
    public void onConfigurationChanged(@NonNull Configuration newConfig) {
        super.onConfigurationChanged(newConfig);
        View view = getView();
        if (view == null) return;
        view.<TextView>findViewById(R.id.label_food_safety).setText(R.string.conventional_food_safety);
        view.<TextView>findViewById(R.id.label_start_test).setText(R.string.start_test);
        view.<TextView>findViewById(R.id.label_jtj).setText(R.string.JTJ_TestMoudle_P);
        view.<TextView>findViewById(R.id.label_halal_title).setText(R.string.halal_verification);
        view.<TextView>findViewById(R.id.label_halal_test).setText(R.string.halal_verification);
        view.<TextView>findViewById(R.id.label_pork_alcohol).setText(R.string.pork_alcohol);
    }

    @Override
    public void initData(@Nullable Bundle savedInstanceState) {
        initClickListener();
    }

    private void initClickListener() {
        card_1.setOnLongClickListener(new View.OnLongClickListener() {
            @Override
            public boolean onLongClick(View v) {
                if (fl_fggd.getVisibility() == View.GONE) {
                    fl_fggd.setVisibility(View.VISIBLE);
                } else {
                    fl_fggd.setVisibility(View.GONE);
                }

                return true;
            }
        });
        card_2.setOnLongClickListener(new View.OnLongClickListener() {
            @Override
            public boolean onLongClick(View v) {
                if (fl_jtj.getVisibility() == View.GONE) {
                    fl_jtj.setVisibility(View.VISIBLE);
                } else {
                    fl_jtj.setVisibility(View.GONE);
                }
                return true;
            }
        });
    }

    @Override
    public void setData(@Nullable Object data) {

    }

    @Override
    public void showMessage(@NonNull String message) {

    }

    @OnClick({R.id.card_1, R.id.card_2, R.id.card_3, R.id.card_4, R.id.editor_project_fggd, R.id.editor_project_jtj,R.id.editor_sample_jtj,R.id.editor_sample_fggd})
    public void onClick(View view) {
        switch (view.getId()) {
            case R.id.card_1:
                launchActivity(new Intent(getActivity(), FGGD_TestActivity.class));
                break;
            case R.id.card_2:
                launchActivity(new Intent(getActivity(), JTJ_TestActivity.class));
                break;
            case R.id.card_3:
                launchActivity(new Intent(getActivity(), JTJ_TestActivity.class).putExtra("type", 1));
                break;
            case R.id.card_4:
                launchActivity(new Intent(getActivity(), JTJ_TestActivity.class).putExtra("type", 2));
                break;
            case R.id.editor_project_fggd:
                Intent intent = new Intent(mContext, EditorProjectActivity.class);
                intent.putExtra("from", "fggd");
                launchActivity(intent);
                break;
            case R.id.editor_project_jtj:
                Intent intent1 = new Intent(mContext, EditorProjectActivity.class);
                intent1.putExtra("from", "jtj");
                launchActivity(intent1);
                break;
            case R.id.editor_sample_jtj:
            case R.id.editor_sample_fggd:
                launchActivity(new Intent(getContext(), SampleMessageActivity.class));
                break;
            default:
                break;
        }
    }
}