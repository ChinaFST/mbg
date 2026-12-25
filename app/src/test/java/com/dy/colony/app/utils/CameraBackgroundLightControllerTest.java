package com.dy.colony.app.utils;

import org.junit.Test;

import static org.junit.Assert.assertArrayEquals;

public class CameraBackgroundLightControllerTest {
    @Test
    public void buildPacketCreatesValidOffRequest() {
        assertArrayEquals(new byte[]{0x7E, 0x14, 0x01, 0x00, 0x00, 0x70, (byte) 0xAA},
                CameraBackgroundLightController.buildPacket(false));
    }

    @Test
    public void buildPacketCreatesValidOnRequest() {
        assertArrayEquals(new byte[]{0x7E, 0x14, 0x01, 0x00, 0x01, 0x41, (byte) 0xAA},
                CameraBackgroundLightController.buildPacket(true));
    }
}
