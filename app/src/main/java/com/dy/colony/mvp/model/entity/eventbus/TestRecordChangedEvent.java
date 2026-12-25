package com.dy.colony.mvp.model.entity.eventbus;

import org.greenrobot.eventbus.EventBus;

/** 成功增删记录后通知列表重新查询，不传递仍在使用的通道对象。 */
public final class TestRecordChangedEvent {
    private TestRecordChangedEvent() {}

    public static void post() {
        EventBus.getDefault().post(new TestRecordChangedEvent());
    }
}
