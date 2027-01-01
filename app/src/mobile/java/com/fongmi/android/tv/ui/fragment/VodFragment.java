package com.fongmi.android.tv.ui.fragment;

import android.Manifest;
import android.app.Activity;
import android.content.Intent;
import android.graphics.Rect;
import android.graphics.drawable.Drawable;
import android.text.TextUtils;
import android.view.GestureDetector;
import android.view.LayoutInflater;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.fragment.app.FragmentManager;
import androidx.fragment.app.FragmentStatePagerAdapter;
import androidx.lifecycle.ViewModelProvider;
import androidx.viewbinding.ViewBinding;
import androidx.recyclerview.widget.RecyclerView;
import androidx.viewpager.widget.ViewPager;

import com.bumptech.glide.Glide;
import com.bumptech.glide.load.DataSource;
import com.bumptech.glide.load.engine.GlideException;
import com.bumptech.glide.request.RequestListener;
import com.bumptech.glide.request.target.Target;
import com.fongmi.android.tv.App;
import com.fongmi.android.tv.R;
import com.fongmi.android.tv.Setting;
import com.fongmi.android.tv.api.config.VodConfig;
import com.fongmi.android.tv.bean.Class;
import com.fongmi.android.tv.bean.Config;
import com.fongmi.android.tv.bean.Hot;
import com.fongmi.android.tv.bean.Result;
import com.fongmi.android.tv.bean.Site;
import com.fongmi.android.tv.bean.Value;
import com.fongmi.android.tv.databinding.FragmentVodBinding;
import com.fongmi.android.tv.event.CastEvent;
import com.fongmi.android.tv.event.RefreshEvent;
import com.fongmi.android.tv.event.StateEvent;
import com.fongmi.android.tv.impl.Callback;
import com.fongmi.android.tv.impl.ConfigCallback;
import com.fongmi.android.tv.impl.FilterCallback;
import com.fongmi.android.tv.impl.SiteCallback;
import com.fongmi.android.tv.model.SiteViewModel;
import com.fongmi.android.tv.ui.activity.CollectActivity;
import com.fongmi.android.tv.ui.activity.HistoryActivity;
import com.fongmi.android.tv.ui.activity.KeepActivity;
import com.fongmi.android.tv.ui.activity.MainActivity;
import com.fongmi.android.tv.ui.activity.VideoActivity;
import com.fongmi.android.tv.ui.adapter.FilterAdapter;
import com.fongmi.android.tv.ui.adapter.TypeAdapter;
import com.fongmi.android.tv.ui.base.BaseFragment;
import com.fongmi.android.tv.ui.dialog.LinkDialog;
import com.fongmi.android.tv.ui.dialog.ReceiveDialog;
import com.fongmi.android.tv.ui.dialog.SiteDialog;
import com.fongmi.android.tv.utils.FileChooser;
import com.fongmi.android.tv.utils.FileUtil;
import com.fongmi.android.tv.utils.Notify;
import com.fongmi.android.tv.utils.ResUtil;
import com.fongmi.android.tv.utils.UrlUtil;
import com.github.catvod.net.OkHttp;
import com.google.android.flexbox.FlexDirection;
import com.google.android.material.floatingactionbutton.FloatingActionButton;
import com.google.android.flexbox.FlexboxLayoutManager;
import com.google.common.net.HttpHeaders;
import com.permissionx.guolindev.PermissionX;

import org.greenrobot.eventbus.EventBus;
import org.greenrobot.eventbus.Subscribe;
import org.greenrobot.eventbus.ThreadMode;

import java.io.IOException;
import java.security.SecureRandom;
import java.util.ArrayList;
import java.util.List;

import okhttp3.Call;
import okhttp3.Headers;
import okhttp3.Response;

public class VodFragment extends BaseFragment implements SiteCallback, FilterCallback, TypeAdapter.OnClickListener, ConfigCallback {

    private FragmentVodBinding mBinding;
    private SiteViewModel mViewModel;
    private TypeAdapter mAdapter;
    private TypeAdapter mAllAdapter;
    private Runnable mRunnable;
    private List<String> mHots;
    private Result mResult;

    public static VodFragment newInstance() {
        return new VodFragment();
    }

    private TypeFragment getFragment() {
        return (TypeFragment) mBinding.pager.getAdapter().instantiateItem(mBinding.pager, mBinding.pager.getCurrentItem());
    }

    private Site getSite() {
        return VodConfig.get().getHome();
    }

