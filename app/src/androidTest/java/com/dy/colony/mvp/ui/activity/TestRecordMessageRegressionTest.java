package com.dy.colony.mvp.ui.activity;

import android.content.Context;
import android.content.Intent;
import android.content.res.Configuration;
import android.graphics.Bitmap;
import android.graphics.drawable.BitmapDrawable;
import android.os.Parcel;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.test.core.app.ActivityScenario;
import androidx.test.platform.app.InstrumentationRegistry;
import androidx.test.runner.AndroidJUnit4;

import com.dy.colony.R;
import com.dy.colony.app.utils.TestRecordDisplayUtils;
import com.dy.colony.greendao.DBHelper;
import com.dy.colony.greendao.beans.Detection_Record_FGGD_NC;
import com.dy.colony.greendao.daos.Detection_Record_FGGD_NCDao;
import com.dy.colony.language.LanguageUtils;
import com.dy.colony.language.MultiLanguage;
import com.dy.colony.language.SPUtil;
import com.google.zxing.BinaryBitmap;
import com.google.zxing.RGBLuminanceSource;
import com.google.zxing.common.HybridBinarizer;
import com.google.zxing.qrcode.QRCodeReader;

import org.junit.Test;
import org.junit.runner.RunWith;

import java.text.SimpleDateFormat;
import java.util.Locale;

import static androidx.test.espresso.Espresso.onView;
import static androidx.test.espresso.action.ViewActions.click;
import static androidx.test.espresso.action.ViewActions.replaceText;
import static androidx.test.espresso.matcher.RootMatchers.isDialog;
import static androidx.test.espresso.matcher.ViewMatchers.withId;
import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

@RunWith(AndroidJUnit4.class)
public class TestRecordMessageRegressionTest {
    private final Context app = InstrumentationRegistry.getInstrumentation().getTargetContext();

    private Context localized(Locale locale) {
        Configuration config = new Configuration(app.getResources().getConfiguration());
        config.setLocale(locale);
        return app.createConfigurationContext(config);
    }

    private Detection_Record_FGGD_NC record() {
        Detection_Record_FGGD_NC row = new Detection_Record_FGGD_NC();
        row.setTest_Moudle("胶体金");
        row.setTest_method("定性比色法 ");
        row.setTestresult("无效");
        row.setDecisionoutcome("无效");
        row.setSamplenum("000097236");
        row.setSerialNumber("00003");
        row.setSamplename("Water Spinach");
        row.setTest_project("Thiamethoxam");
        row.setGallery(101);
        row.setTestingtime(1700000000000L);
        row.setQrcode("CARD-01");
        row.setSampleplace("");
        return row;
    }

    private byte[] snapshot(Detection_Record_FGGD_NC row) {
        Parcel parcel = Parcel.obtain();
        try {
            row.writeToParcel(parcel, 0);
            return parcel.marshall();
        } finally {
            parcel.recycle();
        }
    }

    @Test
    public void qrKeepsOriginalFieldsAndSpacing() {
        Detection_Record_FGGD_NC row = record();
        for (String module : new String[]{"胶体金", "Colloidal Gold", "2", "分光光度"}) {
            row.setTest_Moudle(module);
            boolean card = module.equals(app.getString(R.string.JTJ_TestMoudle_P));
            String expected = app.getString(R.string.detect_result_split) + "\n"
                    + app.getString(R.string.testmoudle_colon) + module + "\n"
                    + app.getString(R.string.test_project_colon) + "Thiamethoxam \n"
                    + app.getString(R.string.test_method_colon) + "定性比色法 \n"
                    + app.getString(R.string.sample_number_colon) + "000097236\n"
                    + app.getString(R.string.serial_number_colon) + "00003\n"
                    + app.getString(R.string.sample_name_colon) + "Water Spinach\n"
                    + app.getString(R.string.channel_number_colon) + "1\n"
                    + app.getString(R.string.dilution_factor) + row.getDilutionratio() + "\n"
                    + app.getString(R.string.number_reaction_drops) + row.getEveryresponse() + "\n"
                    + app.getString(R.string.control_value_colon) + "-----\n"
                    + (card ? app.getString(R.string.code_testing_card) + "CARD-01\n" : "")
                    + app.getString(R.string.test_result_colon) + "无效\n"
                    + app.getString(R.string.limit_value_colon) + "---------------\n"
                    + app.getString(R.string.judgment_result_colon) + "无效\n"
                    + app.getString(R.string.sample_origin_colon) + "\n"
                    + app.getString(R.string.inspectors_colon) + "-----\n"
                    + app.getString(card ? R.string.reading_time_colon : R.string.detect_time_colon)
                    + new SimpleDateFormat("yyyy-MM-dd HH:mm:ss").format(row.getTestingtime()) + "\n"
                    + app.getString(R.string.testing_locations_colon) + "-----\n"
                    + app.getString(R.string.longitude_colon) + "0.0\n"
                    + app.getString(R.string.latitude_colon) + "0.0\n";
            assertEquals(expected, row.toMyString());
        }
    }

