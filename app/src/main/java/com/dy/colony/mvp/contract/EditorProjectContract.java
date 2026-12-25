package com.dy.colony.mvp.contract;

import android.app.Activity;

import com.dy.colony.mvp.model.entity.OutMoudle;
import com.dy.colony.mvp.model.entity.base.BaseProjectMessage;
import com.dy.colony.mvp.model.entity.UpdateFileMessage;
import com.jess.arms.mvp.IView;
import com.jess.arms.mvp.IModel;

import java.io.File;
import java.util.List;

import io.reactivex.Observable;

public interface EditorProjectContract {
    //对于经常使用的关于UI的方法可以定义到IView中,如显示隐藏进度条,和显示文字消息
    interface View extends IView {
        Activity getActivity();

        void showSportDialog(String title);

        void hideSportDialog();

        void RefreshList();

        void showProjects(List<? extends BaseProjectMessage> projects);


    }

    //Model层定义接口,外部只需关心Model返回的数据,无需关心内部细节,即是否使用缓存
    interface Model extends IModel {

        Observable<List<? extends BaseProjectMessage>> getProjects(String from, String keyword);

        Observable<List<OutMoudle>> getFGGDJXLs();

        Observable<List<OutMoudle>> getJTJJXLs();


    }
}