    @Override
    protected ViewBinding getBinding(@NonNull LayoutInflater inflater, @Nullable ViewGroup container) {
        return mBinding = FragmentVodBinding.inflate(inflater, container, false);
    }

    @Override
    protected void initView() {
        EventBus.getDefault().register(this);
        setRecyclerView();
        setAppBarView();
        setViewModel();
        showProgress();
        refreshHot();
    }

    @Override
    protected void initEvent() {
        mBinding.logo.setOnClickListener(this::onLogo);
        mBinding.logo.setOnLongClickListener(this::onRefresh);
        mBinding.hot.setOnClickListener(this::onHot);
        mBinding.site.setOnClickListener(this::onSite);
        mBinding.typeArrow.setOnClickListener(this::onTypeArrow);
        mBinding.keep.setOnClickListener(this::onKeep);
        mBinding.retry.setOnClickListener(this::onRetry);
        mBinding.search.setOnClickListener(this::onSearch);
        mBinding.searchIcon.setOnClickListener(this::onSearchIcon);
        mBinding.history.setOnClickListener(this::onHistory);
        mBinding.top.setOnClickListener(this::onTop);
        mBinding.pager.addOnPageChangeListener(new ViewPager.SimpleOnPageChangeListener() {
            @Override
            public void onPageSelected(int position) {
                mBinding.type.smoothScrollToPosition(position);
                mAdapter.setActivated(position);
                mAllAdapter.notifyDataSetChanged();
                if (mBinding.filterAll.getVisibility() == View.VISIBLE) setFilterAll();
                hideTop();
            }
        });
    }

    private void setSiteText() {
        String site = getSite().getName();
        mBinding.site.setText(site);
        if (!Setting.isHotWord()) mBinding.hot.setText(R.string.search_keyword);
    }

    private void setAppBarView() {
        mBinding.searchInput.setVisibility(View.VISIBLE);
        mBinding.siteView.setVisibility(View.VISIBLE);
        mBinding.searchIcon.setVisibility(View.GONE);
    }

    private void setRecyclerView() {
        mBinding.type.setHasFixedSize(true);
        mBinding.type.setItemAnimator(null);
        mBinding.type.setAdapter(mAdapter = new TypeAdapter(this, true));
        mBinding.type.addOnLayoutChangeListener((v, l, t, r, b, ol, ot, or, ob) -> {
            if (r - l != or - ol) updateTypeArrow();
        });
        mBinding.typeAll.setItemAnimator(null);
        mBinding.typeAll.setLayoutManager(new FlexboxLayoutManager(getContext(), FlexDirection.ROW));
        mBinding.typeAll.setAdapter(mAllAdapter = new TypeAdapter((position, item) -> {
            hideTypeAll();
            onItemClick(position, item);
        }));
        mBinding.typeAll.addItemDecoration(new RecyclerView.ItemDecoration() {
            @Override
            public void getItemOffsets(@NonNull Rect outRect, @NonNull View view, @NonNull RecyclerView parent, @NonNull RecyclerView.State state) {
                outRect.bottom = ResUtil.mm2px(1);
            }
        });
        setPanelOutsideClose(mBinding.typeAll, this::hideTypeAll);
        setPanelOutsideClose(mBinding.filterAll, this::hideFilterAll);
        mBinding.pager.setAdapter(new PageAdapter(getChildFragmentManager()));
    }

    // 面板展开时点分类/筛选值以外的地方关闭面板；拖动滚动不触发
    private void setPanelOutsideClose(RecyclerView panel, Runnable hide) {
        GestureDetector detector = new GestureDetector(getContext(), new GestureDetector.SimpleOnGestureListener() {
            @Override
            public boolean onSingleTapUp(@NonNull MotionEvent e) {
                View child = panel.findChildViewUnder(e.getX(), e.getY());
                if (child instanceof RecyclerView) {
                    // 筛选面板每行是内层 RecyclerView，点行内空白也算点外面
                    child = ((RecyclerView) child).findChildViewUnder(e.getX() - child.getLeft(), e.getY() - child.getTop());
                }
                if (child == null) hide.run();
                return true;
            }
        });
        panel.addOnItemTouchListener(new RecyclerView.SimpleOnItemTouchListener() {
            @Override
            public boolean onInterceptTouchEvent(@NonNull RecyclerView rv, @NonNull MotionEvent e) {
                detector.onTouchEvent(e);
                return false;
            }
        });
    }

    private void hidePanels() {
        hideTypeAll();
        hideFilterAll();
    }

