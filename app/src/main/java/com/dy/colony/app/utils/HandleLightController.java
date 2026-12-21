package com.dy.colony.app.utils;

import android.content.Context;
import android.graphics.Color;
import android.os.Handler;
import android.os.Looper;

import androidx.annotation.Nullable;

import com.apkfuns.logutils.LogUtils;
import com.dy.colony.MyAppLocation;
import com.dy.colony.R;
import com.dy.colony.android_serialport_api.SerialHelper;
import com.dy.colony.greendao.beans.Detection_Record_FGGD_NC;
import com.jess.arms.utils.ArmsUtils;

/**
 * 手柄 RGB 灯板：配置读写、0x16 下发、0x17 应答超时与重试闭环。
 */
public final class HandleLightController {

    public static final String KEY_COLOR_OK = "handle_light_color_ok";
    public static final String KEY_COLOR_KEYI = "handle_light_color_keyi";
    public static final String KEY_COLOR_NG = "handle_light_color_ng";
    public static final String KEY_COLOR_ERROR = "handle_light_color_error";

    public static final int DEFAULT_OK = 0xFF00C853;
    public static final int DEFAULT_KEYI = 0xFFFFC107;
    public static final int DEFAULT_NG = 0xFFF44336;
    public static final int DEFAULT_ERROR = 0xFFFF9800;

    private static final long TIMEOUT_MS = 2000L;
    private static final int MAX_RETRY = 1;

    public enum LightState {
        OK, KEYI, NG, ERROR
    }

    public interface Callback {
        void onSuccess();

        void onFail(String reason);
    }

    private static final Handler sHandler = new Handler(Looper.getMainLooper());
    private static volatile boolean sWaiting;
    private static int sPendingColor;
    private static int sRetryLeft;
    @Nullable
    private static Callback sCallback;
    @Nullable
    private static Runnable sTimeoutRunnable;

    private HandleLightController() {
    }

    /** 串口读线程用：试亮/下发等待 0x17 时，即使未在检测中也要读串口 */
    public static boolean isWaitingAck() {
        return sWaiting;
    }

    public static void bindSerial(SerialHelper serialHelper) {
        if (serialHelper == null) {
            return;
        }
        serialHelper.setOnRgbLightResponseListener(new SerialHelper.OnRgbLightResponseListener() {
            @Override
            public void onDataReceive(byte[] buffer, int size) {
                if (!sWaiting) {
                    return;
                }
                if (size < 2 || (buffer[1] & 0xFF) != 0x17) {
                    return;
                }
                finishSuccess();
            }
        });
    }

    public static int getColor(Context context, LightState state) {
        Context ctx = context != null ? context : MyAppLocation.myAppLocation;
        switch (state) {
            case OK:
                return (Integer) SPUtils.get(ctx, KEY_COLOR_OK, DEFAULT_OK);
            case KEYI:
                return (Integer) SPUtils.get(ctx, KEY_COLOR_KEYI, DEFAULT_KEYI);
            case NG:
                return (Integer) SPUtils.get(ctx, KEY_COLOR_NG, DEFAULT_NG);
            case ERROR:
            default:
                return (Integer) SPUtils.get(ctx, KEY_COLOR_ERROR, DEFAULT_ERROR);
        }
    }

    public static void saveColor(Context context, LightState state, int color) {
        color = color | 0xFF000000;
        switch (state) {
            case OK:
                SPUtils.put(context, KEY_COLOR_OK, color);
                break;
            case KEYI:
                SPUtils.put(context, KEY_COLOR_KEYI, color);
                break;
            case NG:
                SPUtils.put(context, KEY_COLOR_NG, color);
                break;
            case ERROR:
                SPUtils.put(context, KEY_COLOR_ERROR, color);
                break;
        }
    }

    public static LightState mapDecision(@Nullable String decisionoutcome) {
        if (decisionoutcome == null) {
            return LightState.ERROR;
        }
        Context ctx = MyAppLocation.myAppLocation;
        String ok = ArmsUtils.getString(ctx, R.string.ok);
        String ng = ArmsUtils.getString(ctx, R.string.ng);
        String keyi = ArmsUtils.getString(ctx, R.string.keyi);
        String invalid = ArmsUtils.getString(ctx, R.string.txt_invalid);
        if (ok.equals(decisionoutcome)) {
            return LightState.OK;
        }
        if (ng.equals(decisionoutcome) || "NG".equalsIgnoreCase(decisionoutcome)) {
            return LightState.NG;
        }
        if (keyi.equals(decisionoutcome)) {
            return LightState.KEYI;
        }
        if (invalid.equals(decisionoutcome) || decisionoutcome.contains("无效")) {
            return LightState.ERROR;
        }
        return LightState.ERROR;
    }

