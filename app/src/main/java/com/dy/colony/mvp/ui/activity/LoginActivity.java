package com.dy.colony.mvp.ui.activity;

import android.annotation.SuppressLint;
import android.app.Activity;
import android.content.Intent;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.os.Build;
import android.os.Bundle;
import android.os.PersistableBundle;
import android.view.View;
import android.view.Window;
import android.view.WindowManager;
import android.view.WindowInsets;
import android.view.WindowInsetsAnimation;
import android.window.SplashScreenView;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.CompoundButton;
import android.widget.EditText;
import android.widget.RelativeLayout;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.annotation.RequiresApi;
import androidx.core.view.OneShotPreDrawListener;

import com.apkfuns.logutils.LogUtils;
import com.blankj.utilcode.util.StringUtils;
import com.dy.colony.BuildConfig;
import com.dy.colony.Constants;
import com.dy.colony.R;
import com.dy.colony.app.utils.OpenCvUtils;
import com.dy.colony.app.utils.SPUtils;
import com.dy.colony.di.component.DaggerLoginComponent;
import com.dy.colony.greendao.beans.User;
import com.dy.colony.mvp.contract.LoginContract;
import com.dy.colony.mvp.model.entity.ObjUserData;
import com.dy.colony.mvp.presenter.LoginPresenter;
import com.google.gson.Gson;
import com.jess.arms.base.BaseActivity;
import com.jess.arms.di.component.AppComponent;
import com.jess.arms.utils.ArmsUtils;

import java.util.List;

import javax.inject.Inject;

import butterknife.BindView;
import butterknife.ButterKnife;
import butterknife.OnClick;
import me.jessyan.autosize.internal.CancelAdapt;

import static com.jess.arms.utils.Preconditions.checkNotNull;

public class LoginActivity extends BaseActivity<LoginPresenter> implements LoginContract.View, CancelAdapt {

    @BindView(R.id.usename)
    EditText mUsename;
    @BindView(R.id.password)
    EditText mPassword;
    @BindView(R.id.cb)
    CheckBox mCb;
    @BindView(R.id.login)
    Button mLogin;
    @BindView(R.id.callours)
    TextView mCallours;
    @BindView(R.id.online_register)
    TextView mOnlineRegister;
    @BindView(R.id.version)
    TextView mVersion;
    @BindView(R.id.activity_login)
    RelativeLayout mActivityLogin;
    @BindView(R.id.appname)
    TextView mAppname;
    @BindView(R.id.test)
    TextView mTest;
    @Inject
    Gson mGson;


