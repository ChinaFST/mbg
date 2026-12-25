package com.dy.colony.mvp.ui.fragment;

import android.content.Context;
import android.content.Intent;
import android.content.res.Configuration;
import android.os.SystemClock;
import android.view.MotionEvent;
import android.view.View;
import android.view.inputmethod.EditorInfo;
import android.widget.EditText;
import android.widget.TextView;

import androidx.recyclerview.widget.RecyclerView;
import androidx.test.core.app.ActivityScenario;
import androidx.test.platform.app.InstrumentationRegistry;
import androidx.test.runner.AndroidJUnit4;

import com.chad.library.adapter.base.BaseQuickAdapter;
import com.dy.colony.Constants;
import com.dy.colony.MyAppLocation;
import com.dy.colony.R;
import com.dy.colony.mvp.ui.activity.FGGD_TestActivity;
import com.dy.colony.app.service.SerialDataService;
import com.dy.colony.app.utils.TestRecordDisplayUtils;
import com.dy.colony.greendao.DBHelper;
import com.dy.colony.greendao.beans.Detection_Record_FGGD_NC;
import com.dy.colony.greendao.beans.FGGDTestItem;
import com.dy.colony.greendao.beans.FoodItemAndStandard;
import com.dy.colony.greendao.daos.FGGDTestItemDao;
import com.dy.colony.greendao.daos.FoodItemAndStandardDao;
import com.dy.colony.mvp.ui.activity.ChoseProjectActivity;
import com.dy.colony.mvp.ui.activity.ChoseSampleActivity;
import com.dy.colony.mvp.ui.activity.EditorProjectActivity;
import com.dy.colony.mvp.ui.activity.EdtorSampleActivity;
import com.dy.colony.mvp.ui.activity.SampleMessageActivity;
import com.dy.colony.mvp.ui.activity.TestRecordNewActivity;
import com.dy.colony.mvp.ui.widget.PageCountHint;

import org.junit.Test;
import org.junit.runner.RunWith;

import java.lang.ref.WeakReference;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.atomic.AtomicBoolean;

import static androidx.test.espresso.Espresso.onView;
import static androidx.test.espresso.action.ViewActions.click;
import static androidx.test.espresso.action.ViewActions.replaceText;
import static androidx.test.espresso.assertion.ViewAssertions.matches;
import static androidx.test.espresso.matcher.RootMatchers.isDialog;
import static androidx.test.espresso.matcher.ViewMatchers.isDisplayed;
import static androidx.test.espresso.matcher.ViewMatchers.withId;
import static androidx.test.espresso.matcher.ViewMatchers.withText;
import static org.junit.Assert.*;

@RunWith(AndroidJUnit4.class)
public class SearchRegressionTest {
    private final Context context = InstrumentationRegistry.getInstrumentation().getTargetContext();

    @Test
    public void displayChangesLanguageWithoutChangingTheRecord() {
        Configuration config = new Configuration(context.getResources().getConfiguration());
        config.setLocale(Locale.SIMPLIFIED_CHINESE);
        Context zh = context.createConfigurationContext(config);
        config.setLocale(Locale.ENGLISH);
        Context en = context.createConfigurationContext(config);
        Detection_Record_FGGD_NC row = new Detection_Record_FGGD_NC();
        row.setTest_Moudle("Colloidal Gold");
        row.setCov_unit("ug/kg");
        row.setTestresult("Invalid");
        assertEquals("无效", TestRecordDisplayUtils.result(zh, row));
        assertEquals("Invalid", TestRecordDisplayUtils.result(en, row));
        assertEquals("Invalid", row.getTestresult());
        row.setTest_Moudle("胶体金");
        row.setTestresult("阳性无效");
        assertEquals("PositiveInvalid", TestRecordDisplayUtils.result(en, row));
        row.setTest_Moudle("1");
        row.setTestresult("1.25");
        assertEquals("1.25ug/kg", TestRecordDisplayUtils.result(zh, row));
        row.setTestresult("1.25ug/kg");
        assertEquals("1.25ug/kg", TestRecordDisplayUtils.result(en, row));
        row.setTestresult("Invalid custom");
        assertEquals("Invalid custom", TestRecordDisplayUtils.result(zh, row));
        assertEquals(R.drawable.ic_not_ok, TestRecordDisplayUtils.decisionIcon("不合格"));
        assertEquals(R.drawable.ic_not_ok, TestRecordDisplayUtils.decisionIcon("Fail"));
        assertEquals("共2页，101条", PageCountHint.format(zh, 101));
        assertEquals("共0页，0条", PageCountHint.format(zh, 0));
        assertEquals("共1页，100条", PageCountHint.format(zh, 100));
    }