    @Test
    public void detailsFollowLocaleInBothDirections() {
        Context en = localized(Locale.ENGLISH);
        Context zh = localized(Locale.SIMPLIFIED_CHINESE);
        Detection_Record_FGGD_NC row = record();
        byte[] original = snapshot(row);
        String qr = row.toMyString();
        String chinese = details(zh, row);
        String english = details(en, row);
        assertTrue(english.contains("Colloidal Gold"));
        assertTrue(english.contains("Qualitative colorimetry"));
        assertTrue(english.contains(en.getString(R.string.test_result_colon) + "Invalid\n"));
        assertTrue(english.contains(en.getString(R.string.judgment_result_colon) + "Invalid\n"));
        assertTrue(english.contains(en.getString(R.string.code_testing_card) + "CARD-01\n"));
        assertTrue(english.contains(en.getString(R.string.reading_time_colon)));
        assertTrue(english.contains("Limit Value:"));
        assertFalse(english.contains("无效"));
        assertEquals(chinese, details(zh, row));
        assertEquals(qr, row.toMyString());
        assertArrayEquals(original, snapshot(row));

        row.setTest_Moudle("Colloidal Gold");
        row.setTest_method("Qualitative line elimination method Qualitative colorimetry ");
        row.setTestresult("PositiveInvalid");
        row.setDecisionoutcome("Fail");
        row.setSamplename("Invalid custom");
        row.setTest_project("Positive");
        String reverse = details(zh, row);
        assertTrue(reverse.contains("胶体金"));
        assertTrue(reverse.contains("定性消线法 定性比色法"));
        assertTrue(reverse.contains("阳性无效"));
        assertTrue(reverse.contains("不合格"));
        assertTrue(reverse.contains("Invalid custom"));
        assertTrue(reverse.contains("Positive"));
    }

    private String details(Context context, Detection_Record_FGGD_NC row) {
        return row.toDisplayString(context, TestRecordDisplayUtils.method(context, row.getTest_method()));
    }

    @Test
    public void methodsUnitsAndUnknownValuesArePreserved() {
        Context zh = localized(Locale.SIMPLIFIED_CHINESE);
        Context en = localized(Locale.ENGLISH);
        Detection_Record_FGGD_NC row = record();
        row.setTest_Moudle("1");
        row.setCov_unit("ug/kg");
        row.setTestresult("1.25");
        row.setDecisionoutcome("适量使用");
        String[] names = {"抑制率法", "标准曲线法", "动力学法", "系数法"};
        for (int i = 0; i < names.length; i++) {
            row.setTest_method(String.valueOf(i));
            assertTrue(details(zh, row).contains(names[i]));
            String method = TestRecordDisplayUtils.method(en, names[i]);
            assertEquals(names[i], TestRecordDisplayUtils.method(zh, method));
            assertTrue(details(en, row).contains(method));
        }
        assertTrue(details(en, row).contains("Spectrophotometry"));
        assertTrue(details(en, row).contains("Use in appropriate amounts"));
        assertTrue(details(en, row).contains("1.25ug/kg\n"));
        assertFalse(details(en, row).contains("CARD-01"));
        row.setTestresult("1.25ug/kg");
        row.setTest_method("定性比色法 自定义 ");
        row.setDecisionoutcome("Invalid custom");
        assertTrue(details(en, row).contains("定性比色法 自定义 \n"));
        assertTrue(details(zh, row).contains("Invalid custom"));
        assertFalse(details(zh, row).contains("ug/kgug/kg"));
        row.setTest_Moudle("2");
        assertTrue(details(en, row).contains("Colloidal Gold"));
        assertTrue(details(en, row).contains("CARD-01"));
    }

