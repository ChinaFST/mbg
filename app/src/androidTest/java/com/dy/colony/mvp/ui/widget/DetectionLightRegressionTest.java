package com.dy.colony.mvp.ui.widget;

import android.app.Instrumentation;
import android.content.Context;
import android.content.res.Configuration;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.os.Build;
import android.os.SystemClock;
import android.view.KeyEvent;

import androidx.test.core.app.ActivityScenario;
import androidx.test.platform.app.InstrumentationRegistry;

import com.dy.colony.Constants;
import com.dy.colony.MyAppLocation;
import com.dy.colony.R;
import com.dy.colony.android_serialport_api.SerialControl;
import com.dy.colony.app.service.SerialDataService;
import com.dy.colony.app.utils.ByteUtils;
import com.dy.colony.app.utils.CRC8Util;
import com.dy.colony.app.utils.CameraBackgroundLightController;
import com.dy.colony.app.utils.DetectionLightManager;
import com.dy.colony.app.utils.HandleLightController;
import com.dy.colony.app.utils.HandleLightController.LightError;
import com.dy.colony.greendao.DBHelper;
import com.dy.colony.greendao.beans.Detection_Record_FGGD_NC;
import com.dy.colony.greendao.beans.FGGDTestItem;
import com.dy.colony.greendao.daos.Detection_Record_FGGD_NCDao;
import com.dy.colony.mvp.ui.activity.HandleLightSettingActivity;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;

import java.util.Arrays;
import java.util.Locale;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;

import static com.dy.colony.app.utils.HandleLightController.LightState.*;
import static org.junit.Assert.*;
import static org.junit.Assume.assumeTrue;

/** 仅在隔离模拟器上替换串口，使用应用实际的后台线程、颜色配置和应答处理。 */
public class DetectionLightRegressionTest {
    private final Instrumentation instrumentation = InstrumentationRegistry.getInstrumentation();
    private final MyAppLocation app = MyAppLocation.myAppLocation;
    private final FakeSerial serial = new FakeSerial();
    private SerialDataService service;
    private SerialControl original;
    private int originalNg;
    private static final int CUSTOM_NG = 0xFF053C71;

    private static class FakeSerial extends SerialControl {
        final LinkedBlockingQueue<byte[]> packets = new LinkedBlockingQueue<>();
        OnRgbLightResponseListener listener;
        OnCameraLightResponseListener cameraListener;
        @Override public void setOnCameraLightResponseListener(OnCameraLightResponseListener value) {
            cameraListener = value;
        }
        volatile boolean respond = true;
        volatile long sentAt;

        @Override public boolean isOpen() { return true; }
        @Override public void setOnRgbLightResponseListener(OnRgbLightResponseListener value) {
            listener = value;
        }
        @Override public void send(byte[] packet) {
            sentAt = SystemClock.uptimeMillis();
            if (respond && packet[1] == 0x16) listener.onDataReceive(response(packet), 9);
            packets.add(packet);
        }

        byte[] response(byte[] packet) {
            byte[] ack = packet.clone();
            ack[1] = 0x17;
            ack[7] = (byte) CRC8Util.FindCRC(Arrays.copyOfRange(ack, 1, 7));
            return ack;
        }

        void expect(int color) throws InterruptedException {
            byte[] packet = packets.poll(4, TimeUnit.SECONDS);
            assertArrayEquals(HandleLightController.buildSetRgbPacket(color), packet);
            assertEquals(Color.red(color), packet[4] & 255);
            assertEquals(Color.green(color), packet[5] & 255);
            assertEquals(Color.blue(color), packet[6] & 255);
        }
    }

    @Before public void setup() throws Exception {
        assumeTrue("ranchu".equals(Build.HARDWARE));
        for (int i = 0; i < 50 && app.mSerialDataService == null; i++) Thread.sleep(100);
        service = app.mSerialDataService;
        assertNotNull(service);
        original = service.mData_SerialControl;
        originalNg = HandleLightController.getColor(app, NG);
        HandleLightController.saveColor(app, NG, CUSTOM_NG);
        service.mData_SerialControl = serial;
        HandleLightController.bindSerial(serial);
    }