    private void setViewModel() {
        mViewModel = new ViewModelProvider(this).get(SiteViewModel.class);
        mViewModel.result.observe(getViewLifecycleOwner(), result -> setAdapter(mResult = result));
    }

    private void refreshHot() {
        if (mRunnable != null) App.removeCallbacks(mRunnable);
        if (!Setting.isHotWord()) {
            mHots = new ArrayList<>();
            mBinding.hot.setText(R.string.search_keyword);
            return;
        }
        initHot();
        getHot();
    }

    private void initHot() {
        mHots = Hot.get(Setting.getHot());
        App.post(mRunnable = this::updateHot, 0);
    }

    private void getHot() {
        if (!Setting.isHotWord()) return;
        OkHttp.newCall("https://api.web.360kan.com/v1/rank?cat=1", Headers.of(HttpHeaders.REFERER, "https://www.360kan.com/rank/general")).enqueue(new Callback() {
            @Override
            public void onResponse(@NonNull Call call, @NonNull Response response) throws IOException {
                mHots = Hot.get(response.body().string());
            }
        });
    }

    private void updateHot() {
        if (!Setting.isHotWord()) return;
        App.post(mRunnable, 10 * 1000);
        if (mHots.isEmpty() || mHots.size() < 10) return;
        mBinding.hot.setText(mHots.get(new SecureRandom().nextInt(11)));
    }

    private Result handle(Result result) {
        List<Class> types = new ArrayList<>();
        for (Class type : result.getTypes()) if (result.getFilters().containsKey(type.getTypeId())) type.setFilters(result.getFilters().get(type.getTypeId()));
        for (String cate : getSite().getCategories()) for (Class type : result.getTypes()) if (cate.equals(type.getTypeName())) types.add(type);
        result.setTypes(types);
        return result;
    }

    private void setAdapter(Result result) {
        mAdapter.addAll(handle(result));
        mAllAdapter.setItems(mAdapter.getItems());
        mBinding.pager.getAdapter().notifyDataSetChanged();
        mBinding.type.post(this::updateTypeArrow);
        hideTop();
        hideProgress();
        checkRetry();
    }

    // 分类栏一次能完整显示所有分类时隐藏箭头按钮，放不下才显示
    private void updateTypeArrow() {
        if (mBinding == null || getContext() == null) return;
        View parent = (View) mBinding.type.getParent();
        int full = parent == null ? 0 : parent.getWidth();
        if (full == 0) {
            mBinding.type.post(this::updateTypeArrow);
            return;
        }
        boolean fits = mAdapter.getItemCount() == 0 || measureTypesWidth() <= full;
        int visibility = fits ? View.GONE : View.VISIBLE;
        if (mBinding.typeArrow.getVisibility() != visibility) {
            mBinding.typeArrow.setVisibility(visibility);
            if (fits) hideTypeAll();
        }
    }

    private int measureTypesWidth() {
        TextView text = (TextView) LayoutInflater.from(getContext()).inflate(R.layout.adapter_type, mBinding.type, false);
        int width = 0;
        for (Class item : mAdapter.getItems()) {
            text.setText(item.getTypeName());
            text.measure(View.MeasureSpec.UNSPECIFIED, View.MeasureSpec.UNSPECIFIED);
            width += text.getMeasuredWidth();
        }
        if (mAdapter.getItemCount() > 1) width += (mAdapter.getItemCount() - 1) * ResUtil.mm2px(1);
        return width;
    }

    // 悬浮按钮只保留回顶部：列表下滚显示，上滚隐藏
    public void onListScroll(int dy) {
        if (dy == 0 || mBinding.typeAll.getVisibility() == View.VISIBLE || mBinding.filterAll.getVisibility() == View.VISIBLE) return;
        if (dy > 0 && mBinding.top.getVisibility() != View.VISIBLE) mBinding.top.show();
        else if (dy < 0 && mBinding.top.getVisibility() == View.VISIBLE) hideTop();
    }

    private void hideTop() {
        if (mBinding.top.getVisibility() != View.VISIBLE) return;
        mBinding.top.hide(new FloatingActionButton.OnVisibilityChangedListener() {
            @Override
            public void onHidden(FloatingActionButton fab) {
                mBinding.top.setVisibility(View.INVISIBLE);
            }
        });
    }

    private void onTop(View view) {
        getFragment().scrollToTop();
        hideTop();
    }

    // 底部第二按钮只保留播放单个地址（筛选在站点名处）
    public void onNavAction() {
        hidePanels();
        onLink(null);
    }

