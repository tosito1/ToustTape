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

public class PlaylistAdapter extends RecyclerView.Adapter<PlaylistAdapter.VH> {
    public interface OnPlaylistClick {
        void onClick(Models.Playlist playlist);
    }

    private final List<Models.Playlist> items = new ArrayList<>();
    private final SubsonicClient client;
    private final OnPlaylistClick listener;

    public PlaylistAdapter(SubsonicClient client, OnPlaylistClick listener) {
        this.client = client;
        this.listener = listener;
    }

    public void setItems(List<Models.Playlist> newItems) {
        items.clear();
        if (newItems != null) items.addAll(newItems);
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public VH onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View v = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_playlist_row, parent, false);
        return new VH(v);
    }

    @Override
    public void onBindViewHolder(@NonNull VH h, int position) {
        Models.Playlist p = items.get(position);
        h.tvName.setText(p.name);
        h.tvCount.setText(p.songCount + (p.songCount == 1 ? " canción" : " canciones"));
        String coverUrl = client.getCoverArtUrl(p.coverArt, 240);
        ImageLoader.getInstance().load(coverUrl, h.ivCover, R.drawable.ic_album_placeholder);
        h.itemView.setOnClickListener(v -> listener.onClick(p));
    }

    @Override
    public int getItemCount() {
        return items.size();
    }

    static class VH extends RecyclerView.ViewHolder {
        final ImageView ivCover;
        final TextView tvName;
        final TextView tvCount;

        VH(@NonNull View v) {
            super(v);
            ivCover = v.findViewById(R.id.ivPlaylistCover);
            tvName = v.findViewById(R.id.tvPlaylistName);
            tvCount = v.findViewById(R.id.tvPlaylistCount);
        }
    }
}
