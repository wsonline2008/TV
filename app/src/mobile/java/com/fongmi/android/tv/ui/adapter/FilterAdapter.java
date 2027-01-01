package com.fongmi.android.tv.ui.adapter;

import android.graphics.Rect;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.fongmi.android.tv.bean.Filter;
import com.fongmi.android.tv.databinding.AdapterFilterBinding;
import com.fongmi.android.tv.impl.FilterCallback;
import com.fongmi.android.tv.utils.ResUtil;
import com.google.android.flexbox.FlexDirection;
import com.google.android.flexbox.FlexboxLayoutManager;

import java.util.List;

public class FilterAdapter extends RecyclerView.Adapter<FilterAdapter.ViewHolder> {

    private final FilterCallback mListener;
    private final List<Filter> mItems;
    private final boolean mWrap;

    public FilterAdapter(FilterCallback listener, List<Filter> items) {
        this(listener, items, false);
    }

    public FilterAdapter(FilterCallback listener, List<Filter> items, boolean wrap) {
        this.mListener = listener;
        this.mItems = items;
        this.mWrap = wrap;
    }

    @Override
    public int getItemCount() {
        return mItems.size();
    }

    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        return new ViewHolder(AdapterFilterBinding.inflate(LayoutInflater.from(parent.getContext()), parent, false));
    }

    @Override
    public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
        Filter item = mItems.get(position);
        holder.binding.recycler.setHasFixedSize(!mWrap);
        holder.binding.recycler.setItemAnimator(null);
        if (mWrap) {
            holder.binding.recycler.setLayoutManager(new FlexboxLayoutManager(holder.binding.recycler.getContext(), FlexDirection.ROW));
            if (holder.binding.recycler.getItemDecorationCount() == 0) holder.binding.recycler.addItemDecoration(new RecyclerView.ItemDecoration() {
                @Override
                public void getItemOffsets(@NonNull Rect outRect, @NonNull View view, @NonNull RecyclerView parent, @NonNull RecyclerView.State state) {
                    outRect.bottom = ResUtil.dp2px(8);
                }
            });
        }
        holder.binding.recycler.setAdapter(new ValueAdapter(mListener, item));
    }

    static class ViewHolder extends RecyclerView.ViewHolder {

        private final AdapterFilterBinding binding;

        ViewHolder(@NonNull AdapterFilterBinding binding) {
            super(binding.getRoot());
            this.binding = binding;
        }
    }
}