    @Test
    public void spectrophotometerRecordButtonReturnsToDetection() {
        MyAppLocation app = MyAppLocation.myAppLocation;
        SerialDataService original = app.mSerialDataService;
        SerialDataService fake = new SerialDataService();
        app.mSerialDataService = fake;
        try (ActivityScenario<FGGD_TestActivity> scenario = ActivityScenario.launch(FGGD_TestActivity.class)) {
            scenario.onActivity(activity -> {
                View icon = activity.findViewById(R.id.iv_record);
                View toolbar = activity.findViewById(R.id.toolbar);
                assertEquals(toolbar.getWidth(), icon.getRight());
                assertTrue(fake.RUNFLAG_FGGD);
            });
            onView(withId(R.id.iv_record)).perform(click());
            onView(withId(R.id.record_back)).perform(click());
            onView(withId(R.id.btn_sampletest)).check(matches(isDisplayed()));
            assertTrue(fake.RUNFLAG_FGGD);
        } finally {
            app.mSerialDataService = original;
        }
    }

    @Test
    public void standaloneRecordsAreReleasedAfterRepeatedExits() {
        List<WeakReference<TestRecordNewActivity>> closed = new ArrayList<>();
        for (int i = 0; i < 10; i++) {
            try (ActivityScenario<TestRecordNewActivity> scenario = ActivityScenario.launch(TestRecordNewActivity.class)) {
                if (i % 2 == 0) {
                    onView(withId(R.id.action_search)).perform(click());
                    onView(withId(R.id.record_keyword)).perform(replaceText("123"));
                }
                scenario.onActivity(activity -> closed.add(new WeakReference<>(activity)));
            }
        }
        long deadline = SystemClock.uptimeMillis() + 15000;
        while (SystemClock.uptimeMillis() < deadline) {
            InstrumentationRegistry.getInstrumentation().waitForIdleSync();
            Runtime.getRuntime().gc();
            SystemClock.sleep(500);
            boolean released = true;
            for (WeakReference<TestRecordNewActivity> item : closed) {
                if (item.get() != null) released = false;
            }
            if (released) return;
        }
        for (WeakReference<TestRecordNewActivity> item : closed) assertNull(item.get());
    }

    @Test
    public void standaloneRecordsRestoreSearchAndReturnToTitle() {
        try (ActivityScenario<TestRecordNewActivity> scenario = ActivityScenario.launch(TestRecordNewActivity.class)) {
            onView(withId(R.id.record_back)).check(matches(isDisplayed()));
            onView(withId(R.id.action_search)).perform(click());
            onView(withId(R.id.record_keyword)).perform(replaceText("123"));
            scenario.recreate();
            scenario.onActivity(activity -> {
                assertEquals(1, activity.getSupportFragmentManager().getFragments().size());
                EditText input = activity.findViewById(R.id.record_keyword);
                assertEquals("123", input.getText().toString());
                assertFalse(activity.findViewById(R.id.record_back).isShown());
                activity.onBackPressed();
                assertFalse(input.isShown());
                assertEquals("", input.getText().toString());
            });
            onView(withId(R.id.record_back)).check(matches(isDisplayed()));
        }
    }

    @Test
    public void managementMenusAndProjectDialogCloseSearch() {
        Intent editor = new Intent(context, EditorProjectActivity.class).putExtra("from", "fggd");
        try (ActivityScenario<EditorProjectActivity> ignored = ActivityScenario.launch(editor)) {
            checkMenu(R.id.menu_seach);
        }
        try (ActivityScenario<SampleMessageActivity> ignored = ActivityScenario.launch(SampleMessageActivity.class)) {
            checkMenu(R.id.action_search);
        }
        Intent sample = new Intent(context, EdtorSampleActivity.class).putExtra("data", 1);
        try (ActivityScenario<EdtorSampleActivity> scenario = ActivityScenario.launch(sample)) {
            scenario.onActivity(activity -> activity.findViewById(R.id.projectname).performLongClick());
            onView(withId(R.id.action_search)).inRoot(isDialog()).perform(click());
            onView(withId(R.id.record_keyword)).inRoot(isDialog()).perform(replaceText("123"));
            onView(withId(R.id.record_close_search)).inRoot(isDialog()).perform(click());
            onView(withId(R.id.action_search)).inRoot(isDialog()).check(matches(isDisplayed()));
        }
    }

