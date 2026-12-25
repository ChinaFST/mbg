package com.dy.colony.mvp.ui.fragment;

import android.content.Context;
import android.content.Intent;
import android.os.SystemClock;
import android.view.inputmethod.EditorInfo;
import android.widget.Spinner;
import android.widget.TextView;

import androidx.lifecycle.Lifecycle;
import androidx.test.core.app.ActivityScenario;
import androidx.test.platform.app.InstrumentationRegistry;
import androidx.test.runner.AndroidJUnit4;
import androidx.fragment.app.Fragment;

import com.dy.colony.Constants;
import com.dy.colony.R;
import com.dy.colony.greendao.DBHelper;
import com.dy.colony.greendao.beans.Detection_Record_FGGD_NC;
import com.dy.colony.greendao.daos.Detection_Record_FGGD_NCDao;
import com.dy.colony.language.LanguageUtils;
import com.dy.colony.language.MultiLanguage;
import com.dy.colony.language.SPUtil;
import com.dy.colony.mvp.model.entity.eventbus.TestRecordChangedEvent;
import com.dy.colony.mvp.ui.activity.HomeActivity;

import org.junit.Test;
import org.junit.runner.RunWith;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;

import static androidx.test.espresso.Espresso.onView;
import static androidx.test.espresso.action.ViewActions.click;
import static androidx.test.espresso.assertion.ViewAssertions.matches;
import static androidx.test.espresso.matcher.RootMatchers.isDialog;
import static androidx.test.espresso.matcher.ViewMatchers.isDisplayed;
import static androidx.test.espresso.matcher.ViewMatchers.withId;
import static androidx.test.espresso.matcher.ViewMatchers.withText;
import static org.junit.Assert.*;
import static org.junit.Assume.assumeTrue;

@RunWith(AndroidJUnit4.class)
public class HomeRegressionTest {
    private final Context context = InstrumentationRegistry.getInstrumentation().getTargetContext();

