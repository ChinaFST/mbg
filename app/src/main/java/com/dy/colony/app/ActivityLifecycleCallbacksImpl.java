/*
 * Copyright 2017 JessYan
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *      http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
package com.dy.colony.app;

import android.app.Activity;
import android.app.Application;
import android.os.Build;
import android.os.Bundle;
import android.view.View;
import android.view.Window;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.Toolbar;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.core.view.WindowInsetsControllerCompat;

import com.dy.colony.R;


//import timber.log.Timber;


/**
 * ================================================
 * 展示 {@link Application.ActivityLifecycleCallbacks} 的用法
 * <p>
 * Created by JessYan on 04/09/2017 17:14
 * <a href="mailto:jess.yan.effort@gmail.com">Contact me</a>
 * <a href="https://github.com/JessYanCoding">Follow me</a>
 * ================================================
 */
public class ActivityLifecycleCallbacksImpl implements Application.ActivityLifecycleCallbacks {


    @Override
    public void onActivityCreated(Activity activity, Bundle savedInstanceState) {
        /*if (activity instanceof FlashActivity){
            //隐藏状态栏标题栏
           // ArmsUtils.statuInScreen(activity);
           // hindtitleandbar(activity);
        }*/

        //强制横屏显示
        // activity.setRequestedOrientation(ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE);
        //Timber.i(activity + " - onActivityCreated");
       // LogUtils.d(activity.getLocalClassName() + "-onActivityCreated");
    }

    @Override
    public void onActivityStarted(Activity activity) {
       // LogUtils.d(activity.getLocalClassName() + "-onActivityStarted");
        // Timber.i(activity + " - onActivityStarted");
        if (!activity.getIntent().getBooleanExtra("isInitToolbar", false)) {
            //由于加强框架的兼容性,故将 setContentView 放到 onActivityCreated 之后,onActivityStarted 之前执行
            //而 findViewById 必须在 Activity setContentView() 后才有效,所以将以下代码从之前的 onActivityCreated 中移动到 onActivityStarted 中执行
            activity.getIntent().putExtra("isInitToolbar", true);
            //这里全局给Activity设置toolbar和title,你想象力有多丰富,这里就有多强大,以前放到BaseActivity的操作都可以放到这里
            if (activity.findViewById(R.id.toolbar) != null) {
                if (activity instanceof AppCompatActivity) {
                    ((AppCompatActivity) activity).setSupportActionBar((Toolbar) activity.findViewById(R.id.toolbar));
                    ((AppCompatActivity) activity).getSupportActionBar().setDisplayShowTitleEnabled(false);
                } else {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
                        activity.setActionBar((android.widget.Toolbar) activity.findViewById(R.id.toolbar));
                        activity.getActionBar().setDisplayShowTitleEnabled(false);
                    }
                }
            }
            
            if (activity.findViewById(R.id.toolbar_title) != null) {
                ((TextView) activity.findViewById(R.id.toolbar_title)).setText(activity.getTitle());
            }
            if (activity.findViewById(R.id.toolbar_back) != null) {
                activity.findViewById(R.id.toolbar_back).setOnClickListener(v -> {
                    activity.onBackPressed();
                });
            }

            View decorView = activity.getWindow().getDecorView();
            decorView.setFocusable(true);
            decorView.setFocusableInTouchMode(true);
            // 弹窗/权限页返回后系统栏可能被拉回，窗口重新获焦时再藏一次
            decorView.getViewTreeObserver().addOnWindowFocusChangeListener(hasFocus -> {
                if (hasFocus && !activity.isFinishing()) {
                    hideSystemNavigationBar(activity);
                }
            });
        }
    }

    @Override
    public void onActivityResumed(Activity activity) {
        //Timber.i(activity + " - onActivityResumed");
        //LogUtils.d(activity.getLocalClassName()+"-onActivityResumed");
        hideSystemNavigationBar(activity);
    }

    /**
     * 仪器场景：全局隐藏系统导航栏（返回/主页/多任务），避免与 App 底部栏重合。
     * 粘性模式：从边缘滑出可短暂出现，松手后自动再藏。
     * 永久禁用三键需设备管理员/厂商定制，普通 App 做不到。
     */
    private void hideSystemNavigationBar(Activity activity) {
        Window window = activity.getWindow();
        View decorView = window.getDecorView();
        WindowInsetsControllerCompat controller =
                WindowCompat.getInsetsController(window, decorView);
        if (controller != null) {
            controller.setSystemBarsBehavior(
                    WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE);
            controller.hide(WindowInsetsCompat.Type.navigationBars());
            return;
        }
        // 极低概率兜底（InsetsController 不可用时）
        //noinspection deprecation
        decorView.setSystemUiVisibility(
                View.SYSTEM_UI_FLAG_LAYOUT_STABLE
                        | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
                        | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                        | View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY);
    }

    @Override
    public void onActivityPaused(Activity activity) {
        //LogUtils.d(activity.getLocalClassName()+"-onActivityPaused");
        //Timber.i(activity + " - onActivityPaused");
    }

    @Override
    public void onActivityStopped(Activity activity) {
        //Timber.i(activity + " - onActivityStopped");
        //LogUtils.d(activity.getLocalClassName()+"-onActivityStopped");
    }

    @Override
    public void onActivitySaveInstanceState(Activity activity, Bundle outState) {
        //Timber.i(activity + " - onActivitySaveInstanceState");
        //LogUtils.d(activity.getLocalClassName()+"-onActivitySaveInstanceState");
    }

    @Override
    public void onActivityDestroyed(Activity activity) {
        //Timber.i(activity + " - onActivityDestroyed");
        //横竖屏切换或配置改变时, Activity 会被重新创建实例, 但 Bundle 中的基础数据会被保存下来,移除该数据是为了保证重新创建的实例可以正常工作
        //activity.getIntent().removeExtra("isInitToolbar");
        //LogUtils.d(activity.getLocalClassName()+"-onActivityDestroyed");
    }

}