    private void checkMenu(int id) {
        onView(withId(id)).perform(click());
        onView(withId(R.id.record_keyword)).perform(replaceText("123"));
        onView(withId(R.id.menu_new_testitem)).check(matches(isDisplayed()));
        onView(withId(R.id.record_close_search)).perform(click());
        onView(withId(R.id.toolbar_back)).check(matches(isDisplayed()));
        onView(withId(id)).check(matches(isDisplayed()));
    }

    @Test
    public void sampleSearchPagesOnlyMatchingRowsAndClearsOnBack() {
        FoodItemAndStandardDao dao = DBHelper.getFoodItemAndStandardDao(context);
        long original = dao.count();
        String prefix = "UiSample" + System.nanoTime();
        List<FoodItemAndStandard> samples = new ArrayList<>();
        for (int i = 0; i <= Constants.page_num; i++) {
            FoodItemAndStandard row = new FoodItemAndStandard();
            row.setSampleName(prefix + i);
            row.setItemName("Project");
            samples.add(row);
        }
        FoodItemAndStandard excluded = new FoodItemAndStandard();
        excluded.setSampleName("Other");
        samples.add(excluded);
        dao.insertInTx(samples);
        try (ActivityScenario<SampleMessageActivity> scenario = ActivityScenario.launch(SampleMessageActivity.class)) {
            onView(withId(R.id.action_search)).perform(click());
            onView(withId(R.id.record_keyword)).perform(replaceText(prefix));
            awaitHint(scenario, Constants.page_num + 1);
            scenario.onActivity(activity -> {
                RecyclerView list = activity.findViewById(R.id.lv);
                list.scrollToPosition(Constants.page_num - 1);
            });
            AtomicBoolean loaded = new AtomicBoolean();
            long deadline = SystemClock.uptimeMillis() + 5000;
            while (!loaded.get() && SystemClock.uptimeMillis() < deadline) {
                scenario.onActivity(activity -> {
                    RecyclerView list = activity.findViewById(R.id.lv);
                    List<?> rows = ((BaseQuickAdapter<?, ?>) list.getAdapter()).getData();
                    if (rows.size() != Constants.page_num + 1) return;
                    for (Object row : rows) assertTrue(((FoodItemAndStandard) row).getSampleName().startsWith(prefix));
                    loaded.set(true);
                    activity.getOnBackPressedDispatcher().onBackPressed();
                });
                SystemClock.sleep(50);
            }
            assertTrue(loaded.get());
            awaitHint(scenario, original + samples.size());
            onView(withId(R.id.toolbar_back)).check(matches(isDisplayed()));
        } finally {
            dao.deleteInTx(samples);
        }
    }