    private ActivityScenario<HomeActivity> launch(int tab) {
        return ActivityScenario.launch(new Intent(context, HomeActivity.class)
                .putExtra("select_tab", tab).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
    }

    @Test
    public void historicalGoldRecordsKeepTheirOriginalValuesAndFilterAcrossLanguages() {
        Detection_Record_FGGD_NCDao dao = DBHelper.getDetection_Record_FGGD_NCDao(context);
        assumeTrue("Use an empty test database", dao.count() == 0);
        Detection_Record_FGGD_NC invalid = sample("invalid", R.string.JTJ_TestMoudle_P);
        invalid.setTest_Moudle("Colloidal Gold");
        invalid.setTestresult("Invalid");
        invalid.setCov_unit("ug/kg");
        invalid.setDecisionoutcome("Invalid");
        Detection_Record_FGGD_NC failed = sample("positive", R.string.JTJ_TestMoudle_P);
        failed.setTest_Moudle("胶体金");
        failed.setTestresult("阳性");
        failed.setDecisionoutcome("不合格");
        dao.insertInTx(invalid, failed);
        try (ActivityScenario<HomeActivity> scenario = launch(1)) {
            awaitCount(scenario, 2);
            scenario.onActivity(home -> ((Spinner) home.findViewById(R.id.test_result)).setSelection(3));
            awaitCount(scenario, 1);
            onView(withText(context.getString(R.string.txt_invalid))).check(matches(isDisplayed()));
            scenario.onActivity(home -> {
                assertEquals(invalid.getId(), records(home).mAdapter.getData().get(0).getId());
                ((Spinner) home.findViewById(R.id.test_result)).setSelection(0);
                ((Spinner) home.findViewById(R.id.test_moudle)).setSelection(2);
            });
            awaitCount(scenario, 2);
            onView(withText(context.getString(R.string.yang))).check(matches(isDisplayed()));
            assertEquals("Invalid", dao.load(invalid.getId()).getTestresult());
            assertEquals("ug/kg", dao.load(invalid.getId()).getCov_unit());
        } finally {
            dao.deleteInTx(invalid, failed);
        }
    }

    @Test
    public void closeSearchRestoresFilteredRecords() {
        Detection_Record_FGGD_NCDao dao = DBHelper.getDetection_Record_FGGD_NCDao(context);
        assumeTrue("Use an empty test database", dao.count() == 0);
        Detection_Record_FGGD_NC match = sample("123", R.string.FGGD_TestMoudle);
        Detection_Record_FGGD_NC other = sample("other", R.string.FGGD_TestMoudle);
        Detection_Record_FGGD_NC excluded = sample("123", R.string.JTJ_TestMoudle_P);
        dao.insertInTx(match, other, excluded);
        try (ActivityScenario<HomeActivity> scenario = launch(1)) {
            awaitCount(scenario, 3);
            scenario.onActivity(home -> ((Spinner) home.findViewById(R.id.test_moudle)).setSelection(1));
            awaitCount(scenario, 2);
            onView(withId(R.id.action_search)).perform(click());
            scenario.onActivity(home -> records(home).mKeywordInput.setText("123"));
            awaitCount(scenario, 1);
            scenario.onActivity(home -> {
                TestRecordFragment fragment = records(home);
                assertEquals(match.getId(), fragment.mAdapter.getData().get(0).getId());
                fragment.mKeywordInput.setText("no-match");
                fragment.mKeywordInput.onEditorAction(EditorInfo.IME_ACTION_SEARCH);
            });
            awaitCount(scenario, 0);
            scenario.onActivity(home -> {
                TestRecordFragment fragment = records(home);
                assertTrue(fragment.mSearchBar.isShown());
                fragment.mKeywordInput.setText("123");
                home.findViewById(R.id.record_close_search).performClick();
            });
            SystemClock.sleep(400);
            awaitCount(scenario, 2);
            scenario.onActivity(home -> {
                TestRecordFragment fragment = records(home);
                assertFalse(fragment.mSearchBar.isShown());
                assertTrue(fragment.mToolbarTitle.isShown());
                assertEquals("", fragment.mKeywordInput.getText().toString());
                assertEquals(1, fragment.mTestMoudle.getSelectedItemPosition());
            });
        } finally {
            dao.deleteInTx(match, other, excluded);
        }
    }

    @Test
    public void recordEventsRefreshHiddenAndVisibleTabWithCurrentFilters() {
        Detection_Record_FGGD_NCDao dao = DBHelper.getDetection_Record_FGGD_NCDao(context);
        assumeTrue("Use an empty test database", dao.count() == 0);
        Detection_Record_FGGD_NC gold = sample("123", R.string.JTJ_TestMoudle_P);
        Detection_Record_FGGD_NC other = sample("other", R.string.JTJ_TestMoudle_P);
        Detection_Record_FGGD_NC spectral = sample("123", R.string.FGGD_TestMoudle);
        try (ActivityScenario<HomeActivity> scenario = launch(1)) {
            awaitCount(scenario, 0);
            onView(withId(R.id.nav_main)).perform(click());
            dao.insert(gold);
            TestRecordChangedEvent.post();
            onView(withId(R.id.nav_record)).perform(click());
            awaitCount(scenario, 1);
            onView(withId(R.id.action_search)).perform(click());
            scenario.onActivity(home -> {
                records(home).mKeywordInput.setText("123");
                records(home).mKeywordInput.onEditorAction(EditorInfo.IME_ACTION_SEARCH);
            });
            dao.insertInTx(other, spectral);
            TestRecordChangedEvent.post();
            TestRecordChangedEvent.post();
            awaitCount(scenario, 2);
            scenario.onActivity(home -> assertEquals("123", records(home).mKeywordInput.getText().toString()));
            scenario.moveToState(Lifecycle.State.CREATED);
            dao.delete(spectral);
            TestRecordChangedEvent.post();
            scenario.moveToState(Lifecycle.State.RESUMED);
            awaitCount(scenario, 1);
            scenario.onActivity(home -> assertEquals(gold.getId(), records(home).mAdapter.getData().get(0).getId()));
        } finally {
            if (gold.getId() != null) dao.delete(gold);
            if (other.getId() != null) dao.delete(other);
            if (spectral.getId() != null) dao.delete(spectral);
        }
    }

    @Test
    public void pagingAndRefreshKeepKeywordAndResultFilter() {
        Detection_Record_FGGD_NCDao dao = DBHelper.getDetection_Record_FGGD_NCDao(context);
        assumeTrue("Use an empty test database", dao.count() == 0);
        List<Detection_Record_FGGD_NC> data = new ArrayList<>();
        for (int i = 0; i <= Constants.page_num; i++) {
            data.add(sample("abc" + i, R.string.FGGD_TestMoudle));
        }
        data.add(sample("other", R.string.FGGD_TestMoudle));
        Detection_Record_FGGD_NC failed = sample("abc", R.string.JTJ_TestMoudle_P);
        failed.setDecisionoutcome(context.getString(R.string.ng));
        data.add(failed);
        dao.insertInTx(data);
        try (ActivityScenario<HomeActivity> scenario = launch(1)) {
            awaitCount(scenario, Constants.page_num);
            onView(withId(R.id.action_search)).perform(click());
            scenario.onActivity(home -> {
                TestRecordFragment fragment = records(home);
                fragment.mTestResult.setSelection(1);
                fragment.mKeywordInput.setText("abc");
                fragment.mKeywordInput.onEditorAction(EditorInfo.IME_ACTION_SEARCH);
            });
            awaitCount(scenario, Constants.page_num);
            scenario.onActivity(home -> records(home).mRecyclerView.scrollToPosition(Constants.page_num - 1));
            awaitCount(scenario, Constants.page_num + 1);
            scenario.onActivity(home -> {
                TestRecordFragment fragment = records(home);
                for (Detection_Record_FGGD_NC item : fragment.mAdapter.getData()) {
                    assertTrue(item.getSamplename().startsWith("abc"));
                    assertEquals(context.getString(R.string.ok), item.getDecisionoutcome());
                }
                fragment.mRecyclerView.scrollToPosition(0);
                fragment.onRefresh();
            });
            awaitCount(scenario, Constants.page_num);
        } finally {
            dao.deleteInTx(data);
        }
    }

    private Detection_Record_FGGD_NC sample(String name, int module) {
        Detection_Record_FGGD_NC item = new Detection_Record_FGGD_NC();
        item.setSamplename(name);
        item.setTestingtime(System.currentTimeMillis());
        item.setTest_Moudle(context.getString(module));
        item.setDecisionoutcome(context.getString(R.string.ok));
        return item;
    }

    private TestRecordFragment records(HomeActivity home) {
        return (TestRecordFragment) home.getSupportFragmentManager().findFragmentByTag("test_record");
    }

    private void awaitCount(ActivityScenario<HomeActivity> scenario, int expected) {
        AtomicBoolean ready = new AtomicBoolean();
        long deadline = SystemClock.uptimeMillis() + 5000;
        while (SystemClock.uptimeMillis() < deadline) {
            scenario.onActivity(home -> {
                TestRecordFragment fragment = records(home);
                ready.set(fragment != null && !fragment.mSwipeRefreshLayout.isRefreshing()
                        && fragment.mAdapter.getData().size() == expected);
            });
            if (ready.get()) return;
            SystemClock.sleep(50);
        }
        fail("Expected " + expected + " records");
    }

    @Test
    public void languageSwitchPreservesTabAndFragments() {
        int original = SPUtil.getInstance(context).getSelectLanguage();
        try (ActivityScenario<HomeActivity> scenario = launch(0)) {
            onView(withId(R.id.nav_record)).perform(click());
            scenario.onActivity(home -> {
                TestRecordFragment record = records(home);
                record.mTestMoudle.setSelection(1);
                record.mKeywordInput.setText("123");
                record.mKeywordInput.onEditorAction(EditorInfo.IME_ACTION_SEARCH);
            });
            onView(withId(R.id.nav_settings)).perform(click());
            AtomicReference<HomeActivity> activity = new AtomicReference<>();
            AtomicReference<Object> token = new AtomicReference<>();
            List<Fragment> fragments = new ArrayList<>();
            scenario.onActivity(home -> {
                activity.set(home);
                token.set(home.getWindow().getDecorView().getWindowToken());
                fragments.addAll(home.getSupportFragmentManager().getFragments());
                assertEquals(3, fragments.size());
            });
            int[] options = {R.string.follow_system, R.string.simplified_chinese, R.string.english};
            int[] choices = {0, 1, 2, 0, 2, 1, 2, 1, 2, 1, 2, 1, 0};
            for (int choice : choices) {
                choose(options[choice]);
                onView(withId(R.id.tv_language_value)).check(matches(withText(options[choice])));
                scenario.onActivity(home -> {
                    assertSame(activity.get(), home);
                    assertSame(token.get(), home.getWindow().getDecorView().getWindowToken());
                    assertEquals(fragments, home.getSupportFragmentManager().getFragments());
                    assertTrue(home.findViewById(R.id.nav_settings).isSelected());
                    assertEquals(choice, SPUtil.getInstance(context).getSelectLanguage());
                    if (choice != LanguageUtils.LANGUAGE_AUTO) {
                        assertEquals(choice == LanguageUtils.LANGUAGE_CHINESE ? "设置" : "Settings",
                                home.getString(R.string.settings));
                    }
                    assertEquals(home.getString(R.string.settings), context.getString(R.string.settings));
                    assertEquals(home.getString(R.string.settings), home.<TextView>findViewById(R.id.label_nav_settings).getText().toString());
                    assertEquals(home.getString(R.string.start_test), home.<TextView>findViewById(R.id.label_start_test).getText().toString());
                    assertEquals(home.getString(R.string.language_setting), home.<TextView>findViewById(R.id.label_language).getText().toString());
                    TestRecordFragment record = records(home);
                    assertEquals(home.getString(R.string.test_record), record.mToolbarTitle.getText().toString());
                    assertEquals("123", record.mKeywordInput.getText().toString());
                    assertEquals(1, record.mTestMoudle.getSelectedItemPosition());
                    assertEquals(home.getResources().getStringArray(R.array.moudles)[1], record.mTestMoudle.getSelectedItem());
                });
            }
        } finally {
            InstrumentationRegistry.getInstrumentation().runOnMainSync(() -> {
                LanguageUtils.saveSelectLanguage(context, original);
                MultiLanguage.setApplicationLanguage(context);
            });
        }
    }

    private void choose(int option) {
        onView(withId(R.id.cv_language_setting)).perform(click());
        onView(withText(option)).inRoot(isDialog()).perform(click());
    }
}
