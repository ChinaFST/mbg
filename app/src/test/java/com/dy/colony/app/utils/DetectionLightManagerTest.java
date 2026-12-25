package com.dy.colony.app.utils;

import org.junit.Test;

import java.util.Arrays;
import java.util.Collections;

import static com.dy.colony.app.utils.DetectionLightManager.highestPriority;
import static com.dy.colony.app.utils.DetectionLightManager.mapDecision;
import static com.dy.colony.app.utils.HandleLightController.LightState.*;
import static org.junit.Assert.*;

public class DetectionLightManagerTest {
    @Test
    public void recognizesActualDecisionsInBothLanguages() {
        assertEquals(OK, mapDecision("合格"));
        assertEquals(OK, mapDecision("Pass"));
        assertEquals(KEYI, mapDecision("可疑"));
        assertEquals(KEYI, mapDecision("Suspicious"));
        assertEquals(NG, mapDecision("不合格"));
        assertEquals(NG, mapDecision("Fail"));
        assertEquals(NG, mapDecision(" ng "));
        assertEquals(ERROR, mapDecision("无效"));
        assertEquals(ERROR, mapDecision("Invalid"));
        assertEquals(ERROR, mapDecision("错误"));
        assertEquals(ERROR, mapDecision("Error"));
    }

    @Test
    public void ignoresUnclassifiedResults() {
        for (String value : new String[]{null, "", "参考国标", "适量使用", "没有设置限量值，请自行判断",
                "新鲜米", "陈米", "陈化米", "Reference national standards", "Fresh rice"}) {
            assertNull(mapDecision(value));
        }
    }

    @Test
    public void priorityDoesNotDependOnCompletionOrder() {
        assertEquals(NG, highestPriority(Arrays.asList(NG, ERROR, KEYI, OK)));
        assertEquals(NG, highestPriority(Arrays.asList(OK, KEYI, ERROR, NG)));
        assertEquals(ERROR, highestPriority(Arrays.asList(KEYI, ERROR, OK)));
        assertEquals(KEYI, highestPriority(Arrays.asList(KEYI, OK)));
        assertEquals(OK, highestPriority(Collections.singleton(OK)));
        assertNull(highestPriority(Collections.emptyList()));
    }
}