    @Override
    protected void onCreate(Bundle savedInstanceState) {
        setTheme(R.style.AppTheme);
        super.onCreate(savedInstanceState);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            syncSplashWithNavigationBar();
        }
        ButterKnife.bind(this);
        Intent intent = getIntent();
        Bundle extras = intent.getExtras();
        if (extras != null) {
            Object userinfo = extras.get("userinfo");
            if (userinfo != null) {
                if (userinfo instanceof User) {
                    mUsename.setText(((User) userinfo).getUsername());
                    mPassword.setText(((User) userinfo).getPassword());
                }
            }
        }
    }

    @RequiresApi(Build.VERSION_CODES.S)
    private void syncSplashWithNavigationBar() {
        // 系统三键退出时保留原启动画面，避免三键滑过登录页底部文字。
        class SplashExit extends WindowInsetsAnimation.Callback {
            private SplashScreenView splash;
            private boolean animating;

            SplashExit() {
                super(DISPATCH_MODE_CONTINUE_ON_SUBTREE);
            }

            @Override
            public void onPrepare(@NonNull WindowInsetsAnimation animation) {
                if ((animation.getTypeMask() & WindowInsets.Type.navigationBars()) != 0) {
                    animating = true;
                }
            }

            @NonNull
            @Override
            public WindowInsets onProgress(@NonNull WindowInsets insets,
                                           @NonNull List<WindowInsetsAnimation> runningAnimations) {
                return insets;
            }

            @Override
            public void onEnd(@NonNull WindowInsetsAnimation animation) {
                if ((animation.getTypeMask() & WindowInsets.Type.navigationBars()) != 0) {
                    animating = false;
                    releaseIfReady();
                }
            }

            void onExit(SplashScreenView view) {
                splash = view;
                releaseIfReady();
            }

            private void releaseIfReady() {
                if (animating || splash == null) return;
                // onEnd 分发期间不能修改 DecorView 的子视图。
                mActivityLogin.setWindowInsetsAnimationCallback(null);
                splash.post(splash::remove);
                splash = null;
            }
        }
        SplashExit exit = new SplashExit();
        mActivityLogin.setWindowInsetsAnimationCallback(exit);
        getSplashScreen().setOnExitAnimationListener(exit::onExit);
    }

    @Override
    public void setupActivityComponent(@NonNull AppComponent appComponent) {
        DaggerLoginComponent //如找不到该类,请编译一下项目
                .builder()
                .appComponent(appComponent)
                .view(this)
                .build()
                .inject(this);
    }

    @Override
    public int initView(@Nullable Bundle savedInstanceState) {
        return R.layout.activity_login; //如果你不需要框架帮你设置 setContentView(id) 需要自行设置,请返回 0
    }

    @Override
    public void initData(@Nullable Bundle savedInstanceState) {
        initCb();
        initUserInfor();
        initVersion();
        OneShotPreDrawListener.add(mActivityLogin, () -> mActivityLogin.post(() ->
                ArmsUtils.obtainAppComponentFromContext(getApplication()).executorService()
                        .execute(OpenCvUtils::ensureLoaded)));
        mUsename.setText("Scy001");
        mPassword.setText("Scy@12346");
    }


    @SuppressLint("SetTextI18n")
    private void initVersion() {
        LogUtils.d(mVersion);
        mVersion.setText("V" + BuildConfig.VERSION_NAME);
    }

    private void initCb() {
        mCb.setChecked(Constants.ISREMBERUSERNAME);
        mCb.setOnCheckedChangeListener(new CompoundButton.OnCheckedChangeListener() {
            @Override
            public void onCheckedChanged(CompoundButton buttonView, boolean isChecked) {
                //SPUtils.put(getActivity(), Constants.KEY_REMBERUSERNAME, isChecked);
            }
        });
    }

    private void initUserInfor() {
        if (Constants.ISREMBERUSERNAME) {
            setPlatformUser();
        }
    }

    private void setUser() {
        String userJson = (String) SPUtils.get(getActivity(), Constants.KEY_USERINFOR_JSON, mGson.toJson(new User()));
        if (StringUtils.isEmpty(userJson)) {
            return;
        }
        User user = mGson.fromJson(userJson, User.class);
        mUsename.setText(user.getUsername());
        mPassword.setText(user.getPassword());
    }

    private void setPlatformUser() {
        String userJson = (String) SPUtils.get(getActivity(), Constants.KEY_USERINFOR_JSON, mGson.toJson(new User()));
        LogUtils.d(userJson);
        if (StringUtils.isEmpty(userJson)) {
            return;
        }
        ObjUserData user = mGson.fromJson(userJson, ObjUserData.class);
        if (user != null) {
            mUsename.setText(user.getUser().getUser_name());
            mPassword.setText(user.getUser().getPassword());
        }
    }

    /**
     * 2  * 获取版本号
     * 3  * @return 当前应用的版本号
     * 4
     */
    public String getVersion() {
        try {
            PackageManager manager = this.getPackageManager();
            PackageInfo info = manager.getPackageInfo(this.getPackageName(), 0);
            String version = info.versionName;
            return version;
        } catch (Exception e) {
            e.printStackTrace();
            return "";
        }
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
        // killMyself();
    }

    @Override
    public void killMyself() {
        finish();
    }

    @Override
    public Activity getActivity() {
        return this;
    }


    @Override
    public void loginSuccess(String s, User user) {
        SPUtils.put(this, Constants.KEY_REMBERUSERNAME, Constants.ISREMBERUSERNAME);
        if (Constants.ISREMBERUSERNAME) {
            SPUtils.put(getActivity(), Constants.KEY_USERINFOR_JSON, mGson.toJson(user));
        }
        Constants.NOWUSER = user;
        launchActivity(new Intent(getActivity(), HomeActivity.class));
        killMyself();
    }


    @Override
    public void loginFail(String s) {
        ArmsUtils.snackbarText(s);
    }


    @OnClick({R.id.cb, R.id.login, R.id.callours, R.id.online_register, R.id.offline})
    public void onClick(View view) {
        switch (view.getId()) {
            case R.id.cb:
                /*if (Constants.ISREMBERUSERNAME) {
                    Constants.ISREMBERUSERNAME = false;
                } else {
                    Constants.ISREMBERUSERNAME = true;
                }*/
                break;
            case R.id.login:
                login();
                break;
            case R.id.callours:
                launchActivity(new Intent(getActivity(), CallUsActivity.class));
                break;
            case R.id.online_register:
                //launchActivity(new Intent(getActivity(), RegisterOnLineActivity.class));
                break;

            case R.id.offline:
                Constants.IS_OFFLINE_MODE = true;
                launchActivity(new Intent(getActivity(), HomeActivity.class));
                killMyself();
                break;
        }
    }


    @Override
    public void onBackPressed() {
        ArmsUtils.exitApp();
        super.onBackPressed();
    }


    private void login() {
        String username = mUsename.getText().toString();
        String password = mPassword.getText().toString();
        if (username.isEmpty()) {
            ArmsUtils.snackbarText(this.getString(R.string.login_toast_nousername));
        } else if (password.isEmpty()) {
            ArmsUtils.snackbarText(this.getString(R.string.login_toast_nopassword));
        } else {
            //mPresenter.login(username, password);
            mPresenter.login_platform(username, password, mCb.isChecked());
        }
    }
}