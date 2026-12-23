package com.toust.tape;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;
import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;
import java.util.ArrayList;
import java.util.List;

public class AlbumAdapter extends RecyclerView.Adapter<AlbumAdapter.VH> {
    public interface OnAlbumClick {
        void onClick(Models.Album album);
    }

    private final List<Models.Album> items = new ArrayList<>();
    private final SubsonicClient client;
    private final OnAlbumClick listener;
    private final boolean isGrid;

    public AlbumAdapter(SubsonicClient client, boolean isGrid, OnAlbumClick listener) {
        this.client = client;
        this.isGrid = isGrid;
        this.listener = listener;
    }

    public void setItems(List<Models.Album> newItems) {
        items.clear();
        if (newItems != null) items.addAll(newItems);
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public VH onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View v = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_album_card, parent, false);
        if (isGrid) {
            ViewGroup.LayoutParams lp = v.getLayoutParams();
            lp.width = ViewGroup.LayoutParams.MATCH_PARENT;
            v.setLayoutParams(lp);
            ImageView iv = v.findViewById(R.id.ivAlbumCover);
            ViewGroup.LayoutParams ivLp = iv.getLayoutParams();
            ivLp.width = ViewGroup.LayoutParams.MATCH_PARENT;
            iv.setLayoutParams(ivLp);
        }
        return new VH(v);
    }

    @Override
    public void onBindViewHolder(@NonNull VH h, int position) {
        Models.Album a = items.get(position);
        h.tvName.setText(a.name);
        h.tvArtist.setText(a.artist);
        String coverUrl = client.getCoverArtUrl(a.coverArt, 400);
        ImageLoader.getInstance().load(coverUrl, h.ivCover, R.drawable.ic_album_placeholder);
        h.itemView.setOnClickListener(v -> listener.onClick(a));
    }

    @Override
    public int getItemCount() {
        return items.size();
    }

    static class VH extends RecyclerView.ViewHolder {
        final ImageView ivCover;
        final TextView tvName;
        final TextView tvArtist;

        VH(@NonNull View v) {
            super(v);
            ivCover = v.findViewById(R.id.ivAlbumCover);
            tvName = v.findViewById(R.id.tvAlbumName);
            tvArtist = v.findViewById(R.id.tvAlbumArtist);
        }
    }
}