    @Test
    public void switchingLanguageKeepsLongMethodVisibleAndQrReadable() throws Exception {
        int original = SPUtil.getInstance(app).getSelectLanguage();
        Detection_Record_FGGD_NC row = record();
        row.setTest_method("定性消线法 ");
        try {
            for (int language : new int[]{LanguageUtils.LANGUAGE_CHINESE, LanguageUtils.LANGUAGE_ENGLISH}) {
                setLanguage(language);
                Intent intent = new Intent(app, TestRecordMessageActivity.class).putExtra("data", row);
                Bitmap[] qr = new Bitmap[1];
                try (ActivityScenario<TestRecordMessageActivity> screen = ActivityScenario.launch(intent)) {
                    screen.onActivity(activity -> {
                        String method = language == LanguageUtils.LANGUAGE_ENGLISH
                                ? "Qualitative line elimination method" : "定性消线法";
                        assertEquals(activity.getString(R.string.TestRecordMessageActivity),
                                activity.mToolbarTitle.getText().toString());
                        TextView button = activity.mTestmethod;
                        assertTrue(button.getText().toString().endsWith(method));
                        assertTrue(button.getLayout().getHeight() <= button.getHeight()
                                - button.getCompoundPaddingTop() - button.getCompoundPaddingBottom());
                        assertTrue(activity.mTextView_Qrcode.getText().toString().contains(method));
                        ImageView image = (ImageView) activity.mGroupmessage.getChildAt(0);
                        qr[0] = ((BitmapDrawable) image.getDrawable()).getBitmap();
                    });
                    int w = qr[0].getWidth(), h = qr[0].getHeight();
                    int[] pixels = new int[w * h];
                    qr[0].getPixels(pixels, 0, w, 0, 0, w, h);
                    BinaryBitmap bitmap = new BinaryBitmap(new HybridBinarizer(new RGBLuminanceSource(w, h, pixels)));
                    assertEquals(row.toMyString(), new QRCodeReader().decode(bitmap).getText());
                }
            }
        } finally {
            setLanguage(original);
        }
    }

    private void setLanguage(int language) {
        InstrumentationRegistry.getInstrumentation().runOnMainSync(() -> {
            LanguageUtils.saveSelectLanguage(app, language);
            MultiLanguage.setApplicationLanguage(app);
        });
    }

    @Test
    public void editOnlyWritesChangedColumnAndRefreshesCurrentPanel() {
        Detection_Record_FGGD_NCDao dao = DBHelper.getDetection_Record_FGGD_NCDao(app);
        Detection_Record_FGGD_NC row = record();
        dao.insert(row);
        Intent intent = new Intent(app, TestRecordMessageActivity.class).putExtra("data", row);
        try (ActivityScenario<TestRecordMessageActivity> screen = ActivityScenario.launch(intent)) {
            Detection_Record_FGGD_NC expected = DBHelper.getDetection_Record_FGGD_NCDao(app).load(row.getId());
            screen.onActivity(activity -> {
                String method = activity.getString(R.string.method_bise);
                assertTrue(activity.mTestmethod.getText().toString().endsWith(method));
                assertTrue(activity.mTextView_Qrcode.getText().toString().contains(method));
                activity.mTestmethod.performClick();
                assertEquals(method, ((TextView) activity.mGroupmessage.getChildAt(0)).getText().toString());
                activity.mTestresult.performClick();
                activity.mToolbarTitle.performLongClick();
            });
            onView(withId(R.id.result)).inRoot(isDialog()).perform(replaceText("Positive"));
            onView(withId(android.R.id.button1)).inRoot(isDialog()).perform(click());
            screen.onActivity(activity -> {
                String positive = activity.getString(R.string.yang);
                assertTrue(activity.mTestresult.isChecked());
                assertTrue(activity.mTestresult.getText().toString().endsWith(positive));
                TextView panel = (TextView) activity.mGroupmessage.getChildAt(0);
                assertTrue(panel.getText().toString().contains(positive));
                activity.mQrcode.performClick();
                assertTrue(activity.mTextView_Qrcode.getText().toString().contains(positive));
            });
            Detection_Record_FGGD_NC stored = DBHelper.getDetection_Record_FGGD_NCDao(app).load(row.getId());
            expected.setTestresult("Positive");
            assertArrayEquals(snapshot(expected), snapshot(stored));
        } finally {
            dao.delete(row);
        }
    }

    @Test
    public void formattingNeverChangesParcelFields() {
        for (int channel : new int[]{21, 101, 102, 41}) {
            Detection_Record_FGGD_NC row = record();
            row.setGallery(channel);
            byte[] before = snapshot(row);
            String qr = row.toMyString();
            details(localized(Locale.ENGLISH), row);
            details(localized(Locale.SIMPLIFIED_CHINESE), row);
            assertEquals(qr, row.toMyString());
            assertArrayEquals(before, snapshot(row));
        }
    }
}
