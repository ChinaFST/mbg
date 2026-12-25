package com.dy.colony.mvp.ui.activity;

import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.View;
import android.widget.RadioButton;
import android.widget.RadioGroup;
import android.widget.SeekBar;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.dy.colony.R;
import com.dy.colony.app.utils.HandleLightController;
import com.dy.colony.mvp.ui.widget.ColorWheelView;
import com.jess.arms.base.BaseActivity;
import com.jess.arms.di.component.AppComponent;

import butterknife.BindView;

/**
 * 手柄灯效：色盘直接取 RGB 像素；亮度按 RGB 通道比例缩放，全程不用 HSV 出颜色。
 */
public class HandleLightSettingActivity extends BaseActivity {

    private static final long LIVE_DEBOUNCE_MS = 120L;

    @BindView(R.id.rg_light_state)
    RadioGroup mRgLightState;
    @BindView(R.id.rb_ok)
    RadioButton mRbOk;
    @BindView(R.id.rb_keyi)
    RadioButton mRbKeyi;
    @BindView(R.id.rb_ng)
    RadioButton mRbNg;
    @BindView(R.id.rb_error)
    RadioButton mRbError;
    @BindView(R.id.view_color_preview)
    View mColorPreview;
    @BindView(R.id.color_wheel)
    ColorWheelView mColorWheel;
    @BindView(R.id.seek_brightness)
    SeekBar mSeekBrightness;
    @BindView(R.id.seek_r)
    SeekBar mSeekR;
    @BindView(R.id.seek_g)
    SeekBar mSeekG;
    @BindView(R.id.seek_b)
    SeekBar mSeekB;
    @BindView(R.id.tv_r)
    TextView mTvR;
    @BindView(R.id.tv_g)
    TextView mTvG;
    @BindView(R.id.tv_b)
    TextView mTvB;
    @BindView(R.id.tv_light_status)
    TextView mTvStatus;

    private final Handler mHandler = new Handler(Looper.getMainLooper());
    private final Runnable mLiveSendRunnable = this::sendLivePreview;

    private HandleLightController.LightState mCurrentState = HandleLightController.LightState.OK;
    private boolean mUpdatingUi;
    private int mCurrentColor = HandleLightController.DEFAULT_OK;
    /** 满亮度基准色（色盘取色或 RGB 拉满时的颜色），亮度滑条只缩放它的 RGB */
    private int mBaseColor = HandleLightController.DEFAULT_OK;
    private int mLastSentColor = Integer.MIN_VALUE;
    private final HandleLightController.Callback mPreviewCallback = new HandleLightController.Callback() {
        @Override
        public void onSuccess() {
            if (isCurrentPreview()) mTvStatus.setText(R.string.handle_light_preview_ok);
        }

        @Override
        public void onFail(HandleLightController.LightError error) {
            if (isCurrentPreview()) {
                mTvStatus.setText(getString(R.string.handle_light_preview_fail, getString(error.messageRes)));
            }
        }
    };

    private boolean isCurrentPreview() {
        return !isFinishing() && !isDestroyed() && mCurrentColor == mLastSentColor;
    }

    @Override
    public void setupActivityComponent(@NonNull AppComponent appComponent) {
        // 无 Presenter
    }

    @Override
    public int initView(@Nullable Bundle savedInstanceState) {
        return R.layout.activity_handle_light_setting;
    }

    @Override
    public void initData(@Nullable Bundle savedInstanceState) {
        mRbOk.setChecked(true);
        bindListeners();
        loadStateColor(HandleLightController.LightState.OK);
    }

    private void bindListeners() {
        mRgLightState.setOnCheckedChangeListener((group, checkedId) -> {
            if (checkedId == R.id.rb_ok) {
                mCurrentState = HandleLightController.LightState.OK;
            } else if (checkedId == R.id.rb_keyi) {
                mCurrentState = HandleLightController.LightState.KEYI;
            } else if (checkedId == R.id.rb_ng) {
                mCurrentState = HandleLightController.LightState.NG;
            } else if (checkedId == R.id.rb_error) {
                mCurrentState = HandleLightController.LightState.ERROR;
            }
            loadStateColor(mCurrentState);
        });

        mColorWheel.setOnColorChangedListener((color, fromUser) -> {
            if (!fromUser || mUpdatingUi) {
                return;
            }
            // 色盘给出的就是位图像素 RGB，直接作为满亮度基准
            mBaseColor = color | 0xFF000000;
            mUpdatingUi = true;
            mSeekBrightness.setProgress(255);
            mUpdatingUi = false;
            setCurrentColor(mBaseColor, false, true, true);
        });

        SeekBar.OnSeekBarChangeListener rgbListener = new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                if (!fromUser || mUpdatingUi) {
                    return;
                }
                int color = Color.rgb(mSeekR.getProgress(), mSeekG.getProgress(), mSeekB.getProgress());
                mBaseColor = toFullBrightnessRgb(color);
                mUpdatingUi = true;
                mSeekBrightness.setProgress(brightnessOf(color));
                mUpdatingUi = false;
                setCurrentColor(color, true, false, true);
            }

