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
import android.content.Context;
import android.os.Build;
import android.os.Bundle;
import android.view.View;
import android.view.ViewTreeObserver;
import android.view.Window;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.Toolbar;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.core.view.WindowInsetsControllerCompat;

import com.dy.colony.R;
import com.dy.colony.mvp.ui.activity.HomeActivity;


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
        WindowCompat.setDecorFitsSystemWindows(activity.getWindow(), false);
        updateSystemNavigationBarVisibility(activity);
    }

    @Override
    public void onActivityStarted(Activity activity) {
        View decorView = activity.getWindow().getDecorView();
        if (decorView.getTag(R.id.window_focus_listener) == null) {
            //由于加强框架的兼容性,故将 setContentView 放到 onActivityCreated 之后,onActivityStarted 之前执行
            //而 findViewById 必须在 Activity setContentView() 后才有效,所以将以下代码从之前的 onActivityCreated 中移动到 onActivityStarted 中执行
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

            View toolbarly = activity.findViewById(R.id.toolbarly);
            if (toolbarly != null) {
                int statusBarHeight = getStatusBarHeight(activity);
                if (statusBarHeight > 0) {
                    toolbarly.setPadding(
                            toolbarly.getPaddingLeft(),
                            statusBarHeight,
                            toolbarly.getPaddingRight(),
                            toolbarly.getPaddingBottom()
                    );
                }
            }

            decorView.setFocusable(true);
            decorView.setFocusableInTouchMode(true);
            // 弹窗/权限页返回后系统栏可能被拉回，窗口重新获焦时处理导航栏显隐
            ViewTreeObserver.OnWindowFocusChangeListener listener = hasFocus -> {
                if (hasFocus && !activity.isFinishing()) {
                    updateSystemNavigationBarVisibility(activity);
                }
            };
            decorView.setTag(R.id.window_focus_listener, listener);
            decorView.getViewTreeObserver().addOnWindowFocusChangeListener(listener);
        }
    }

    @Override
    public void onActivityResumed(Activity activity) {
    }

    public static int getStatusBarHeight(Context context) {
        if (context == null) return 0;
        int statusBarHeight = 0;
        int resourceId = context.getResources().getIdentifier("status_bar_height", "dimen", "android");
        if (resourceId > 0) {
            statusBarHeight = context.getResources().getDimensionPixelSize(resourceId);
        }
        return statusBarHeight;
    }

    /**
     * 根据 Activity 类型决定是否隐藏系统导航栏：
     * HomeActivity 保持显示导航栏方便用户按返回键退出或切换界面；
     * 其他 Activity 保持全局隐藏（返回/主页/多任务）。
     */
    private void updateSystemNavigationBarVisibility(Activity activity) {
        Window window = activity.getWindow();
        WindowInsetsControllerCompat controller =
                WindowCompat.getInsetsController(window, window.getDecorView());
        if (activity instanceof HomeActivity) {
            controller.show(WindowInsetsCompat.Type.navigationBars());
        } else {
            controller.setSystemBarsBehavior(
                    WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE);
            controller.hide(WindowInsetsCompat.Type.navigationBars());
        }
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
        View decorView = activity.getWindow().peekDecorView();
        if (decorView == null) return;
        ViewTreeObserver.OnWindowFocusChangeListener listener =
                (ViewTreeObserver.OnWindowFocusChangeListener) decorView.getTag(R.id.window_focus_listener);
        if (listener != null) {
            decorView.getViewTreeObserver().removeOnWindowFocusChangeListener(listener);
            decorView.setTag(R.id.window_focus_listener, null);
        }
    }

}
