package td.teladoum.baobab.adapters;

import android.view.LayoutInflater;
import android.view.MotionEvent;
import android.view.VelocityTracker;
import android.view.View;
import android.view.ViewConfiguration;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.github.chrisbanes.photoview.PhotoView;

import java.util.List;

import td.teladoum.baobab.R;
import td.teladoum.baobab.utils.ImageUtils;

public class FullScreenImagePagerAdapter
        extends RecyclerView.Adapter<FullScreenImagePagerAdapter.ImageHolder> {

    public interface OnVerticalSwipeListener {
        void onVerticalDrag(float deltaY);
        void onVerticalRelease(float deltaY, float velocityY);
    }

    private final List<String> imageList;
    private final OnVerticalSwipeListener swipeListener;

    public FullScreenImagePagerAdapter(
            List<String> imageList,
            OnVerticalSwipeListener swipeListener) {

        this.imageList = imageList;
        this.swipeListener = swipeListener;
    }

    @NonNull
    @Override
    public ImageHolder onCreateViewHolder(
            @NonNull ViewGroup parent,
            int viewType) {

        View view = LayoutInflater.from(parent.getContext())
                .inflate(
                        R.layout.item_fullscreen_image,
                        parent,
                        false);

        return new ImageHolder(view);
    }

    @Override
    public void onBindViewHolder(
            @NonNull ImageHolder holder,
            int position) {

        ImageUtils.loadFullImage(
                holder.itemView.getContext(),
                imageList.get(position),
                holder.photoView);

        holder.attachSwipeDetector(swipeListener);
    }

    @Override
    public int getItemCount() {
        return imageList != null
                ? imageList.size()
                : 0;
    }

    static class ImageHolder
            extends RecyclerView.ViewHolder {

        PhotoView photoView;

        private VelocityTracker velocityTracker;
        private float startX;
        private float startY;
        private boolean verticalDragStarted;

        ImageHolder(@NonNull View itemView) {
            super(itemView);

            photoView =
                    itemView.findViewById(
                            R.id.photoView);
        }

        void attachSwipeDetector(
                OnVerticalSwipeListener listener) {

            photoView.setOnTouchListener((v, event) -> {

                switch (event.getActionMasked()) {

                    case MotionEvent.ACTION_DOWN:

                        startX = event.getRawX();
                        startY = event.getRawY();

                        verticalDragStarted = false;

                        if (velocityTracker != null) {
                            velocityTracker.recycle();
                            velocityTracker = null;
                        }

                        velocityTracker = VelocityTracker.obtain();
                        velocityTracker.addMovement(event);

                        break;

                    case MotionEvent.ACTION_MOVE:

                        if (velocityTracker != null) {
                            velocityTracker.addMovement(event);
                        }

                        if (photoView.getScale() > 1f) {
                            return false;
                        }

                        float deltaX =
                                event.getRawX() - startX;

                        float deltaY =
                                event.getRawY() - startY;

                        int touchSlop =
                                ViewConfiguration
                                        .get(photoView.getContext())
                                        .getScaledTouchSlop();

                        if (!verticalDragStarted
                                && Math.abs(deltaY)
                                > Math.abs(deltaX)
                                && Math.abs(deltaY) > touchSlop) {

                            verticalDragStarted = true;
                        }

                        if (verticalDragStarted) {

                            if (listener != null) {
                                listener.onVerticalDrag(deltaY);
                            }

                            return true;
                        }

                        break;

                    case MotionEvent.ACTION_UP:

                    case MotionEvent.ACTION_CANCEL:

                        if (!verticalDragStarted) {

                            if (velocityTracker != null) {
                                velocityTracker.recycle();
                                velocityTracker = null;
                            }

                            return false;
                        }

                        float releaseDeltaY =
                                event.getRawY() - startY;

                        float velocityY = 0f;

                        if (velocityTracker != null) {

                            velocityTracker.addMovement(event);

                            velocityTracker.computeCurrentVelocity(1000);

                            velocityY =
                                    velocityTracker.getYVelocity();

                            velocityTracker.recycle();
                            velocityTracker = null;
                        }

                        if (listener != null) {

                            listener.onVerticalRelease(
                                    releaseDeltaY,
                                    velocityY);
                        }

                        return true;
                }

                return false;
            });
        }
    }
}