    @Test
    public void projectAndSampleSearchKeepBothSelectedChannels() {
        FGGDTestItemDao projects = DBHelper.getFGGDTestItemDao(context);
        FoodItemAndStandardDao samples = DBHelper.getFoodItemAndStandardDao(context);
        long total = projects.count() + 2;
        String name = "UiTest" + System.nanoTime();
        FGGDTestItem project = new FGGDTestItem();
        project.setProject_name(name);
        project.setMethod("0");
        project.setUnique_testproject("test-123");
        FGGDTestItem other = new FGGDTestItem();
        other.setProject_name("Other");
        other.setMethod("0");
        FoodItemAndStandard sample = new FoodItemAndStandard();
        sample.setItemName(name);
        sample.setFoodPCode("test");
        sample.setSampleName("Sample456");
        sample.setCheckValueUnit("ug/kg");
        FoodItemAndStandard excluded = new FoodItemAndStandard();
        excluded.setItemName("Other");
        excluded.setSampleName("Sample456");
        MyAppLocation app = MyAppLocation.myAppLocation;
        SerialDataService original = app.mSerialDataService;
        SerialDataService fake = new SerialDataService();
        Detection_Record_FGGD_NC first = new Detection_Record_FGGD_NC();
        Detection_Record_FGGD_NC second = new Detection_Record_FGGD_NC();
        first.setGalleryNum(1);
        second.setGalleryNum(2);
        fake.mFGGDGalleryBeanList.add(first);
        fake.mFGGDGalleryBeanList.add(second);
        try {
            app.mSerialDataService = fake;
            projects.insertInTx(project, other);
            samples.insertInTx(sample, excluded);
            Intent choose = new Intent(context, ChoseProjectActivity.class).putExtra("from", "fggd").putExtra("index", 1);
            try (ActivityScenario<ChoseProjectActivity> scenario = ActivityScenario.launch(choose)) {
                awaitHint(scenario, total);
                onView(withId(R.id.cb_all)).perform(click());
                onView(withId(R.id.action_search)).perform(click());
                onView(withId(R.id.record_keyword)).perform(replaceText("no-match-938451"));
                awaitHint(scenario, 0);
                onView(withId(R.id.tv_empty)).check(matches(withText(R.string.selection_no_matches)));
                onView(withId(R.id.record_keyword)).perform(replaceText(name));
                awaitHint(scenario, 1);
                scenario.onActivity(activity -> {
                    RecyclerView list = activity.findViewById(R.id.recyclerView);
                    View hint = activity.findViewById(R.id.showpage);
                    touch(list, MotionEvent.ACTION_DOWN);
                    assertTrue(hint.isShown());
                    touch(list, MotionEvent.ACTION_CANCEL);
                    assertFalse(hint.isShown());
                });
                onView(withId(R.id.record_close_search)).perform(click());
                awaitHint(scenario, total);
                onView(withId(R.id.action_search)).perform(click());
                onView(withId(R.id.record_keyword)).perform(replaceText(name));
                awaitHint(scenario, 1);
                onView(withId(R.id.local_project)).perform(click());
            }
            assertEquals(name, first.getTest_project());
            assertEquals(first.getTest_project(), second.getTest_project());
            choose.setClass(context, ChoseSampleActivity.class);
            try (ActivityScenario<ChoseSampleActivity> scenario = ActivityScenario.launch(choose)) {
                awaitHint(scenario, 1);
                onView(withId(R.id.cb_all)).perform(click());
                onView(withId(R.id.action_search)).perform(click());
                scenario.onActivity(activity -> {
                    EditText input = activity.findViewById(R.id.record_keyword);
                    input.setText("no match");
                    input.onEditorAction(EditorInfo.IME_ACTION_SEARCH);
                });
                awaitHint(scenario, 0);
                onView(withId(R.id.tv_empty)).check(matches(withText(R.string.selection_no_matches)));
                onView(withId(R.id.record_keyword)).perform(replaceText("456"));
                awaitHint(scenario, 1);
                onView(withText("Sample456")).perform(click());
            }
            assertEquals("Sample456", first.getSamplename());
            assertEquals(first.getSamplename(), second.getSamplename());
            assertEquals("ug/kg", second.getCov_unit());
        } finally {
            app.mSerialDataService = original;
            projects.deleteInTx(project, other);
            samples.deleteInTx(sample, excluded);
        }
    }

    private void touch(View view, int action) {
        long now = SystemClock.uptimeMillis();
        MotionEvent event = MotionEvent.obtain(now, now, action, 5, 5, 0);
        view.dispatchTouchEvent(event);
        event.recycle();
    }

    private void awaitHint(ActivityScenario<?> scenario, long count) {
        AtomicBoolean ready = new AtomicBoolean();
        long deadline = SystemClock.uptimeMillis() + 5000;
        while (SystemClock.uptimeMillis() < deadline) {
            scenario.onActivity(activity -> {
                TextView hint = activity.findViewById(R.id.showpage);
                ready.set(PageCountHint.format(activity, count).contentEquals(hint.getText()));
            });
            if (ready.get()) return;
            SystemClock.sleep(50);
        }
        fail("Expected item count " + count);
    }
}
