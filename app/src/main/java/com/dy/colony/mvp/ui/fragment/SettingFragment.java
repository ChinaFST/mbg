package com.dy.colony.mvp.ui.fragment;

import android.content.DialogInterface;
import android.content.Intent;
import android.content.res.Configuration;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.CompoundButton;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.cardview.widget.CardView;

import com.apkfuns.logutils.LogUtils;
import com.blankj.utilcode.util.StringUtils;
import com.dy.colony.Constants;
import com.dy.colony.R;
import com.dy.colony.app.utils.DiaLogUtils;
import com.dy.colony.app.utils.SPUtils;
import com.dy.colony.di.component.DaggerSettingComponent;
import com.dy.colony.greendao.beans.Detection_Record_FGGD_NC;
import com.dy.colony.greendao.beans.User;
import com.dy.colony.language.LanguageUtils;
import com.dy.colony.language.MultiLanguage;
import com.dy.colony.language.SPUtil;
import com.dy.colony.mvp.contract.SettingContract;
import com.dy.colony.mvp.model.entity.ObjUserData;
import com.dy.colony.mvp.presenter.SettingPresenter;
import com.dy.colony.mvp.ui.activity.HandleLightSettingActivity;
import com.dy.colony.mvp.ui.activity.LoginActivity;
import com.jess.arms.base.BaseFragment;
import com.google.android.material.switchmaterial.SwitchMaterial;
import com.jess.arms.di.component.AppComponent;
import com.jess.arms.utils.ArmsUtils;

import java.util.Collections;
import java.util.List;

import butterknife.BindView;
import butterknife.OnCheckedChanged;
import butterknife.OnClick;

public class SettingFragment extends BaseFragment<SettingPresenter> implements SettingContract.View {

    @BindView(R.id.iv_avatar)
    ImageView ivAvatar;
    @BindView(R.id.tv_username)
    TextView tvUsername;
    @BindView(R.id.tv_user_info)
    TextView tvUserInfo;
    @BindView(R.id.btn_logout)
    Button btnLogout;
    @BindView(R.id.switch_auto_upload)
    CheckBox switchAutoUpload;
    @BindView(R.id.cv_language_setting)
    CardView cvLanguageSetting;
    @BindView(R.id.tv_language_value)
    TextView tvLanguageValue;

    public static SettingFragment newInstance() {
        return new SettingFragment();
    }

    @Override
    public void setupFragmentComponent(@NonNull AppComponent appComponent) {
        DaggerSettingComponent //如找不到该类,请编译一下项目
                .builder()
                .appComponent(appComponent)
                .view(this)
                .build()
                .inject(this);
    }

