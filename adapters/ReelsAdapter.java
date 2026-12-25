package td.teladoum.baobab.adapters;

import android.content.Context;
import android.content.Intent;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AlertDialog;
import androidx.recyclerview.widget.RecyclerView;

import androidx.media3.common.MediaItem;
import androidx.media3.exoplayer.ExoPlayer;
import androidx.media3.ui.PlayerView;

import java.util.ArrayList;
import java.util.List;

import td.teladoum.baobab.R;
import td.teladoum.baobab.activities.CommenterActivity;
import td.teladoum.baobab.models.Post;
import td.teladoum.baobab.repositories.PostRepository;
import td.teladoum.baobab.utils.ImageUtils;
import td.teladoum.baobab.utils.ToastUtils;

public class ReelsAdapter extends RecyclerView.Adapter<ReelsAdapter.ReelViewHolder> {

    private final Context context;
    private final List<Post> reelsList;
    private final int currentUserId;
    private final List<ExoPlayer> activePlayers = new ArrayList<>();

    public ReelsAdapter(Context context, List<Post> reelsList, int currentUserId) {
        this.context = context;
        this.reelsList = reelsList != null ? reelsList : new ArrayList<>();
        this.currentUserId = currentUserId;
    }

    @NonNull
    @Override
    public ReelViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(context).inflate(R.layout.item_reel, parent, false);
        return new ReelViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull ReelViewHolder holder, int position) {
        Post post = reelsList.get(position);
        if (post == null) return;

        holder.tvAuthorName.setText(post.getAuthorName() != null ? post.getAuthorName() : "Utilisateur");
        ImageUtils.loadProfileImage(context, post.getAuthorProfileImage(), holder.imgAuthorAvatar);
        holder.tvCaption.setText(post.getContent() != null ? post.getContent() : "");
        holder.tvLikesCount.setText(String.valueOf(post.getLikesCount()));
        holder.tvCommentsCount.setText(String.valueOf(post.getCommentsCount()));

        boolean isLiked = post.isLikedByCurrentUser();
        holder.imgLike.setImageResource(isLiked ? R.drawable.bao_like_rempli : R.drawable.bao_like_vide);

        holder.btnLike.setOnClickListener(v -> {
            PostRepository repo = new PostRepository(context);
            boolean nowLiked = repo.toggleLikePost(post.getId(), currentUserId);
            post.setLikedByCurrentUser(nowLiked);
            post.setLikesCount(PostRepository.getLikesCountForPost(post.getId()));
            holder.tvLikesCount.setText(String.valueOf(post.getLikesCount()));
            holder.imgLike.setImageResource(nowLiked ? R.drawable.bao_like_rempli : R.drawable.bao_like_vide);
        });

        holder.btnComment.setOnClickListener(v -> {
            Intent intent = new Intent(context, CommenterActivity.class);
            intent.putExtra("post_id", post.getId());
            context.startActivity(intent);
        });

        holder.btnShare.setOnClickListener(v -> {
            PostRepository repo = new PostRepository(context);
            repo.recordPostShare(post.getId(), currentUserId);
            Intent shareIntent = new Intent(Intent.ACTION_SEND);
            shareIntent.setType("text/plain");
            shareIntent.putExtra(Intent.EXTRA_SUBJECT, "BaobabTD Reel");
            shareIntent.putExtra(Intent.EXTRA_TEXT, (post.getContent() != null ? post.getContent() : "") + "\n\nPartagé via BaobabTD");
            context.startActivity(Intent.createChooser(shareIntent, "Partager le Reel"));
        });

        holder.btnSave.setOnClickListener(v -> {
            String[] options = {
                post.isSavedByCurrentUser() ? "Retirer des enregistrés" : "Enregistrer la publication",
                "Signaler la publication",
                "Annuler"
            };
            new AlertDialog.Builder(context)
                .setTitle("Options du Reel")
                .setItems(options, (dialog, which) -> {
                    if (which == 0) {
                        PostRepository repo = new PostRepository(context);
                        boolean saved = repo.toggleSavePost(post.getId(), currentUserId);
                        ToastUtils.showInfo(context, saved ? "Reel enregistré" : "Reel retiré des enregistrés");
                    } else if (which == 1) {
                        ToastUtils.showSuccess(context, "Publication signalée. Merci pour votre retour.");
                    }
                })
                .show();
        });

        if (holder.player != null) {
            holder.player.release();
            activePlayers.remove(holder.player);
        }

        try {
            ExoPlayer player = new ExoPlayer.Builder(context).build();
            holder.player = player;
            activePlayers.add(player);
            holder.playerView.setPlayer(player);

            String videoPath = post.getVideoPath();
            if (videoPath != null && !videoPath.trim().isEmpty()) {
                MediaItem mediaItem = MediaItem.fromUri(android.net.Uri.parse(videoPath));
                player.setMediaItem(mediaItem);
                player.setRepeatMode(ExoPlayer.REPEAT_MODE_ONE);
                player.prepare();
                player.play();
            }

            // Tap to pause/play toggle
            holder.playerView.setOnClickListener(v -> {
                if (player.isPlaying()) {
                    player.pause();
                } else {
                    player.play();
                }
            });
        } catch (Exception ignored) {}
    }

    @Override
    public void onViewRecycled(@NonNull ReelViewHolder holder) {
        super.onViewRecycled(holder);
        if (holder.player != null) {
            holder.player.release();
            activePlayers.remove(holder.player);
            holder.player = null;
        }
    }

    @Override
    public int getItemCount() {
        return reelsList.size();
    }

    public void releaseAllPlayers() {
        for (ExoPlayer player : activePlayers) {
            try {
                player.release();
            } catch (Exception ignored) {}
        }
        activePlayers.clear();
    }

    static class ReelViewHolder extends RecyclerView.ViewHolder {
        PlayerView playerView;
        ExoPlayer player;
        ImageView imgAuthorAvatar, imgLike, btnShare, btnSave;
        TextView tvAuthorName, tvCaption, tvLikesCount, tvCommentsCount;
        View btnLike, btnComment;
        Button btnFollow;

        public ReelViewHolder(@NonNull View itemView) {
            super(itemView);
            playerView = itemView.findViewById(R.id.playerViewReel);
            imgAuthorAvatar = itemView.findViewById(R.id.imgReelAuthorAvatar);
            imgLike = itemView.findViewById(R.id.imgReelLike);
            tvAuthorName = itemView.findViewById(R.id.tvReelAuthorName);
            tvCaption = itemView.findViewById(R.id.tvReelCaption);
            tvLikesCount = itemView.findViewById(R.id.tvReelLikesCount);
            tvCommentsCount = itemView.findViewById(R.id.tvReelCommentsCount);
            btnLike = itemView.findViewById(R.id.btnReelLike);
            btnComment = itemView.findViewById(R.id.btnReelComment);
            btnShare = itemView.findViewById(R.id.btnReelShare);
            btnSave = itemView.findViewById(R.id.btnReelSave);
            btnFollow = itemView.findViewById(R.id.btnReelFollow);
        }
    }
}