            @Override
            public void onStartTrackingTouch(SeekBar seekBar) {
            }

            @Override
            public void onStopTrackingTouch(SeekBar seekBar) {
                flushLivePreview();
            }
        };
        mSeekR.setOnSeekBarChangeListener(rgbListener);
        mSeekG.setOnSeekBarChangeListener(rgbListener);
        mSeekB.setOnSeekBarChangeListener(rgbListener);

        mSeekBrightness.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                if (!fromUser || mUpdatingUi) {
                    return;
                }
                setCurrentColor(scaleRgb(mBaseColor, progress / 255f), true, true, true);
            }

            @Override
            public void onStartTrackingTouch(SeekBar seekBar) {
            }

            @Override
            public void onStopTrackingTouch(SeekBar seekBar) {
                flushLivePreview();
            }
        });
    }

    private void loadStateColor(HandleLightController.LightState state) {
        int color = HandleLightController.getColor(this, state);
        mBaseColor = toFullBrightnessRgb(color);
        applyColorToUi(color, true, true);
        mUpdatingUi = true;
        mSeekBrightness.setProgress(brightnessOf(color));
        mUpdatingUi = false;
        scheduleLivePreview();
        mTvStatus.setText("");
    }

    private void setCurrentColor(int color, boolean syncWheel, boolean syncRgb, boolean livePreview) {
        applyColorToUi(color, syncWheel, syncRgb);
        HandleLightController.saveColor(this, mCurrentState, mCurrentColor);
        if (livePreview) {
            scheduleLivePreview();
        }
    }

    private void applyColorToUi(int color, boolean syncWheel, boolean syncRgb) {
        mUpdatingUi = true;
        mCurrentColor = color | 0xFF000000;
        updatePreview(mCurrentColor);

        if (syncWheel) {
            mColorWheel.setColor(mCurrentColor, false);
        }
        if (syncRgb) {
            int r = Color.red(mCurrentColor);
            int g = Color.green(mCurrentColor);
            int b = Color.blue(mCurrentColor);
            mSeekR.setProgress(r);
            mSeekG.setProgress(g);
            mSeekB.setProgress(b);
            mTvR.setText("R: " + r);
            mTvG.setText("G: " + g);
            mTvB.setText("B: " + b);
        } else {
            mTvR.setText("R: " + mSeekR.getProgress());
            mTvG.setText("G: " + mSeekG.getProgress());
            mTvB.setText("B: " + mSeekB.getProgress());
        }
        mUpdatingUi = false;
    }

    /** RGB 等比缩放亮度，不走 HSV。 */
    private static int scaleRgb(int base, float factor) {
        factor = Math.max(0f, Math.min(1f, factor));
        return Color.rgb(
                Math.round(Color.red(base) * factor),
                Math.round(Color.green(base) * factor),
                Math.round(Color.blue(base) * factor)
        );
    }

    /** 按最大通道拉满，得到亮度滑条的基准色。 */
    private static int toFullBrightnessRgb(int color) {
        int r = Color.red(color);
        int g = Color.green(color);
        int b = Color.blue(color);
        int max = Math.max(r, Math.max(g, b));
        if (max <= 0) {
            return Color.BLACK;
        }
        return Color.rgb(r * 255 / max, g * 255 / max, b * 255 / max);
    }

    private static int brightnessOf(int color) {
        return Math.max(Color.red(color), Math.max(Color.green(color), Color.blue(color)));
    }

    private void scheduleLivePreview() {
        mHandler.removeCallbacks(mLiveSendRunnable);
        mHandler.postDelayed(mLiveSendRunnable, LIVE_DEBOUNCE_MS);
    }

    private void flushLivePreview() {
        mHandler.removeCallbacks(mLiveSendRunnable);
        sendLivePreview();
    }

    private void sendLivePreview() {
        if (isFinishing() || isDestroyed()) return;
        if (mCurrentColor == mLastSentColor && HandleLightController.isWaitingAck()) {
            return;
        }
        mLastSentColor = mCurrentColor;
        HandleLightController.sendColor(mCurrentColor, mPreviewCallback);
    }

    private void updatePreview(int color) {
        GradientDrawable drawable = new GradientDrawable();
        drawable.setShape(GradientDrawable.OVAL);
        drawable.setColor(color);
        drawable.setStroke(dp(2), Color.WHITE);
        mColorPreview.setBackground(drawable);
    }

    private int dp(int v) {
        return Math.round(v * getResources().getDisplayMetrics().density);
    }

    @Override
    protected void onDestroy() {
        mHandler.removeCallbacks(mLiveSendRunnable);
        HandleLightController.saveColor(this, mCurrentState, mCurrentColor);
        HandleLightController.cancelPending(mPreviewCallback);
        if (!isChangingConfigurations()) HandleLightController.turnOff();
        super.onDestroy();
    }
}
