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

public class SongAdapter extends RecyclerView.Adapter<SongAdapter.VH> {
    public interface OnSongClick {
        void onClick(List<Models.Song> queue, int position);
    }

    private final List<Models.Song> items = new ArrayList<>();
    private final SubsonicClient client;
    private final OnSongClick listener;

    public SongAdapter(SubsonicClient client, OnSongClick listener) {
        this.client = client;
        this.listener = listener;
    }

    public void setItems(List<Models.Song> newItems) {
        items.clear();
        if (newItems != null) items.addAll(newItems);
        notifyDataSetChanged();
    }

    public List<Models.Song> getItems() {
        return new ArrayList<>(items);
    }

    @NonNull
    @Override
    public VH onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View v = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_song_row, parent, false);
        return new VH(v);
    }

    @Override
    public void onBindViewHolder(@NonNull VH h, int position) {
        Models.Song s = items.get(position);
        h.tvTitle.setText(s.title);
        h.tvArtist.setText(s.artist);
        h.tvDuration.setText(s.formattedDuration());
        String coverUrl = client.getCoverArtUrl(s.coverArt, 180);
        ImageLoader.getInstance().load(coverUrl, h.ivCover, R.drawable.ic_album_placeholder);
        h.itemView.setOnClickListener(v -> listener.onClick(getItems(), h.getBindingAdapterPosition()));
    }

    @Override
    public int getItemCount() {
        return items.size();
    }

    static class VH extends RecyclerView.ViewHolder {
        final ImageView ivCover;
        final TextView tvTitle;
        final TextView tvArtist;
        final TextView tvDuration;

        VH(@NonNull View v) {
            super(v);
            ivCover = v.findViewById(R.id.ivSongCover);
            tvTitle = v.findViewById(R.id.tvSongTitle);
            tvArtist = v.findViewById(R.id.tvSongArtist);
            tvDuration = v.findViewById(R.id.tvSongDuration);
        }
    }
}