    public static void applyByRecord(@Nullable Detection_Record_FGGD_NC nc) {
        if (nc == null) {
            // 卡识别异常等无记录场景：按错误灯效
            sendConfigured(LightState.ERROR, null);
            return;
        }
        if (nc.getState() == 3) {
            sendConfigured(LightState.ERROR, null);
            return;
        }
        sendConfigured(mapDecision(nc.getDecisionoutcome()), null);
    }

    public static void sendConfigured(LightState state, @Nullable Callback callback) {
        sendColor(getColor(MyAppLocation.myAppLocation, state), callback);
    }

    public static synchronized void sendColor(int color, @Nullable Callback callback) {
        cancelPendingLocked(false);
        sPendingColor = color | 0xFF000000;
        sRetryLeft = MAX_RETRY;
        sCallback = callback;
        doSendLocked();
    }

    public static synchronized void cancelPending() {
        cancelPendingLocked(true);
    }

    private static void doSendLocked() {
        if (MyAppLocation.myAppLocation == null
                || MyAppLocation.myAppLocation.mSerialDataService == null
                || MyAppLocation.myAppLocation.mSerialDataService.mData_SerialControl == null) {
            finishFailLocked("串口未就绪");
            return;
        }
        byte[] packet = buildSetRgbPacket(sPendingColor);
        LogUtils.d("手柄灯下发: " + ByteUtils.byte2HexStr2(packet));
        try {
            MyAppLocation.myAppLocation.mSerialDataService.mData_SerialControl.send(packet);
        } catch (Exception e) {
            finishFailLocked("下发失败");
            return;
        }
        sWaiting = true;
        sTimeoutRunnable = new Runnable() {
            @Override
            public void run() {
                onTimeout();
            }
        };
        sHandler.postDelayed(sTimeoutRunnable, TIMEOUT_MS);
    }

    private static synchronized void onTimeout() {
        if (!sWaiting) {
            return;
        }
        if (sRetryLeft > 0) {
            sRetryLeft--;
            LogUtils.d("手柄灯应答超时，重试剩余=" + sRetryLeft);
            if (sTimeoutRunnable != null) {
                sHandler.removeCallbacks(sTimeoutRunnable);
            }
            sWaiting = false;
            doSendLocked();
            return;
        }
        finishFailLocked("灯板无应答");
    }

    private static synchronized void finishSuccess() {
        if (!sWaiting) {
            return;
        }
        cancelTimeoutOnly();
        sWaiting = false;
        Callback cb = sCallback;
        sCallback = null;
        if (cb != null) {
            sHandler.post(cb::onSuccess);
        }
    }

    private static synchronized void finishFailLocked(String reason) {
        cancelTimeoutOnly();
        sWaiting = false;
        Callback cb = sCallback;
        sCallback = null;
        LogUtils.d("手柄灯失败: " + reason);
        if (cb != null) {
            sHandler.post(() -> cb.onFail(reason));
        }
    }

    private static void cancelPendingLocked(boolean notifyFail) {
        cancelTimeoutOnly();
        boolean wasWaiting = sWaiting;
        sWaiting = false;
        Callback cb = sCallback;
        sCallback = null;
        if (notifyFail && wasWaiting && cb != null) {
            sHandler.post(() -> cb.onFail("已取消"));
        }
    }

    private static void cancelTimeoutOnly() {
        if (sTimeoutRunnable != null) {
            sHandler.removeCallbacks(sTimeoutRunnable);
            sTimeoutRunnable = null;
        }
    }

    /**
     * 7E 16 03 00 R G B CRC AA
     */
    public static byte[] buildSetRgbPacket(int color) {
        int r = Color.red(color);
        int g = Color.green(color);
        int b = Color.blue(color);
        byte[] body = new byte[]{
                0x16,
                0x03, 0x00,
                (byte) r, (byte) g, (byte) b
        };
        byte crc = (byte) CRC8Util.FindCRC(body);
        return new byte[]{
                0x7E,
                0x16,
                0x03, 0x00,
                (byte) r, (byte) g, (byte) b,
                crc,
                (byte) 0xAA
        };
    }
}
