package com.cappielloantonio.tempo.ui.adapter;

import android.content.Context;
import android.graphics.drawable.Drawable;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.appcompat.content.res.AppCompatResources;
import androidx.media3.session.MediaBrowser;
import androidx.recyclerview.widget.RecyclerView;

import com.cappielloantonio.tempo.R;
import com.cappielloantonio.tempo.databinding.ItemPlayerQueueSongBinding;
import com.cappielloantonio.tempo.glide.CustomGlideRequest;
import com.cappielloantonio.tempo.interfaces.ClickCallback;
import com.cappielloantonio.tempo.subsonic.models.Child;
import com.cappielloantonio.tempo.util.Constants;
import com.cappielloantonio.tempo.util.MusicUtil;
import com.cappielloantonio.tempo.util.Preferences;
import com.google.common.util.concurrent.ListenableFuture;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public class PlayerSongQueueAdapter extends RecyclerView.Adapter<PlayerSongQueueAdapter.ViewHolder> {
    private final ClickCallback click;

    private List<Child> songs;
    private int currentIndex = -1;
    private Drawable starFilledDrawable;
    private Drawable starOutlinedDrawable;

    public PlayerSongQueueAdapter(ClickCallback click) {
        this.click = click;
        this.songs = Collections.emptyList();
        setHasStableIds(true);
    }

    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        if (starFilledDrawable == null) {
            Context ctx = parent.getContext();
            starFilledDrawable = AppCompatResources.getDrawable(ctx, R.drawable.ic_star);
            starOutlinedDrawable = AppCompatResources.getDrawable(ctx, R.drawable.ic_star_outlined);
        }
        ItemPlayerQueueSongBinding view = ItemPlayerQueueSongBinding.inflate(LayoutInflater.from(parent.getContext()), parent, false);
        return new ViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
        Child song = songs.get(position);

        holder.item.queueSongTitleTextView.setText(song.getTitle());
        holder.item.queueSongSubtitleTextView.setText(
                holder.itemView.getContext().getString(
                        R.string.song_subtitle_formatter,
                        song.getArtist(),
                        MusicUtil.getReadableDurationString(song.getDuration(), false),
                        MusicUtil.getReadableAudioQualityString(song)
                )
        );

        CustomGlideRequest.Builder
                .from(holder.itemView.getContext(), song.getCoverArtId(), CustomGlideRequest.ResourceType.Song)
                .build()
                .into(holder.item.queueSongCoverImageView);

        float alpha = (currentIndex >= 0 && position < currentIndex) ? 0.35f : 1.0f;
        holder.item.queueSongTitleTextView.setAlpha(alpha);
        holder.item.queueSongSubtitleTextView.setAlpha(alpha);
        holder.item.ratingIndicatorImageView.setAlpha(alpha);

        if (Preferences.showItemRating()) {
            if (song.getStarred() == null && song.getUserRating() == null) {
                holder.item.ratingIndicatorImageView.setVisibility(View.GONE);
            } else {
                holder.item.ratingIndicatorImageView.setVisibility(View.VISIBLE);
            }

            holder.item.preferredIcon.setVisibility(song.getStarred() != null ? View.VISIBLE : View.GONE);
            holder.item.ratingBarLayout.setVisibility(song.getUserRating() != null ? View.VISIBLE : View.GONE);

            if (song.getUserRating() != null) {
                int r = song.getUserRating();
                holder.item.oneStarIcon.setImageDrawable(r >= 1 ? starFilledDrawable : starOutlinedDrawable);
                holder.item.twoStarIcon.setImageDrawable(r >= 2 ? starFilledDrawable : starOutlinedDrawable);
                holder.item.threeStarIcon.setImageDrawable(r >= 3 ? starFilledDrawable : starOutlinedDrawable);
                holder.item.fourStarIcon.setImageDrawable(r >= 4 ? starFilledDrawable : starOutlinedDrawable);
                holder.item.fiveStarIcon.setImageDrawable(r >= 5 ? starFilledDrawable : starOutlinedDrawable);
            }
        } else {
            holder.item.ratingIndicatorImageView.setVisibility(View.GONE);
        }
    }

    public List<Child> getItems() {
        return this.songs;
    }

    public void setItems(List<Child> songs) {
        this.songs = songs != null ? songs : Collections.emptyList();
        notifyDataSetChanged();
    }

    public void setCurrentIndex(int index) {
        if (this.currentIndex != index) {
            this.currentIndex = index;
            notifyDataSetChanged();
        }
    }

    @Override
    public int getItemCount() {
        return songs == null ? 0 : songs.size();
    }

    @Override
    public long getItemId(int position) {
        if (songs != null && position >= 0 && position < songs.size()) {
            Child s = songs.get(position);
            if (s != null && s.getId() != null) {
                return (s.getId().hashCode() * 31L) + position;
            }
        }
        return position;
    }

    public void setMediaBrowserListenableFuture(ListenableFuture<MediaBrowser> mediaBrowserListenableFuture) {
        // Kept for API compatibility; current index is now pushed directly without per-row IPC
    }

    public Child getItem(int id) {
        return songs.get(id);
    }

    public class ViewHolder extends RecyclerView.ViewHolder {
        ItemPlayerQueueSongBinding item;

        ViewHolder(ItemPlayerQueueSongBinding item) {
            super(item.getRoot());
            this.item = item;
            itemView.setOnClickListener(v -> onClick());
        }

        public void onClick() {
            int pos = getBindingAdapterPosition();
            if (pos == RecyclerView.NO_POSITION) return;
            Bundle bundle = new Bundle();
            bundle.putParcelableArrayList(Constants.TRACKS_OBJECT, new ArrayList<>(songs));
            bundle.putInt(Constants.ITEM_POSITION, pos);
            click.onMediaClick(bundle);
        }
    }
}