    private void checkRetry() {
        mBinding.retry.setVisibility(mAdapter.getItemCount() == 0 ? View.VISIBLE : View.GONE);
    }

    private void onLink(View view) {
        LinkDialog.create(this).show();
    }

    private void onLogo(View view) {
        hidePanels();
        SiteDialog.create(this).change().show();
    }

    private void onSite(View view) {
        if (mBinding.filterAll.getVisibility() == View.VISIBLE) hideFilterAll();
        else showFilterAll();
    }

    private void onTypeArrow(View view) {
        if (mBinding.typeAll.getVisibility() == View.VISIBLE) hideTypeAll();
        else showTypeAll();
    }

    private void showTypeAll() {
        hideTop();
        hideFilterAll();
        mAllAdapter.setItems(mAdapter.getItems());
        mBinding.typeAll.setVisibility(View.VISIBLE);
        mBinding.typeArrow.setRotation(180);
    }

    private void hideTypeAll() {
        if (mBinding.typeAll.getVisibility() != View.VISIBLE) return;
        mBinding.typeAll.setVisibility(View.GONE);
        mBinding.typeArrow.setRotation(0);
    }

    private void setFilterAll() {
        if (mAdapter.getItemCount() == 0) return;
        mBinding.filterAll.setAdapter(new FilterAdapter(this, mAdapter.get(mBinding.pager.getCurrentItem()).getFilters(), true));
    }

    private void showFilterAll() {
        if (mAdapter.getItemCount() == 0 || mAdapter.get(mBinding.pager.getCurrentItem()).getFilters().isEmpty()) {
            Notify.show("当前分类无筛选");
            return;
        }
        hideTop();
        hideTypeAll();
        setFilterAll();
        mBinding.filterAll.setVisibility(View.VISIBLE);
    }

    private void hideFilterAll() {
        if (mBinding.filterAll.getVisibility() != View.VISIBLE) return;
        mBinding.filterAll.setVisibility(View.GONE);
    }

    private boolean onRefresh(View view) {
        FileUtil.clearCache(new Callback() {
            @Override
            public void success() {
                Config config = VodConfig.get().getConfig().json("").save();
                if (!config.isEmpty()) setConfig(config, ResUtil.getString(R.string.config_refreshed));
            }
        });
        return true;
    }

    private void onKeep(View view) {
        hidePanels();
        KeepActivity.start(getActivity());
    }

    private void onRetry(View view) {
        homeContent();
    }

    private void onHot(View view) {
        hidePanels();
        CollectActivity.start(getActivity());
    }

    private void onSearch(View view) {
        hidePanels();
        if (Setting.isHotWord()) CollectActivity.start(getActivity(), mBinding.hot.getText().toString());
        else CollectActivity.start(getActivity());
    }

    private void onSearchIcon(View view) {
        hidePanels();
        CollectActivity.start(getActivity());
    }

    private void onHistory(View view) {
        hidePanels();
        HistoryActivity.start(getActivity());
    }

    private void showProgress() {
        mBinding.retry.setVisibility(View.GONE);
        mBinding.progress.getRoot().setVisibility(View.VISIBLE);
    }

    private void hideProgress() {
        mBinding.progress.getRoot().setVisibility(View.GONE);
    }

    private void homeContent() {
        setSiteText();
        showProgress();
        hideTop();
        hideTypeAll();
        hideFilterAll();
        mAdapter.clear();
        mAllAdapter.clear();
        mViewModel.homeContent();
        mBinding.pager.setAdapter(new PageAdapter(getChildFragmentManager()));
    }

    private void setLogo() {
        Glide.with(this).load(UrlUtil.convert(VodConfig.get().getConfig().getLogo())).circleCrop().override(Target.SIZE_ORIGINAL, Target.SIZE_ORIGINAL).error(R.drawable.ic_logo).listener(getListener()).into(mBinding.logo);
    }

    private RequestListener<Drawable> getListener() {
        return new RequestListener<Drawable>() {
            @Override
            public boolean onLoadFailed(@Nullable GlideException e, Object model, @NonNull Target<Drawable> target, boolean isFirstResource) {
                mBinding.logo.getLayoutParams().width = ResUtil.dp2px(48);
                mBinding.logo.getLayoutParams().height = ResUtil.dp2px(24);
                mBinding.logo.setPadding(ResUtil.dp2px(12), 0, ResUtil.dp2px(12), 0);
                return false;
            }

            @Override
            public boolean onResourceReady(@NonNull Drawable resource, @NonNull Object model, Target<Drawable> target, @NonNull DataSource dataSource, boolean isFirstResource) {
                mBinding.logo.getLayoutParams().width = ResUtil.dp2px(64);
                mBinding.logo.getLayoutParams().height = ResUtil.dp2px(32);
                mBinding.logo.setPadding(ResUtil.dp2px(16), 0, ResUtil.dp2px(16), 0);
                return false;
            }
        };
    }


