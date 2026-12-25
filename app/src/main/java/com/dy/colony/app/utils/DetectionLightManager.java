package com.dy.colony.app.utils;

import android.os.Handler;
import android.os.Looper;
import android.util.Log;

import androidx.annotation.Nullable;

import com.dy.colony.app.utils.HandleLightController.LightState;
import com.dy.colony.greendao.beans.Detection_Record_FGGD_NC;
import com.dy.colony.mvp.model.entity.base.GalleryBean;

import java.util.Collection;
import java.util.HashMap;
import java.util.Map;

import static com.dy.colony.app.utils.HandleLightController.TAG;

/** 每个模块只保留本轮的通道号、任务号和判定，不持有页面或检测记录。 */
public final class DetectionLightManager {
    private static final long RESULT_LIGHT_DURATION_MS = 5000L;

    public static final DetectionLightManager JTJ = new DetectionLightManager("胶体金");
    public static final DetectionLightManager FGGD = new DetectionLightManager("分光");

    private final String module;
    private final Map<Integer, Long> running = new HashMap<>();
    private final Map<Integer, LightState> results = new HashMap<>();
    @Nullable private Handler handler;
    private long sequence;
    private long resultRevision;
    @Nullable private Runnable resultTimeout;
    private int round;
    private boolean active;

    private DetectionLightManager(String module) {
        this.module = module;
    }

    public synchronized void onEnter() {
        active = true;
    }

    public synchronized long onStart(int channel) {
        if (!active) return 0;
        if (running.isEmpty()) {
            round++;
            results.clear();
            cancelResultTimeout();
            HandleLightController.turnOff();
        } else {
            results.remove(channel);
        }
        long task = ++sequence;
        running.put(channel, task);
        Log.d(TAG, module + " 通道" + channel + " 开始 轮次=" + round + " 任务=" + task);
        return task;
    }

    /** 分光倒计时结束时先取任务号，防止计算期间取消、重测后旧结果重新点灯。 */
    public synchronized long currentTask(int channel) {
        Long task = running.get(channel);
        return task == null ? 0 : task;
    }

    public synchronized void onResult(long task, GalleryBean record, boolean failed) {
        int channel = record.getGalleryNum();
        if (task == 0 || task != currentTask(channel)) return;
        running.remove(channel);
        try {
            LightState state = failed ? LightState.ERROR : null;
            if (!failed && record instanceof Detection_Record_FGGD_NC) {
                state = mapDecision(((Detection_Record_FGGD_NC) record).getDecisionoutcome());
            }
            Log.d(TAG, module + " 通道" + channel + " 完成 任务=" + task
                    + " 判定=" + (state == null ? "不参与灯效" : state));
            if (state != null) results.put(channel, state);
        } catch (RuntimeException e) {
            Log.e(TAG, module + " 通道" + channel + " 结果灯效处理失败 任务=" + task, e);
        }
        update();
    }

    public synchronized void onCancel(int channel) {
        if (running.remove(channel) == null) return;
        Log.d(TAG, module + " 通道" + channel + " 取消");
        update();
    }

    public synchronized void onClear(int channel) {
        boolean wasRunning = running.remove(channel) != null;
        if (results.remove(channel) != null || wasRunning) {
            Log.d(TAG, module + " 通道" + channel + " 清除");
            update();
        }
    }

    public synchronized void onExit() {
        active = false;
        running.clear();
        results.clear();
        cancelResultTimeout();
        Log.d(TAG, module + " 退出");
        update();
    }

    private void update() {
        // 共用一盏灯，等本轮所有样品结束后一次显示最高优先级的判定。
        if (!running.isEmpty()) {
            Log.d(TAG, module + " 等待通道=" + running.keySet() + " 轮次=" + round);
            return;
        }
        LightState target = highestPriority(results.values());
        if (results.size() > 1) Log.d(TAG, module + " 各通道=" + results + " 优先显示=" + target);
        if (target == null) {
            cancelResultTimeout();
            HandleLightController.showDetection(null);
            return;
        }
        showResultTemporarily(target);
    }

    private void showResultTemporarily(LightState target) {
        cancelResultTimeout();
        HandleLightController.showDetection(target);
        long revision = resultRevision;
        if (handler == null) handler = new Handler(Looper.getMainLooper());
        resultTimeout = () -> {
            synchronized (DetectionLightManager.this) {
                if (revision != resultRevision || !active || !running.isEmpty()) return;
                resultTimeout = null;
                results.clear();
                Log.d(TAG, module + " 结果灯超时熄灭");
                HandleLightController.turnOff();
            }
        };
        handler.postDelayed(resultTimeout, RESULT_LIGHT_DURATION_MS);
    }

    private void cancelResultTimeout() {
        resultRevision++;
        if (resultTimeout != null && handler != null) {
            handler.removeCallbacks(resultTimeout);
        }
        resultTimeout = null;
    }

    @Nullable
    static LightState highestPriority(Collection<LightState> states) {
        if (states.contains(LightState.NG)) return LightState.NG;
        if (states.contains(LightState.ERROR)) return LightState.ERROR;
        if (states.contains(LightState.KEYI)) return LightState.KEYI;
        return states.contains(LightState.OK) ? LightState.OK : null;
    }

    /** 仅识别明确判定。无判定、参考国标、米质分类等均不参与亮灯。 */
    @Nullable
    static LightState mapDecision(String decision) {
        String value = decision == null ? "" : decision.trim();
        if ("不合格".equals(value) || "Fail".equalsIgnoreCase(value) || "NG".equalsIgnoreCase(value)) {
            return LightState.NG;
        }
        if ("合格".equals(value) || "Pass".equalsIgnoreCase(value)) return LightState.OK;
        if ("可疑".equals(value) || "Suspicious".equalsIgnoreCase(value)) return LightState.KEYI;
        if ("无效".equals(value) || "Invalid".equalsIgnoreCase(value)
                || "错误".equals(value) || "Error".equalsIgnoreCase(value)) return LightState.ERROR;
        return null;
    }
}
