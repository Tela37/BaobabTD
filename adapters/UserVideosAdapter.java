package td.teladoum.baobab.adapters;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import java.util.List;

import td.teladoum.baobab.R;
import td.teladoum.baobab.utils.ImageUtils;

public class UserVideosAdapter extends RecyclerView.Adapter<UserVideosAdapter.VideoViewHolder> {

    public static class VideoItem {
        private final String videoPath;
        private final String title;

        public VideoItem(String videoPath, String title) {
            this.videoPath = videoPath;
            this.title = title;
        }

        public String getVideoPath() {
            return videoPath;
        }

        public String getTitle() {
            return title;
        }
    }

    public interface OnVideoItemClickListener {
        void onVideoClick(VideoItem videoItem);
    }

    private final List<VideoItem> videoList;
    private final OnVideoItemClickListener listener;

    public UserVideosAdapter(List<VideoItem> videoList, OnVideoItemClickListener listener) {
        this.videoList = videoList;
        this.listener = listener;
    }

    @NonNull
    @Override
    public VideoViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_photo, parent, false);
        return new VideoViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull VideoViewHolder holder, int position) {
        VideoItem item = videoList.get(position);
        holder.tvPhotoLabel.setText(item.getTitle());
        ImageUtils.loadVideoThumbnail(holder.itemView.getContext(), item.getVideoPath(), holder.imgItemPhoto);

        holder.itemView.setOnClickListener(v -> {
            if (listener != null) {
                listener.onVideoClick(item);
            }
        });
    }

    @Override
    public int getItemCount() {
        return videoList != null ? videoList.size() : 0;
    }

    static class VideoViewHolder extends RecyclerView.ViewHolder {
        ImageView imgItemPhoto;
        TextView tvPhotoLabel;

        public VideoViewHolder(@NonNull View itemView) {
            super(itemView);
            imgItemPhoto = itemView.findViewById(R.id.imgItemPhoto);
            tvPhotoLabel = itemView.findViewById(R.id.tvPhotoLabel);
        }
    }
}