    public Result getResult() {
        return mResult == null ? new Result() : mResult;
    }

    private void setConfig() {
        Notify.dismiss();
        RefreshEvent.video();
        RefreshEvent.config();
    }

    @Override
    public void setConfig(Config config) {
        setConfig(config, "");
    }

    private void setConfig(Config config, String success) {
        if (config.getUrl().startsWith("file") && !PermissionX.isGranted(getActivity(), Manifest.permission.WRITE_EXTERNAL_STORAGE)) {
            PermissionX.init(this).permissions(Manifest.permission.WRITE_EXTERNAL_STORAGE).request((allGranted, grantedList, deniedList) -> load(config, success));
        } else {
            load(config, success);
        }
    }

    private void load(Config config, String success) {
        switch (config.getType()) {
            case 0:
                Notify.progress(getActivity());
                VodConfig.load(config, getCallback(success));
                break;
        }
    }

    private Callback getCallback(String success) {
        return new Callback() {
            @Override
            public void success() {
                setConfig();
                if (!TextUtils.isEmpty(success)) Notify.show(success);
            }

            @Override
            public void error(String msg) {
                Notify.show(msg);
                setConfig();
            }
        };
    }

    @Subscribe(threadMode = ThreadMode.MAIN)
    public void onRefreshEvent(RefreshEvent event) {
        switch (event.getType()) {
            case VIDEO:
            case SIZE:
                homeContent();
                break;
            case IMAGE:
                for (Fragment fragment : getChildFragmentManager().getFragments()) if (fragment instanceof TypeFragment) ((TypeFragment) fragment).refreshCoverColor();
                break;
            case CONFIG:
                setAppBarView();
                setLogo();
                refreshHot();
                break;
        }
    }

    @Subscribe(threadMode = ThreadMode.MAIN)
    public void onStateEvent(StateEvent event) {
        switch (event.getType()) {
            case EMPTY:
                hideProgress();
                break;
            case PROGRESS:
                showProgress();
                break;
        }
    }

    @Subscribe(threadMode = ThreadMode.MAIN)
    public void onCastEvent(CastEvent event) {
        ReceiveDialog.create().event(event).show(this);
    }

    @Override
    public void setSite(Site item) {
        VodConfig.get().setHome(item);
        setSiteText();
        homeContent();
    }

    @Override
    public void onChanged() {
    }

    @Override
    public void onItemClick(int position, Class item) {
        hidePanels();
        mBinding.pager.setCurrentItem(position);
        mAdapter.setActivated(position);
        mAllAdapter.notifyDataSetChanged();
    }

    @Override
    public void setFilter(String key, Value value) {
        getFragment().setFilter(key, value);
    }

    @Override
    public void onActivityResult(int requestCode, int resultCode, @Nullable Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (resultCode != Activity.RESULT_OK || requestCode != FileChooser.REQUEST_PICK_FILE) return;
        VideoActivity.file(getActivity(), FileChooser.getPathFromUri(getContext(), data.getData()));
    }

    @Override
    public boolean canBack() {
        if (mBinding.typeAll.getVisibility() == View.VISIBLE) {
            hideTypeAll();
            return false;
        }
        if (mBinding.filterAll.getVisibility() == View.VISIBLE) {
            hideFilterAll();
            return false;
        }
        if (mBinding.pager.getAdapter() == null) return true;
        if (mBinding.pager.getAdapter().getCount() == 0) return true;
        return getFragment().canBack();
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        App.removeCallbacks(mRunnable);
        EventBus.getDefault().unregister(this);
    }

    class PageAdapter extends FragmentStatePagerAdapter {

        public PageAdapter(@NonNull FragmentManager fm) {
            super(fm);
        }

        @NonNull
        @Override
        public Fragment getItem(int position) {
            Class type = mAdapter.get(position);
            return TypeFragment.newInstance(getSite().getKey(), type.getTypeId(), type.getStyle(), type.getExtend(true), "1".equals(type.getTypeFlag()));
        }

        @Override
        public int getCount() {
            return mAdapter.getItemCount();
        }

        @Override
        public void destroyItem(@NonNull ViewGroup container, int position, @NonNull Object object) {
        }
    }
}
