package com.dy.colony.app.utils;

import android.os.Handler;
import android.os.Looper;

import com.apkfuns.logutils.LogUtils;
import com.dy.colony.android_serialport_api.SerialHelper;

/** 胶体金摄像头背景灯开关及响应状态。 */
public final class CameraBackgroundLightController {
    private static final long ACK_TIMEOUT_MS = 1500L;
    private static Handler handler;
    private static volatile boolean waitingAck;
    private static int requestId;
    private static boolean pendingEnabled;
    private static Runnable timeoutRunnable;

    private CameraBackgroundLightController() {
    }

    public static byte[] buildPacket(boolean enabled) {
        byte data = (byte) (enabled ? 0x01 : 0x00);
        byte[] body = new byte[]{0x14, 0x01, 0x00, data};
        return new byte[]{0x7E, body[0], body[1], body[2], body[3],
                (byte) CRC8Util.FindCRC(body), (byte) 0xAA};
    }

    /** 串口读线程用：等待摄像头背景灯应答时，即使未在检测中也要读串口。 */
    public static boolean isWaitingAck() {
        return waitingAck;
    }

    public static void bindSerial(SerialHelper serialHelper) {
        if (serialHelper == null) {
            return;
        }
        serialHelper.setOnCameraLightResponseListener((buffer, size) -> onResponse(buffer, size));
    }

    public static synchronized void setEnabled(SerialHelper serialHelper, boolean enabled) {
        if (serialHelper == null) {
            LogUtils.d("摄像头背景灯请求未发送：串口未就绪");
            return;
        }

        cancelTimeout();
        int currentRequestId = ++requestId;
        pendingEnabled = enabled;
        waitingAck = true;
        byte[] packet = buildPacket(enabled);
        LogUtils.d("摄像头背景灯请求#" + currentRequestId + " "
                + (enabled ? "打开" : "关闭") + ": " + ByteUtils.byte2HexStr2(packet));
        try {
            serialHelper.send(packet);
        } catch (Exception e) {
            waitingAck = false;
            LogUtils.d("摄像头背景灯请求下发失败: " + e.getMessage());
            return;
        }

        timeoutRunnable = () -> {
            synchronized (CameraBackgroundLightController.class) {
                if (requestId == currentRequestId && waitingAck) {
                    waitingAck = false;
                    timeoutRunnable = null;
                    LogUtils.d("摄像头背景灯请求#" + currentRequestId + " "
                            + (enabled ? "打开" : "关闭") + "未收到0x15响应");
                }
            }
        };
        getHandler().postDelayed(timeoutRunnable, ACK_TIMEOUT_MS);
    }

    private static synchronized void onResponse(byte[] buffer, int size) {
        if (size < 6 || (buffer[0] & 0xFF) != 0x7E
                || (buffer[1] & 0xFF) != 0x15
                || buffer[2] != 0 || buffer[3] != 0
                || (buffer[size - 1] & 0xFF) != 0xAA) {
            LogUtils.d("摄像头背景灯收到无效0x15响应");
            return;
        }
        byte expectedCrc = (byte) CRC8Util.FindCRC(new byte[]{0x15, 0x00, 0x00});
        if (buffer[size - 2] != expectedCrc) {
            LogUtils.d("摄像头背景灯请求#" + requestId + " "
                    + (pendingEnabled ? "打开" : "关闭") + "响应CRC错误，"
                    + "actual=0x" + String.format("%02X", buffer[size - 2] & 0xFF)
                    + " expected=0x" + String.format("%02X", expectedCrc & 0xFF));
            return;
        }
        if (!waitingAck) {
            LogUtils.d("摄像头背景灯收到0x15响应，但当前没有等待中的请求");
            return;
        }
        cancelTimeout();
        waitingAck = false;
        LogUtils.d("摄像头背景灯请求#" + requestId + " "
                + (pendingEnabled ? "打开" : "关闭") + "收到合法0x15响应");
    }

    private static void cancelTimeout() {
        if (timeoutRunnable != null) {
            getHandler().removeCallbacks(timeoutRunnable);
            timeoutRunnable = null;
        }
    }

    private static synchronized Handler getHandler() {
        if (handler == null) {
            handler = new Handler(Looper.getMainLooper());
        }
        return handler;
    }
}
