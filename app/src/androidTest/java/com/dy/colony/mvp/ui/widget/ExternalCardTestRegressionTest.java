package com.dy.colony.mvp.ui.widget;

import android.app.Instrumentation;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.os.Build;

import androidx.test.platform.app.InstrumentationRegistry;
import androidx.test.runner.AndroidJUnit4;

import com.dy.colony.Constants;
import com.dy.colony.R;
import com.dy.colony.app.utils.BitmapUtils;
import com.dy.colony.app.utils.DetectionLightManager;
import com.dy.colony.app.utils.FileUtils;
import com.dy.colony.app.utils.OpenCvUtils;
import com.dy.colony.app.utils.PictureToolUtils;
import com.dy.colony.greendao.DBHelper;
import com.dy.colony.greendao.beans.JTJTestItem;
import com.dy.colony.greendao.daos.Detection_Record_FGGD_NCDao;
import com.dy.colony.greendao.daos.JTJPointDao;
import com.dy.colony.mvp.model.opencvDetector.CardType;
import com.dy.colony.greendao.beans.Detection_Record_FGGD_NC;

import org.junit.Test;
import org.junit.runner.RunWith;

import java.io.File;
import java.util.ArrayDeque;
import java.util.List;
import java.util.Queue;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.TimeUnit;

import static org.junit.Assert.*;

@RunWith(AndroidJUnit4.class)
public class ExternalCardTestRegressionTest {
    private final Instrumentation instrumentation = InstrumentationRegistry.getInstrumentation();
    private final Queue<Runnable> tasks = new ArrayDeque<>();
    private final Bitmap preview = Bitmap.createBitmap(20, 20, Bitmap.Config.ARGB_8888);

    private static final class Channel extends Detection_Record_FGGD_NC {
        Bitmap input;
        int color;
        boolean recognized = true;
        boolean fail;

        @Override
        public boolean checkData_External(Bitmap frame) {
            input = frame;
            color = frame.getPixel(0, 0);
            if (fail) throw new IllegalStateException("Simulated test error");
            return recognized;
        }
    }

    @Test
    public void repeatedTapsAndTwoChannelsKeepIndependentPictures() {
        Channel first = new Channel();
        Channel second = new Channel();
        ExternalCardTest left = new ExternalCardTest(first, tasks::add, error -> assertEquals(0, error));
        ExternalCardTest right = new ExternalCardTest(second, tasks::add, error -> fail("Detached view"));
        instrumentation.runOnMainSync(() -> {
            assertTrue(left.start());
            for (int i = 0; i < 20; i++) assertFalse(left.start());
            assertTrue(right.start());
        });
        preview.eraseColor(Color.RED);
        left.onFrame(preview);
        preview.eraseColor(Color.BLUE);
        left.onFrame(preview);
        right.onFrame(preview);
        assertEquals(2, tasks.size());
        instrumentation.runOnMainSync(() -> {
            assertFalse(left.start());
            right.release();
            assertEquals(1, second.getState());
        });
        tasks.remove().run();
        tasks.remove().run();
        instrumentation.waitForIdleSync();
        assertEquals(Color.RED, first.color);
        assertEquals(Color.BLUE, second.color);
        assertTrue(first.input.isRecycled());
        assertTrue(second.input.isRecycled());
        assertFalse(preview.isRecycled());
        assertEquals(2, second.getState());
        assertEquals(2, first.getState());
        instrumentation.runOnMainSync(() -> {
            assertTrue(left.start());
            left.release();
        });
        left.onFrame(preview);
        assertTrue(tasks.isEmpty());
        assertEquals(0, first.getState());
    }

    @Test
    public void failureAndRejectedTaskAllowRetry() {
        Channel channel = new Channel();
        Queue<Integer> messages = new ArrayDeque<>();
        ExternalCardTest test = new ExternalCardTest(channel, tasks::add, messages::add);
        channel.recognized = false;
        instrumentation.runOnMainSync(() -> assertTrue(test.start()));
        test.onFrame(preview);
        tasks.remove().run();
        instrumentation.waitForIdleSync();
        assertEquals(R.string.Card_recognition_error, messages.remove().intValue());
        channel.fail = true;
        instrumentation.runOnMainSync(() -> assertTrue(test.start()));
        test.onFrame(preview);
        tasks.remove().run();
        instrumentation.waitForIdleSync();
        assertTrue(channel.input.isRecycled());
        assertEquals(R.string.card_test_failed, messages.remove().intValue());
        ExternalCardTest rejected = new ExternalCardTest(channel, task -> {
            throw new RejectedExecutionException();
        }, messages::add);
        instrumentation.runOnMainSync(() -> assertTrue(rejected.start()));
        rejected.onFrame(preview);
        instrumentation.waitForIdleSync();
        assertEquals(R.string.card_test_failed, messages.remove().intValue());
        instrumentation.runOnMainSync(() -> {
            assertTrue(test.start());
            test.cancelWaiting();
        });
    }

