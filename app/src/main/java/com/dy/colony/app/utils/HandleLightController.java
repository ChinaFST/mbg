package com.dy.colony.app.utils;

import android.content.Context;
import android.graphics.Color;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.util.Log;

import androidx.annotation.Nullable;
import androidx.annotation.StringRes;

import com.dy.colony.BuildConfig;
import com.dy.colony.MyAppLocation;
import com.dy.colony.R;
import com.dy.colony.android_serialport_api.SerialHelper;
import com.jess.arms.utils.ArmsUtils;

import java.util.Arrays;
import java.util.concurrent.atomic.AtomicLong;

/**
 * 手柄 RGB 灯板：配置读写、0x16 下发、0x17 应答超时与重试闭环。
 */
public final class HandleLightController {
    static final String TAG = "DetectionLight";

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
    private static final long POLL_MS = 1000L;
    private static final long SPECTRAL_WINDOW_MS = 300L;
    private static final long RGB_WINDOW_MS = 100L;
    private static volatile long sLastSpectralRequest;

    public enum LightState {
        OK, KEYI, NG, ERROR
    }

    public enum LightError {
        SERIAL_NOT_READY(R.string.handle_light_serial_not_ready),
        SEND_FAILED(R.string.handle_light_send_failed),
        INVALID_RESPONSE(R.string.handle_light_invalid_response),
        TIMEOUT(R.string.handle_light_timeout),
        CANCELLED(R.string.handle_light_cancelled);

        @StringRes public final int messageRes;

        LightError(@StringRes int messageRes) {
            this.messageRes = messageRes;
        }
    }

    public interface Callback {
        void onSuccess();

        void onFail(LightError error);
    }

    private static final Handler sHandler = new Handler(Looper.getMainLooper());
    private static final AtomicLong sRevision = new AtomicLong();
    private static volatile boolean sWaiting;
    private static long sPendingRevision;
    @Nullable
    private static Integer sConfirmedColor;
    private static int sPendingColor;
    private static boolean sInvalidResponse;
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

