package com.dy.colony.mvp.presenter;

import android.util.Pair;

import com.chad.library.adapter.base.BaseQuickAdapter;
import com.dy.colony.Constants;
import com.dy.colony.R;
import com.dy.colony.mvp.ui.widget.SelectionEmptyView;
import com.dy.colony.greendao.DBHelper;
import com.dy.colony.greendao.beans.FoodItemAndStandard;
import com.dy.colony.greendao.daos.FoodItemAndStandardDao;
import com.dy.colony.mvp.contract.SampleListView;
import com.dy.colony.mvp.model.entity.base.BaseSampleMessage;
import com.dy.colony.mvp.ui.widget.PageCountHint;
import com.jess.arms.utils.RxLifecycleUtils;

import org.greenrobot.greendao.query.QueryBuilder;

import java.util.List;

import javax.inject.Inject;

import io.reactivex.Observable;
import io.reactivex.android.schedulers.AndroidSchedulers;
import io.reactivex.disposables.SerialDisposable;
import io.reactivex.schedulers.Schedulers;
import me.jessyan.rxerrorhandler.core.RxErrorHandler;
import me.jessyan.rxerrorhandler.handler.ErrorHandleSubscriber;

/** 样品选择和样品管理共用查询条件与分页，各自的 Model 保留排序规则。 */
final class SampleListPager {
    interface Loader {
        Observable<List<? extends BaseSampleMessage>> load(int page, int size,
                QueryBuilder<? extends BaseSampleMessage> query);
    }

    private final SerialDisposable current = new SerialDisposable();
    private final RxErrorHandler errorHandler;
    private int nextPage;

    @Inject
    SampleListPager(RxErrorHandler errorHandler) {
        this.errorHandler = errorHandler;
    }

    void load(SampleListView view, BaseQuickAdapter<BaseSampleMessage, ?> adapter,
              String project, String keyword, boolean refresh, Loader loader) {
        current.set(null);
        int page = refresh ? 0 : nextPage;
        QueryBuilder<FoodItemAndStandard> query = DBHelper.getFoodItemAndStandardDao(view.getActivity()).queryBuilder();
        if (!project.isEmpty()) query.where(FoodItemAndStandardDao.Properties.ItemName.like(project));
        if (!keyword.isEmpty()) {
            String like = "%" + keyword + "%";
            if (project.isEmpty()) {
                query.whereOr(FoodItemAndStandardDao.Properties.SampleName.like(like),
                        FoodItemAndStandardDao.Properties.StandardName.like(like),
                        FoodItemAndStandardDao.Properties.ItemName.like(like));
            } else {
                query.whereOr(FoodItemAndStandardDao.Properties.SampleName.like(like),
                        FoodItemAndStandardDao.Properties.StandardName.like(like));
            }
        }
        if (refresh) {
            SelectionEmptyView.show(adapter, R.string.loading);
            view.showLoading();
            view.sethasLoadedAllItemsfase();
            adapter.removeAllFooterView();
        } else {
            view.startLoadMore();
        }
        loader.load(page, Constants.page_num, query)
                .subscribeOn(Schedulers.io())
                .map(rows -> Pair.<List<? extends BaseSampleMessage>, Long>create(rows, query.count()))
                .observeOn(AndroidSchedulers.mainThread())
                .compose(RxLifecycleUtils.bindToLifecycle(view))
                .doOnError(error -> {
                    if (refresh) {
                        adapter.getData().clear();
                        SelectionEmptyView.show(adapter, R.string.selection_load_failed);
                        adapter.notifyDataSetChanged();
                        view.sethasLoadedAllItemstrue();
                        view.setShowPgeText(PageCountHint.format(view.getActivity(), 0));
                    }
                })
                .doFinally(() -> {
                    if (refresh) view.hideLoading();
                    else view.endLoadMore();
                })
                .doOnSubscribe(current::set)
                .subscribe(new ErrorHandleSubscriber<Pair<List<? extends BaseSampleMessage>, Long>>(errorHandler) {
                    @Override
                    public void onNext(Pair<List<? extends BaseSampleMessage>, Long> result) {
                        nextPage = page + 1;
                        List<BaseSampleMessage> data = adapter.getData();
                        if (refresh) {
                            data.clear();
                            SelectionEmptyView.completed(adapter, !keyword.isEmpty());
                        }
                        int start = data.size();
                        data.addAll(result.first);
                        if (refresh) adapter.notifyDataSetChanged();
                        else if (!result.first.isEmpty()) adapter.notifyItemRangeInserted(start, result.first.size());
                        if (data.size() >= result.second || result.first.size() < Constants.page_num) {
                            view.sethasLoadedAllItemstrue();
                        }
                        view.setShowPgeText(PageCountHint.format(view.getActivity(), result.second));
                    }
                });
    }

    void dispose() {
        current.dispose();
    }
}
