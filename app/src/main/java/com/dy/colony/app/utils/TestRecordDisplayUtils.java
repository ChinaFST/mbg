package com.dy.colony.app.utils;

import android.content.Context;

import com.dy.colony.R;
import com.dy.colony.greendao.beans.Detection_Record_FGGD_NC;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.regex.Pattern;

/** 历史记录保存的是检测当时的文字。只在读取时识别，不回写实体。 */
public final class TestRecordDisplayUtils {
    private TestRecordDisplayUtils() {}

    public static final List<String> GOLD = aliases("胶体金", "Colloidal Gold", "2");
    public static final List<String> SPECTRO = aliases("分光光度", "Spectrophotometry", "1");
    public static final List<String> PASS = aliases("合格", "Pass");
    public static final List<String> FAIL = aliases("不合格", "Fail");

    private static final Pattern NUMBER = Pattern.compile("[+-]?[0-9]+(?:[.,][0-9]+)?");

    private enum Label {
        INVALID(R.string.txt_invalid, "无效", "Invalid"),
        NEGATIVE(R.string.yin, "阴性", "Negative"),
        POSITIVE(R.string.yang, "阳性", "Positive"),
        SUSPICIOUS(R.string.keyi, "可疑", "Suspicious"),
        PASSED(R.string.ok, PASS),
        FAILED(R.string.ng, FAIL),
        REFERENCE(R.string.reference_national_standards, "参考国标", "Reference national standards"),
        FRESH(R.string.Fresh_rice, "新鲜米", "Fresh rice"),
        OLD(R.string.Chen_Mi, "陈米", "Chen Mi"),
        AGED(R.string.Aged_rice, "陈化米", "Aged rice");

        final int text;
        final List<String> values;

        Label(int text, String zh, String en) {
            this(text, Arrays.asList(zh, en));
        }

        Label(int text, List<String> values) {
            this.text = text;
            this.values = values;
        }
    }

    private static List<String> aliases(String... values) {
        return Collections.unmodifiableList(Arrays.asList(values));
    }

    private static boolean matches(List<String> aliases, String value) {
        if (value == null) return false;
        for (String alias : aliases) {
            if (alias.equalsIgnoreCase(value.trim())) return true;
        }
        return false;
    }

    public static boolean isColloidalGold(String module) {
        return matches(GOLD, module);
    }

    public static boolean isSpectrophotometry(String module) {
        return matches(SPECTRO, module);
    }

    public static String module(Context context, String value) {
        if (isColloidalGold(value)) return context.getString(R.string.JTJ_TestMoudle_P);
        if (isSpectrophotometry(value)) return context.getString(R.string.FGGD_TestMoudle);
        return value;
    }

    private enum Method {
        INHIBITION(R.string.mothod1, "0", "抑制率法", "Inhibition rate method"),
        STANDARD(R.string.mothod2, "1", "标准曲线法", "Standard curve method"),
        KINETIC(R.string.mothod3, "2", "动力学法", "Kinetic method"),
        COEFFICIENT(R.string.mothod4, "3", "系数法", "Coefficient method"),
        LINE(R.string.method_xiaoxian, "定性消线法", "Qualitative line elimination method"),
        COLOR(R.string.method_bise, "定性比色法", "Qualitative colorimetry");

        final int text;
        final List<String> values;

        Method(int text, String... values) {
            this.text = text;
            this.values = aliases(values);
        }
    }

    public static String method(Context context, String value) {
        // 多联卡以空格拼接方法名，英文方法名内部也有空格。
        String input = value.trim();
        StringBuilder result = new StringBuilder();
        while (!input.isEmpty()) {
            int length = 0;
            for (Method method : Method.values()) {
                for (String alias : method.values) {
                    if (input.regionMatches(true, 0, alias, 0, alias.length())
                            && (input.length() == alias.length() || input.charAt(alias.length()) == ' ')) {
                        if (result.length() > 0) result.append(' ');
                        result.append(context.getString(method.text));
                        length = alias.length();
                        break;
                    }
                }
                if (length > 0) break;
            }
            if (length == 0) return value;
            input = input.substring(length).trim();
        }
        return result.toString();
    }

    public static String decision(Context context, String value) {
        String input = value.trim();
        if ("适量使用".equals(input) || "Use in appropriate amounts".equalsIgnoreCase(input)) {
            return context.getString(R.string.use_appropriate);
        }
        if ("没有设置限量值，请自行判断".equals(input)
                || "No limit has been set; please determine the quantity yourself.".equalsIgnoreCase(input)) {
            return context.getString(R.string.no_limit_set);
        }
        return localize(context, value);
    }

    public static String result(Context context, Detection_Record_FGGD_NC record) {
        String value = record.getTestresult();
        if (isSpectrophotometry(record.getTest_Moudle()) && NUMBER.matcher(value.trim()).matches()) {
            return value + record.getCov_unit();
        }
        return localize(context, value);
    }

    public static String localize(Context context, String value) {
        String input = value.trim();
        // 多联卡可能连续写入多个结果，仅完整匹配时转换。
        StringBuilder result = new StringBuilder();
        int offset = 0;
        while (offset < input.length()) {
            int start = offset;
            for (Label label : Label.values()) {
                for (String alias : label.values) {
                    if (input.regionMatches(true, offset, alias, 0, alias.length())) {
                        result.append(context.getString(label.text));
                        offset += alias.length();
                        break;
                    }
                }
                if (offset != start) break;
            }
            if (offset == start) return value;
        }
        return result.toString();
    }

    public static int decisionIcon(String decision) {
        if (matches(PASS, decision) || matches(Label.NEGATIVE.values, decision)) return R.drawable.ic_ok;
        if (matches(FAIL, decision) || matches(Label.POSITIVE.values, decision)) return R.drawable.ic_not_ok;
        if (matches(Label.SUSPICIOUS.values, decision)) return R.drawable.keyi;
        return 0;
    }
}