    @Override
    public View initView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_setting, container, false);
    }

    @Override
    public void onConfigurationChanged(@NonNull Configuration newConfig) {
        super.onConfigurationChanged(newConfig);
        View view = getView();
        if (view == null) return;
        view.<TextView>findViewById(R.id.label_handle_light).setText(R.string.handle_light_setting);
        view.<TextView>findViewById(R.id.label_language).setText(R.string.language_setting);
        view.<TextView>findViewById(R.id.tv_auto_upload).setText(R.string.auto_upload);
        btnLogout.setText(R.string.login_out);
        if (Constants.IS_OFFLINE_MODE) tvUsername.setText(R.string.offline_use);
        updateLanguageDisplay();
    }

    @Override
    public void initData(@Nullable Bundle savedInstanceState) {
        //setUser();
        if (Constants.IS_OFFLINE_MODE) {
            tvUsername.setText(getString(R.string.offline_use));
            btnLogout.setVisibility(View.GONE);
        } else {
            setPlatformUser();
            btnLogout.setVisibility(View.VISIBLE);
        }
        // 初始化开关状态

        switchAutoUpload.setChecked(Constants.AUTO_UPLOAD);
        switchAutoUpload.setOnCheckedChangeListener(new CompoundButton.OnCheckedChangeListener() {
            @Override
            public void onCheckedChanged(CompoundButton buttonView, boolean isChecked) {
                SPUtils.put(getActivity(), Constants.KEY_AUTO_UPLOAD, isChecked);
                Constants.AUTO_UPLOAD = isChecked;
                if (isChecked) {
                    showMessage(getString(R.string.auto_upload_enabled));
                } else {
                    showMessage(getString(R.string.autoupload_disabled));
                }
            }
        });

        updateLanguageDisplay();
    }

    private void updateLanguageDisplay() {
        if (getActivity() == null) return;
        int select = SPUtil.getInstance(getActivity()).getSelectLanguage();
        switch (select) {
            case LanguageUtils.LANGUAGE_AUTO:
                tvLanguageValue.setText(R.string.follow_system);
                break;
            case LanguageUtils.LANGUAGE_CHINESE:
                tvLanguageValue.setText(R.string.simplified_chinese);
                break;
            case LanguageUtils.LANGUAGE_ENGLISH:
                tvLanguageValue.setText(R.string.english);
                break;
            default:
                tvLanguageValue.setText(R.string.follow_system);
                break;
        }
    }

    private void setUser() {
        User user = Constants.NOWUSER;
        if (user != null) {
            String name = user.getName();
            if (name == null || name.isEmpty()) {
                name = user.getUsername();
            }
            tvUsername.setText(name);

            String info = user.getUnit();
            if (info == null || info.isEmpty()) {
                info = user.getJobname();
            }
            if (info == null || info.isEmpty()) {
                info = user.getPhone();
            }
            tvUserInfo.setText(info != null ? info : "");
        }
    }

    private void setPlatformUser() {
        ObjUserData user = Constants.USER_PLATFORM;
        if (user != null) {
            if (user.getUser() != null) {
                tvUsername.setText(user.getUser().getUser_name());
                tvUserInfo.setText(user.getUser().getD_depart_name());
            }

        }
    }

    @OnClick({R.id.btn_logout, R.id.cv_avatar_main, R.id.cv_handle_light, R.id.cv_language_setting})
    public void click(View view) {
        switch (view.getId()) {
            case R.id.btn_logout:
                //Constants.NOWUSER = null;
                // 如果需要清除持久化的用户信息，可以根据需求添加
                // SPUtils.remove(getActivity(), Constants.KEY_USERINFOR_JSON);
                Constants.USER_PLATFORM = null;
                startLogin();
                break;
            case R.id.cv_avatar_main:
                if (Constants.IS_OFFLINE_MODE) {
                    showHint();
                }
                break;
            case R.id.cv_handle_light:
                startActivity(new Intent(getActivity(), HandleLightSettingActivity.class));
                break;
            case R.id.cv_language_setting:
                showLanguageSelectDialog();
                break;
        }

    }

    private void showLanguageSelectDialog() {
        if (getActivity() == null) return;
        int currentSelect = SPUtil.getInstance(getActivity()).getSelectLanguage();
        String[] items = new String[]{
                getString(R.string.follow_system),
                getString(R.string.simplified_chinese),
                getString(R.string.english)
        };
        new AlertDialog.Builder(getActivity())
                .setTitle(R.string.select_language)
                .setSingleChoiceItems(items, currentSelect, (dialog, which) -> {
                    dialog.dismiss();
                    if (which != currentSelect) {
                        LanguageUtils.saveSelectLanguage(requireContext(), which);
                        MultiLanguage.setApplicationLanguage(requireContext());
                        // 跟随系统与指定语言一致时，系统可能不会分发配置变化。
                        updateLanguageDisplay();
                    }
                })
                .setNegativeButton(R.string.cancel, null)
                .show();
    }

    private void startLogin() {
        Intent intent = new Intent(getActivity(), LoginActivity.class);
        intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        startActivity(intent);
        if (getActivity() != null) {
            getActivity().finish();
        }
    }

    private void showHint() {
        DiaLogUtils.showAlert(getActivity(), getString(R.string.hint), getString(R.string.not_login_hint), getString(R.string.sure), new DialogInterface.OnClickListener() {
            @Override
            public void onClick(DialogInterface dialog, int which) {
                startLogin();
            }
        }, getActivity().getString(R.string.cancel), new DialogInterface.OnClickListener() {
            @Override
            public void onClick(DialogInterface dialog, int which) {
            }
        }).show();
    }


    @Override
    public void setData(@Nullable Object data) {

    }

    @Override
    public void showMessage(@NonNull String message) {
        ArmsUtils.snackbarText(message);
    }
}