    @Test
    public void syntheticCardKeepsOriginalCurveAndSavesOneResult() {
        // 仅在隔离模拟器上运行实际 OpenCV、图片保存与数据库路径。
        org.junit.Assume.assumeTrue("ranchu".equals(Build.HARDWARE));
        String libs = instrumentation.getContext().getApplicationInfo().nativeLibraryDir;
        org.junit.Assume.assumeTrue("Build the x86_64 test APK with -PemulatorOpenCv",
                new File(libs, "libopencv_java4.so").isFile());
        System.load(libs + "/libc++_shared.so");
        System.load(libs + "/libopencv_java4.so");
        Detection_Record_FGGD_NCDao dao = DBHelper.getDetection_Record_FGGD_NCDao(instrumentation.getTargetContext());
        org.junit.Assume.assumeTrue(dao.count() == 0);
        Bitmap frame = Bitmap.createBitmap(640, 640, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(frame);
        canvas.drawColor(Color.BLACK);
        Paint paint = new Paint();
        paint.setColor(Color.WHITE);
        canvas.drawRect(270, 70, 370, 570, paint);
        paint.setColor(Color.DKGRAY);
        canvas.drawRect(282, 239, 358, 251, paint);
        canvas.drawRect(282, 389, 358, 401, paint);

        // 对照原来的单卡处理顺序，直接对相同帧裁切、缩放、取灰度曲线并求 C/T。
        List<Bitmap> cards = OpenCvUtils.getCardBitmap_External(frame, CardType.ONE);
        assertEquals(1, cards.size());
        Bitmap card = cards.get(0);
        Bitmap scaled = BitmapUtils.resizeBitmap(card, card.getWidth() / 2, card.getHeight() / 2);
        List<Float> curve = PictureToolUtils.bitmap2RGB_list_6270(scaled).get(3);
        double[] data = new JTJDataModel_P_6270(curve).getData_S();
        card.recycle();
        assertTrue(data[1] > 0 && data[3] > 0);

        Detection_Record_FGGD_NC channel = new Detection_Record_FGGD_NC();
        JTJTestItem project = new JTJTestItem();
        project.setProjectName("Synthetic card");
        project.setTestMethod(1);
        project.setT2B(1);
        channel.setProjectMessage(project);
        channel.setSamplename("Synthetic");
        Queue<Integer> messages = new ArrayDeque<>();
        ExternalCardTest test = new ExternalCardTest(channel, tasks::add, messages::add);
        boolean offline = Constants.IS_OFFLINE_MODE;
        try {
            Constants.IS_OFFLINE_MODE = true;
            // 模拟器无串口，亮灯失败也必须完整保存图片、曲线与判定。
            DetectionLightManager.JTJ.onEnter();
            Bitmap empty = Bitmap.createBitmap(640, 640, Bitmap.Config.ARGB_8888);
            empty.eraseColor(Color.BLACK);
            instrumentation.runOnMainSync(() -> assertTrue(test.start()));
            test.onFrame(empty);
            instrumentation.runOnMainSync(() -> {
                for (int i = 0; i < 20; i++) assertFalse(test.start());
            });
            tasks.remove().run();
            instrumentation.waitForIdleSync();
            assertEquals(R.string.Card_recognition_error, messages.remove().intValue());
            assertEquals(0, dao.count());
            assertFalse(empty.isRecycled());
            empty.recycle();

            instrumentation.runOnMainSync(() -> assertTrue(test.start()));
            test.onFrame(frame);
            test.onFrame(frame);
            tasks.remove().run();
            instrumentation.waitForIdleSync();
            assertEquals(0, messages.remove().intValue());
            assertEquals(1, dao.count());
            assertEquals(curve, channel.getHashMap_userfuldata().get(1));
            assertArrayEquals(data, channel.getHashMap_MultiCard().get(1), 0);
            Detection_Record_FGGD_NC stored = dao.loadAll().get(0);
            assertEquals(instrumentation.getTargetContext().getString(R.string.yin), stored.getTestresult());
            assertEquals(instrumentation.getTargetContext().getString(R.string.ok), stored.getDecisionoutcome());
            assertNotNull(FileUtils.getBitmapByUUID_LEVEL1(stored.getSysCode()));
            assertNotNull(FileUtils.getBitmapByUUID_LEVEL2(stored.getSysCode() + 1));
        } finally {
            DetectionLightManager.JTJ.onExit();
            Constants.IS_OFFLINE_MODE = offline;
            frame.recycle();
            if (channel.getId() != null) dao.delete(channel);
            if (!channel.getSysCode().isEmpty()) {
                FileUtils.deleteBitmapByUUID_LEVEL1(channel.getSysCode());
                FileUtils.deleteBitmapByUUID_LEVEL2(channel.getSysCode() + 1);
                DBHelper.getJTJPointDao(instrumentation.getTargetContext()).queryBuilder()
                        .where(JTJPointDao.Properties.Uuid.eq(channel.getSysCode() + 1))
                        .buildDelete().executeDeleteWithoutDetachingEntities();
            }
        }
    }

    @Test
    public void missingFrameTimesOutAndIgnoresLateFrame() throws InterruptedException {
        Channel channel = new Channel();
        CountDownLatch expired = new CountDownLatch(1);
        ExternalCardTest test = new ExternalCardTest(channel, tasks::add, error -> {
            assertEquals(R.string.card_frame_timeout, error);
            expired.countDown();
        });
        instrumentation.runOnMainSync(() -> assertTrue(test.start()));
        assertTrue(expired.await(6, TimeUnit.SECONDS));
        test.onFrame(preview);
        assertTrue(tasks.isEmpty());
        instrumentation.runOnMainSync(() -> {
            assertTrue(test.start());
            test.release();
        });
    }
}
