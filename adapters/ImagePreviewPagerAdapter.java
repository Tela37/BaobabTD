package td.teladoum.baobab.adapters;

import android.content.Context;
import android.view.ViewGroup;
import android.widget.ImageView;
import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;
import java.util.List;
import td.teladoum.baobab.utils.ImageUtils;

public class ImagePreviewPagerAdapter extends RecyclerView.Adapter<ImagePreviewPagerAdapter.ViewHolder> {
    private final Context context;
    private final List<String> imageList;

    public interface OnItemLongClickListener {
        boolean onLongClick(String imagePath);
    }

    private OnItemLongClickListener longClickListener;

    public void setOnItemLongClickListener(OnItemLongClickListener listener) {
        this.longClickListener = listener;
    }

    public ImagePreviewPagerAdapter(Context context, List<String> imageList) {
        this.context = context;
        this.imageList = imageList != null ? imageList : new java.util.ArrayList<>();
    }

    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        ImageView imageView = new ImageView(parent.getContext());
        imageView.setLayoutParams(new ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
        ));
        imageView.setScaleType(ImageView.ScaleType.FIT_CENTER);
        return new ViewHolder(imageView);
    }

    @Override
    public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
        String path = imageList.get(position);
        ImageUtils.loadFullImage(context, path, holder.imageView);
        ImageUtils.enablePinchToZoom(holder.imageView);

        holder.imageView.setOnLongClickListener(v -> {
            if (longClickListener != null) {
                return longClickListener.onLongClick(path);
            }
            return false;
        });
    }

    @Override
    public int getItemCount() {
        return imageList.size();
    }

    public static class ViewHolder extends RecyclerView.ViewHolder {
        public final ImageView imageView;
        public ViewHolder(@NonNull ImageView imageView) {
            super(imageView);
            this.imageView = imageView;
        }
    }
}
