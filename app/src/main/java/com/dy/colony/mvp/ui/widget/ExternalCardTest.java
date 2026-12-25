package com.dy.colony.mvp.ui.widget;

import android.graphics.Bitmap;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;

import androidx.annotation.MainThread;

import com.dy.colony.R;
import com.dy.colony.app.utils.DetectionLightManager;
import com.dy.colony.mvp.model.entity.base.GalleryBean;

import java.util.concurrent.Executor;
import java.util.concurrent.atomic.AtomicBoolean;

/** 每个外置通道独立接收一帧。只有相机回调与主线程取消等待需要竞争。 */
final class ExternalCardTest {
    interface Listener {
        void onFinished(int errorMessage);
    }

    private static final String TAG = "ExternalCardTest";
    private static final long FRAME_TIMEOUT_MS = 3000;
    private final Handler main = new Handler(Looper.getMainLooper());
    private final AtomicBoolean waiting = new AtomicBoolean();
    private final GalleryBean channel;
    private final Executor executor;
    private Listener listener;
    private long lightTask;
    private final Runnable timeout = () -> {
        if (waiting.compareAndSet(true, false)) finish(R.string.card_frame_timeout);
    };

    ExternalCardTest(GalleryBean channel, Executor executor, Listener listener) {
        this.channel = channel;
        this.executor = executor;
        this.listener = listener;
    }

    @MainThread
    boolean start() {
        if (listener == null || channel.getState() == 1) return false;
        channel.setState(1);
        lightTask = DetectionLightManager.JTJ.onStart(channel.getGalleryNum());
        waiting.set(true);
        main.postDelayed(timeout, FRAME_TIMEOUT_MS);
        return true;
    }

    // 相机帧会被下一次预览复用，必须在返回前复制。
    void onFrame(Bitmap frame) {
        if (frame == null || frame.isRecycled() || !waiting.compareAndSet(true, false)) return;
        main.removeCallbacks(timeout);
        final Bitmap input;
        try {
            input = frame.copy(frame.getConfig(), true);
        } catch (RuntimeException | OutOfMemoryError e) {
            Log.e(TAG, "Copy frame, channel " + channel.getGalleryNum(), e);
            main.post(() -> finish(R.string.Image_copy_failed));
            return;
        }
        if (input == null) {
            main.post(() -> finish(R.string.Image_copy_failed));
            return;
        }
        try {
            executor.execute(() -> process(input));
        } catch (RuntimeException e) {
            input.recycle();
            Log.e(TAG, "Submit test, channel " + channel.getGalleryNum(), e);
            main.post(() -> finish(R.string.card_test_failed));
        }
    }

    private void process(Bitmap input) {
        int error = R.string.card_test_failed;
        try {
            error = channel.checkData_External(input) ? 0 : R.string.Card_recognition_error;
        } catch (RuntimeException | OutOfMemoryError | UnsatisfiedLinkError e) {
            Log.e(TAG, "Process test, channel " + channel.getGalleryNum(), e);
        } finally {
            input.recycle();
            int result = error;
            main.post(() -> finish(result));
        }
    }

    @MainThread
    private void finish(int error) {
        main.removeCallbacks(timeout);
        if (error == 0) channel.setState(2);
        else if (error == R.string.Card_recognition_error) channel.setState(0);
        else channel.setState(3);
        DetectionLightManager.JTJ.onResult(lightTask, channel, error != 0);
        if (listener != null) listener.onFinished(error);
    }

    @MainThread
    void cancelWaiting() {
        main.removeCallbacks(timeout);
        if (waiting.compareAndSet(true, false)) {
            DetectionLightManager.JTJ.onCancel(channel.getGalleryNum());
            channel.setState(0);
        }
    }

    @MainThread
    void release() {
        listener = null;
        cancelWaiting();
    }
}