    public static synchronized void bindSerial(SerialHelper serialHelper) {
        if (serialHelper == null) {
            return;
        }
        sConfirmedColor = null;
        serialHelper.setOnRgbLightResponseListener(HandleLightController::onResponse);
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

    /** 只记录时间，不让每秒一次的分光请求等待灯板。 */
    public static void onSpectralRequest() {
        sLastSpectralRequest = SystemClock.uptimeMillis();
    }

    /** 异步熄灯，保留各判定的颜色配置。 */
    public static void turnOff() {
        showDetection(null);
    }

    /** null 表示熄灯。只在已有工作线程上读取配置及写串口，检测线程无需等待。 */
    static void showDetection(@Nullable LightState state) {
        long revision = sRevision.incrementAndGet();
        execute(() -> {
            if (revision != sRevision.get()) return;
            int color = state == null ? Color.BLACK : getColor(MyAppLocation.myAppLocation, state);
            sendDetection(revision, color, state);
        });
    }

    private static synchronized void sendDetection(long revision, int color, @Nullable LightState state) {
        if (revision != sRevision.get()) return;
        if (sWaiting && sPendingColor == color && sCallback == null) {
            sPendingRevision = revision;
            return;
        }
        if (!sWaiting && sConfirmedColor != null && sConfirmedColor == color) return;
        Log.d(TAG, "目标=" + (state == null ? "熄灯" : state)
                + String.format(" RGB=#%06X", color & 0xFFFFFF));
        startLocked(color, null, revision);
    }

    private static long sendDelay() {
        // 胶体金退出时先让背景灯完成关灯应答或超时。
        if (CameraBackgroundLightController.isWaitingAck()) return RGB_WINDOW_MS;
        // 共用 9600 波特串口。为最长 198 字节分光帧及读线程的 50ms 等待留出时间。
        long elapsed = SystemClock.uptimeMillis() - sLastSpectralRequest;
        if (elapsed < SPECTRAL_WINDOW_MS) return SPECTRAL_WINDOW_MS - elapsed;
        if (elapsed >= POLL_MS - RGB_WINDOW_MS && elapsed < POLL_MS) {
            return POLL_MS + SPECTRAL_WINDOW_MS - elapsed;
        }
        return 0;
    }

    private static void execute(Runnable action) {
        try {
            ArmsUtils.obtainAppComponentFromContext(MyAppLocation.myAppLocation).executorService().execute(() -> {
                try {
                    long delay = sendDelay();
                    if (delay > 0) sHandler.postDelayed(() -> execute(action), delay);
                    else action.run();
                } catch (RuntimeException e) {
                    Log.e(TAG, "处理灯效失败", e);
                }
            });
        } catch (RuntimeException e) {
            Log.e(TAG, "提交灯效失败", e);
        }
    }

    public static synchronized void sendColor(int color, @Nullable Callback callback) {
        startLocked(color, callback, sRevision.incrementAndGet());
    }

    private static void startLocked(int color, @Nullable Callback callback, long revision) {
        cancelTimeoutOnly();
        sConfirmedColor = null;
        sInvalidResponse = false;
        sPendingRevision = revision;
        sPendingColor = color | 0xFF000000;
        sRetryLeft = MAX_RETRY;
        sCallback = callback;
        doSendLocked();
    }

    public static synchronized void cancelPending(Callback owner) {
        if (owner != null && owner == sCallback) finishLocked(LightError.CANCELLED);
    }

    private static void doSendLocked() {
        try {
            SerialHelper serial = MyAppLocation.myAppLocation.mSerialDataService == null
                    ? null : MyAppLocation.myAppLocation.mSerialDataService.mData_SerialControl;
            if (serial == null || !serial.isOpen()) {
                finishLocked(LightError.SERIAL_NOT_READY);
                return;
            }
            byte[] packet = buildSetRgbPacket(sPendingColor);
            Log.d(TAG, "TX " + ByteUtils.byte2HexStr2(packet));
            sWaiting = true;
            sTimeoutRunnable = new Runnable() {
                @Override
                public void run() {
                    execute(() -> onTimeout(this));
                }
            };
            sHandler.postDelayed(sTimeoutRunnable, TIMEOUT_MS);
            serial.send(packet);
        } catch (RuntimeException e) {
            Log.e(TAG, "手柄灯下发异常", e);
            finishLocked(LightError.SEND_FAILED);
        }
    }

    private static synchronized void onTimeout(Runnable timeout) {
        if (!sWaiting || sTimeoutRunnable != timeout) return;
        if (sPendingRevision != sRevision.get()) {
            finishLocked(LightError.CANCELLED);
            return;
        }
        if (sRetryLeft > 0) {
            sRetryLeft--;
            Log.d(TAG, "应答超时，重试剩余=" + sRetryLeft);
            doSendLocked();
            return;
        }
        finishLocked(sInvalidResponse ? LightError.INVALID_RESPONSE : LightError.TIMEOUT);
    }

    /** 0x17 回显 RGB，不能用旧颜色的应答确认新指令。 */
    private static synchronized void onResponse(byte[] buffer, int size) {
        if (!sWaiting) return;
        if (BuildConfig.DEBUG) {
            Log.d(TAG, "RX 0x17 size=" + size + " "
                    + ByteUtils.byte2HexStr2(Arrays.copyOf(buffer, Math.min(size, 9))));
        }
        if (size < 9 || buffer[0] != 0x7E || buffer[1] != 0x17 || buffer[2] != 3 || buffer[3] != 0
                || buffer[8] != (byte) 0xAA) {
            sInvalidResponse = true;
            Log.w(TAG, "0x17 帧格式异常，长度=" + size);
            return;
        }
        // A0 文档使用 CRC8，US880P 实测 0x17 应答使用 CMD + LEN + RGB 累加和的低 8 位。
        byte[] body = Arrays.copyOfRange(buffer, 1, 7);
        int check = buffer[7] & 0xFF;
        int crc = CRC8Util.FindCRC(body);
        int sum = CRC8Util.byteCheckSum(body) & 0xFF;
        if (check != crc && check != sum) {
            sInvalidResponse = true;
            Log.w(TAG, String.format("0x17 校验异常 实际=%02X CRC8=%02X SUM8=%02X", check, crc, sum));
            return;
        }
        int color = Color.rgb(buffer[4] & 255, buffer[5] & 255, buffer[6] & 255);
        if (color != sPendingColor) {
            Log.w(TAG, String.format("忽略旧应答 目标=#%06X 返回=#%06X",
                    sPendingColor & 0xFFFFFF, color & 0xFFFFFF));
            return;
        }
        sConfirmedColor = sPendingColor;
        Log.d(TAG, "收到灯板应答 0x17 " + (check == crc ? "CRC8" : "SUM8"));
        finishLocked(null);
    }

    private static void finishLocked(@Nullable LightError error) {
        cancelTimeoutOnly();
        sWaiting = false;
        long revision = sPendingRevision;
        Callback cb = sCallback;
        sCallback = null;
        if (error == LightError.CANCELLED) return;
        if (error != null) Log.w(TAG, "手柄灯失败 " + error);
        if (cb == null) return;
        sHandler.post(() -> {
            if (revision != sRevision.get()) return;
            if (error == null) cb.onSuccess();
            else cb.onFail(error);
        });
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