    @After public void restore() {
        if (service == null) return;
        HandleLightController.saveColor(app, NG, originalNg);
        service.mData_SerialControl = original;
        HandleLightController.bindSerial(original);
    }

    @Test public void leavingSettingsStopsLivePreviewAndKeepsSavedColor() throws Exception {
        int ok = HandleLightController.getColor(app, OK);
        try (ActivityScenario<HandleLightSettingActivity> page =
                     ActivityScenario.launch(HandleLightSettingActivity.class)) {
            serial.expect(ok);
            serial.respond = false;
            page.onActivity(activity -> activity.findViewById(R.id.rb_ng).performClick());
            serial.expect(CUSTOM_NG);
            serial.respond = true;
        }
        serial.expect(Color.BLACK);
        assertNull(serial.packets.poll(2300, TimeUnit.MILLISECONDS));
        assertEquals(ok, HandleLightController.getColor(app, OK));
        assertEquals(CUSTOM_NG, HandleLightController.getColor(app, NG));
    }

    @Test public void adjustedColorSurvivesExitWithAnotherPreviewQueued() throws Exception {
        int adjusted;
        try (ActivityScenario<HandleLightSettingActivity> page =
                     ActivityScenario.launch(HandleLightSettingActivity.class)) {
            serial.expect(HandleLightController.getColor(app, OK));
            page.onActivity(activity -> activity.findViewById(R.id.rb_ng).performClick());
            serial.expect(CUSTOM_NG);
            page.onActivity(activity -> activity.findViewById(R.id.seek_brightness).dispatchKeyEvent(
                    new KeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_DPAD_LEFT)));
            int dimmed = HandleLightController.getColor(app, NG);
            assertTrue(Color.blue(dimmed) < Color.blue(CUSTOM_NG));
            serial.expect(dimmed);
            page.onActivity(activity -> activity.findViewById(R.id.seek_r).dispatchKeyEvent(
                    new KeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_DPAD_RIGHT)));
            adjusted = HandleLightController.getColor(app, NG);
            assertTrue(Color.red(adjusted) > Color.red(dimmed));
            serial.expect(adjusted);
            page.onActivity(activity -> {
                activity.findViewById(R.id.rb_error).performClick();
                activity.finish();
            });
        }
        serial.expect(Color.BLACK);
        assertNull(serial.packets.poll(250, TimeUnit.MILLISECONDS));
        assertEquals(adjusted, HandleLightController.getColor(app, NG));
    }

    @Test public void delayedTurnOffCannotOverwriteNewPreview() throws Exception {
        HandleLightController.onSpectralRequest();
        HandleLightController.turnOff();
        HandleLightController.sendColor(CUSTOM_NG, preview);
        serial.expect(CUSTOM_NG);
        assertEquals("ok", callbacks.poll(1, TimeUnit.SECONDS));
        assertNull(serial.packets.poll(500, TimeUnit.MILLISECONDS));
    }

    @Test public void goldExitLetsCameraSwitchOffFirst() throws Exception {
        CameraBackgroundLightController.bindSerial(serial);
        DetectionLightManager.JTJ.onEnter();
        CameraBackgroundLightController.setEnabled(serial, false);
        DetectionLightManager.JTJ.onExit();
        assertArrayEquals(CameraBackgroundLightController.buildPacket(false), serial.packets.remove());
        assertNull(serial.packets.poll(150, TimeUnit.MILLISECONDS));
        byte crc = (byte) CRC8Util.FindCRC(new byte[]{0x15, 0, 0});
        serial.cameraListener.onDataReceive(new byte[]{0x7E, 0x15, 0, 0, crc, (byte) 0xAA}, 6);
        assertFalse(CameraBackgroundLightController.isWaitingAck());
        serial.expect(Color.BLACK);
    }

    @Test public void failedLightSnapshotDoesNotInterruptCardCompletion() throws Exception {
        DetectionLightManager.JTJ.onEnter();
        Detection_Record_FGGD_NC channel = new Detection_Record_FGGD_NC() {
            @Override public boolean checkData_External(Bitmap input) { return true; }
            @Override public String getDecisionoutcome() { throw new IllegalStateException("snapshot"); }
        };
        channel.setGalleryNum(1);
        LinkedBlockingQueue<Integer> messages = new LinkedBlockingQueue<>();
        ExternalCardTest test = new ExternalCardTest(channel, Runnable::run, messages::add);
        instrumentation.runOnMainSync(() -> assertTrue(test.start()));
        serial.expect(Color.BLACK);
        Detection_Record_FGGD_NC second = sample(1);
        second.setDecisionoutcome("不合格");
        DetectionLightManager.JTJ.onResult(DetectionLightManager.JTJ.onStart(2), second, false);
        assertNull(serial.packets.poll(150, TimeUnit.MILLISECONDS));
        Bitmap image = Bitmap.createBitmap(4, 4, Bitmap.Config.ARGB_8888);
        test.onFrame(image);
        image.recycle();
        assertEquals(Integer.valueOf(0), messages.poll(1, TimeUnit.SECONDS));
        assertEquals(2, channel.getState());
        assertEquals(0, DetectionLightManager.JTJ.currentTask(1));
        serial.expect(CUSTOM_NG);
        DetectionLightManager.JTJ.onExit();
        serial.expect(Color.BLACK);
    }

    private final LinkedBlockingQueue<String> callbacks = new LinkedBlockingQueue<>();
    private final HandleLightController.Callback preview = new HandleLightController.Callback() {
        @Override public void onSuccess() { callbacks.add("ok"); }
        @Override public void onFail(LightError error) { callbacks.add(error.name()); }
    };

    @Test public void previewAcknowledgesImmediatelyAndReportsDisconnection() throws Exception {
        HandleLightController.sendColor(CUSTOM_NG, preview);
        serial.expect(CUSTOM_NG);
        assertEquals("ok", callbacks.poll(1, TimeUnit.SECONDS));
        service.mData_SerialControl = null;
        HandleLightController.sendColor(Color.RED, preview);
        assertEquals(LightError.SERIAL_NOT_READY.name(), callbacks.poll(1, TimeUnit.SECONDS));
        assertFalse(HandleLightController.isWaitingAck());
    }

    @Test public void us880pRealResponsesConfirmFourPreviewsWithoutRetry() throws Exception {
        serial.respond = false;
        // US880P 实际回包，保留原始校验字节，不能用被测代码生成。
        int[] colors = {0xFF004800, 0xFFFFC107, 0xFFF44336, 0xFFFF9800};
        String[] frames = {"7E17030000480062AA", "7E170300FFC107E1AA",
                "7E170300F4433687AA", "7E170300FF9800B1AA"};
        for (int i = 0; i < frames.length; i++) {
            HandleLightController.sendColor(colors[i], preview);
            serial.expect(colors[i]);
            byte[] ack = ByteUtils.hexTobytes(frames[i]);
            serial.listener.onDataReceive(ack, ack.length);
            assertEquals(frames[i], "ok", callbacks.poll(1, TimeUnit.SECONDS));
            assertFalse(HandleLightController.isWaitingAck());
        }
        assertNull(serial.packets.poll(2200, TimeUnit.MILLISECONDS));
    }

    @Test public void invalidResponseIsDistinctFromSilenceAndCancellation() throws Exception {
        serial.respond = false;
        for (LightError error : new LightError[]{LightError.INVALID_RESPONSE, LightError.TIMEOUT}) {
            HandleLightController.sendColor(0xFFF44336, preview);
            serial.expect(0xFFF44336);
            if (error == LightError.INVALID_RESPONSE) {
                serial.listener.onDataReceive(ByteUtils.hexTobytes("7E170300F4433686AA"), 9);
            }
            serial.expect(0xFFF44336);
            assertEquals(error.name(), callbacks.poll(4, TimeUnit.SECONDS));
            assertFalse(HandleLightController.isWaitingAck());
        }
        HandleLightController.sendColor(Color.RED, preview);
        HandleLightController.cancelPending(preview);
        assertFalse(HandleLightController.isWaitingAck());
        assertNull(callbacks.poll(200, TimeUnit.MILLISECONDS));
    }

    @Test public void previewFailureUsesOnlyTheSelectedLanguage() {
        Configuration config = new Configuration(app.getResources().getConfiguration());
        config.setLocale(Locale.SIMPLIFIED_CHINESE);
        Context zh = app.createConfigurationContext(config);
        config.setLocale(Locale.ENGLISH);
        Context en = app.createConfigurationContext(config);
        for (LightError error : LightError.values()) {
            assertFalse(en.getString(error.messageRes).matches(".*[一-龥].*"));
            assertTrue(zh.getString(error.messageRes).matches(".*[一-龥].*"));
        }
        assertEquals("Sync failed: No response from the light board", en.getString(
                R.string.handle_light_preview_fail, en.getString(LightError.TIMEOUT.messageRes)));
        assertEquals("同步失败：灯板应答异常", zh.getString(
                R.string.handle_light_preview_fail, zh.getString(LightError.INVALID_RESPONSE.messageRes)));
    }

    @Test public void rejectsTruncatedCorruptAndStaleAcknowledgements() throws Exception {
        serial.respond = false;
        HandleLightController.sendColor(Color.BLUE, null);
        HandleLightController.sendColor(CUSTOM_NG, null);
        byte[] previous = serial.response(serial.packets.remove());
        byte[] current = serial.response(serial.packets.remove());
        serial.listener.onDataReceive(previous, 9);
        serial.listener.onDataReceive(current, 5);
        current[7] ^= 1;
        serial.listener.onDataReceive(current, 9);
        assertTrue(HandleLightController.isWaitingAck());
        current[7] ^= 1;
        serial.listener.onDataReceive(current, 9);
        assertFalse(HandleLightController.isWaitingAck());
    }

    @Test public void goldFailureWinsUntilClearedAndOldTaskCannotRelight() throws Exception {
        DetectionLightManager lights = DetectionLightManager.JTJ;
        lights.onEnter();
        Detection_Record_FGGD_NC left = new Detection_Record_FGGD_NC();
        left.setGalleryNum(1);
        left.setTestMoudle("2");
        left.setDecisionoutcome("Fail");
        Detection_Record_FGGD_NC right = new Detection_Record_FGGD_NC();
        right.setGalleryNum(2);
        right.setDecisionoutcome("合格");
        long first = lights.onStart(1);
        long second = lights.onStart(2);
        serial.expect(Color.BLACK);
        lights.onResult(first, left, false);
        assertNull(serial.packets.poll(250, TimeUnit.MILLISECONDS));
        lights.onResult(second, right, false);
        serial.expect(CUSTOM_NG);
        assertNull(serial.packets.poll(200, TimeUnit.MILLISECONDS));
        left.cleanJTJ();
        serial.expect(HandleLightController.getColor(app, OK));
        long cancelled = lights.onStart(1);
        serial.expect(Color.BLACK);
        lights.onCancel(1);
        long next = lights.onStart(1);
        lights.onResult(cancelled, left, true);
        assertEquals(next, lights.currentTask(1));
        lights.onExit();
        lights.onResult(next, left, true);
        assertNull(serial.packets.poll(200, TimeUnit.MILLISECONDS));
    }

    @Test public void twoChannelsWaitForTheLastResultInEitherOrder() throws Exception {
        DetectionLightManager lights = DetectionLightManager.FGGD;
        Detection_Record_FGGD_NC left = sample(0);
        Detection_Record_FGGD_NC right = sample(1);
        String[] decisions = {"合格", "可疑", "无效", "不合格"};
        int[] colors = {HandleLightController.getColor(app, OK), HandleLightController.getColor(app, KEYI),
                HandleLightController.getColor(app, ERROR), CUSTOM_NG};
        lights.onEnter();
        for (int i = 0; i < decisions.length; i++) {
            for (int j = 0; j < decisions.length; j++) {
                long first = lights.onStart(1);
                long second = lights.onStart(2);
                serial.expect(Color.BLACK);
                left.setDecisionoutcome(decisions[i]);
                right.setDecisionoutcome(decisions[j]);
                lights.onResult(first, left, false);
                assertNull(serial.packets.poll(100, TimeUnit.MILLISECONDS));
                lights.onResult(second, right, false);
                serial.expect(colors[Math.max(i, j)]);
            }
        }
        lights.onExit();
        serial.expect(Color.BLACK);
    }

    @Test public void resultLightTurnsOffAfterFiveSecondsAndNewResultRestartsTimer() throws Exception {
        DetectionLightManager lights = DetectionLightManager.FGGD;
        Detection_Record_FGGD_NC channel = sample(0);
        channel.setGalleryNum(1);
        lights.onEnter();

        long first = lights.onStart(1);
        serial.expect(Color.BLACK);
        channel.setDecisionoutcome("不合格");
        lights.onResult(first, channel, false);
        serial.expect(CUSTOM_NG);

        Thread.sleep(2000);
        long second = lights.onStart(1);
        serial.expect(Color.BLACK);
        channel.setDecisionoutcome("合格");
        lights.onResult(second, channel, false);
        int ok = HandleLightController.getColor(app, OK);
        serial.expect(ok);

        Thread.sleep(3200);
        assertNull("旧计时不能关闭新结果", serial.packets.poll());
        serial.expect(Color.BLACK);
        lights.onExit();
        assertNull(serial.packets.poll(200, TimeUnit.MILLISECONDS));
    }

    @Test public void lastChannelCanCancelClearOrFinishWithoutDecision() throws Exception {
        DetectionLightManager lights = DetectionLightManager.FGGD;
        Detection_Record_FGGD_NC left = sample(0);
        Detection_Record_FGGD_NC right = sample(1);
        right.setDecisionoutcome("合格");
        lights.onEnter();
        for (int i = 0; i < 3; i++) {
            long first = lights.onStart(1);
            long second = lights.onStart(2);
            serial.expect(Color.BLACK);
            lights.onResult(second, right, false);
            assertNull(serial.packets.poll(150, TimeUnit.MILLISECONDS));
            if (i == 0) lights.onCancel(1);
            if (i == 1) lights.onClear(1);
            if (i == 2) lights.onResult(first, left, false);
            serial.expect(HandleLightController.getColor(app, OK));
            lights.onResult(first, left, true);
        }
        lights.onExit();
        serial.expect(Color.BLACK);
    }

    @Test public void spectralRequestDefersOnlyLatestLightAndControlDoesNotTriggerIt() throws Exception {
        DetectionLightManager lights = DetectionLightManager.FGGD;
        lights.onEnter();
        Detection_Record_FGGD_NC channel = sample(0);
        channel.startFGGDTest(2);
        assertEquals(0, lights.currentTask(1));
        channel.stopFGGDTest();
        assertTrue(serial.packets.isEmpty());

        channel.startFGGDTest(1);
        serial.expect(Color.BLACK);
        long started = SystemClock.uptimeMillis();
        HandleLightController.onSpectralRequest();
        channel.setDecisionoutcome("Suspicious");
        lights.onResult(lights.currentTask(1), channel, false);
        serial.expect(HandleLightController.getColor(app, KEYI));
        assertTrue(serial.sentAt - started >= 300);
        HandleLightController.onSpectralRequest();
        long task = lights.onStart(1);
        lights.onResult(task, channel, true);
        lights.onExit();
        serial.expect(Color.BLACK);
        assertNull(serial.packets.poll(400, TimeUnit.MILLISECONDS));
    }

    @Test public void cardRecognitionErrorLightsOnceAndRetryStopsOnExit() throws Exception {
        DetectionLightManager.JTJ.onEnter();
        Detection_Record_FGGD_NC channel = new Detection_Record_FGGD_NC() {
            @Override public boolean checkData_External(Bitmap input) { return false; }
        };
        channel.setGalleryNum(1);
        LinkedBlockingQueue<Integer> messages = new LinkedBlockingQueue<>();
        ExternalCardTest test = new ExternalCardTest(channel, Runnable::run, messages::add);
        instrumentation.runOnMainSync(() -> assertTrue(test.start()));
        serial.expect(Color.BLACK);
        serial.respond = false;
        Bitmap image = Bitmap.createBitmap(4, 4, Bitmap.Config.ARGB_8888);
        test.onFrame(image);
        image.recycle();
        assertEquals(Integer.valueOf(R.string.Card_recognition_error), messages.poll(1, TimeUnit.SECONDS));
        assertEquals(0, channel.getState());
        int error = HandleLightController.getColor(app, ERROR);
        serial.expect(error);
        serial.expect(error);
        serial.respond = true;
        DetectionLightManager.JTJ.onExit();
        serial.expect(Color.BLACK);
        assertNull(serial.packets.poll(2300, TimeUnit.MILLISECONDS));
        assertFalse(HandleLightController.isWaitingAck());
    }

    @Test public void fourSpectralMethodsSaveOnceEachAndKeepHighestPriority() throws Exception {
        Detection_Record_FGGD_NCDao dao = DBHelper.getDetection_Record_FGGD_NCDao(app);
        assumeTrue(service.mFGGDGalleryBeanList.isEmpty() && dao.count() == 0);
        boolean offline = Constants.IS_OFFLINE_MODE;
        Constants.IS_OFFLINE_MODE = true;
        DetectionLightManager.FGGD.onEnter();
        try {
            for (int i = 0; i < 4; i++) {
                Detection_Record_FGGD_NC sample = sample(i);
                service.mFGGDGalleryBeanList.add(sample);
                sample.startFGGDTest(1);
            }
            serial.expect(Color.BLACK);
            service.startFGGDSendthread();
            serial.expect(CUSTOM_NG);
            for (int i = 0; i < 50 && dao.count() < 4; i++) Thread.sleep(100);
            assertEquals(4, dao.count());
            for (Detection_Record_FGGD_NC saved : dao.loadAll()) {
                assertEquals(service.getString(saved.getGallery() == 1 ? R.string.ng : R.string.ok),
                        saved.getDecisionoutcome());
            }
            service.mFGGDGalleryBeanList.get(0).cleanValue();
            serial.expect(HandleLightController.getColor(app, OK));
            DetectionLightManager.FGGD.onExit();
            serial.expect(Color.BLACK);
        } finally {
            service.stopsFGGDSendthread();
            Constants.IS_OFFLINE_MODE = offline;
            for (Detection_Record_FGGD_NC saved : dao.loadAll()) {
                if ("Light test".equals(saved.getSamplename())) dao.delete(saved);
            }
            service.mFGGDGalleryBeanList.clear();
        }
    }

    private static Detection_Record_FGGD_NC sample(int method) {
        FGGDTestItem project = new FGGDTestItem();
        project.setProject_name("Light test");
        project.setMethod(String.valueOf(method));
        project.setWavelength(410);
        project.setControValue(1);
        project.setYang_a(50);
        project.setYang_b(100);
        project.setYin_b(50);
        project.setBiaozhun_from0("0");
        project.setBiaozhun_to0("1");
        project.setBiaozhun_from1("1");
        project.setBiaozhun_to1("2");
        project.setBiaozhun_a0("0");
        project.setBiaozhun_b0("1");
        project.setBiaozhun_c0("0");
        project.setBiaozhun_d0("0");
        project.setBiaozhun_a1("0");
        project.setBiaozhun_b1("1");
        project.setBiaozhun_c1("0");
        project.setBiaozhun_d1("0");
        Detection_Record_FGGD_NC sample = new Detection_Record_FGGD_NC();
        sample.setTestMoudle("1");
        sample.setGalleryNum(method + 1);
        sample.setProjectMessage(project);
        sample.setSamplename("Light test");
        sample.setCov("50");
        sample.setSymbol("≤");
        return sample;
    }
}
