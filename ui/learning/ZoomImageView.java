package td.teladoum.baobab.ui.learning;

import android.content.Context;
import android.graphics.Matrix;
import android.graphics.drawable.Drawable;
import android.util.AttributeSet;
import android.view.GestureDetector;
import android.view.MotionEvent;
import android.view.ScaleGestureDetector;

import androidx.annotation.NonNull;
import androidx.appcompat.widget.AppCompatImageView;

/**
 * ImageView personnalisé permettant le zoom (pincement), le déplacement (pan)
 * et le double tap pour zoomer/dézoomer sur les pages PDF.
 */
public class ZoomImageView extends AppCompatImageView {

    private final Matrix matrix = new Matrix();
    private final Matrix savedMatrix = new Matrix();

    private static final int NONE = 0;
    private static final int DRAG = 1;
    private static final int ZOOM = 2;
    private int mode = NONE;

    private float startX = 0f, startY = 0f;
    private float minScale = 1f;
    private final float maxScale = 5f;
    private final float[] matrixValues = new float[9];

    private ScaleGestureDetector scaleGestureDetector;
    private GestureDetector gestureDetector;

    public ZoomImageView(Context context) {
        super(context);
        init(context);
    }

    public ZoomImageView(Context context, AttributeSet attrs) {
        super(context, attrs);
        init(context);
    }

    public ZoomImageView(Context context, AttributeSet attrs, int defStyleAttr) {
        super(context, attrs, defStyleAttr);
        init(context);
    }

    private void init(Context context) {
        setScaleType(ScaleType.MATRIX);
        scaleGestureDetector = new ScaleGestureDetector(context, new ScaleListener());
        gestureDetector = new GestureDetector(context, new GestureListener());
    }

    @Override
    protected void onLayout(boolean changed, int left, int top, int right, int bottom) {
        super.onLayout(changed, left, top, right, bottom);
        if (changed) {
            fitImageToView();
        }
    }

    public void fitImageToView() {
        Drawable drawable = getDrawable();
        if (drawable == null) return;

        int dWidth = drawable.getIntrinsicWidth();
        int dHeight = drawable.getIntrinsicHeight();
        int vWidth = getWidth();
        int vHeight = getHeight();

        if (dWidth <= 0 || dHeight <= 0 || vWidth <= 0 || vHeight <= 0) return;

        float scale;
        float dx;
        float dy;

        if ((float) dWidth / dHeight > (float) vWidth / vHeight) {
            scale = (float) vWidth / dWidth;
            dy = (vHeight - dHeight * scale) / 2f;
            dx = 0;
        } else {
            scale = (float) vHeight / dHeight;
            dx = (vWidth - dWidth * scale) / 2f;
            dy = 0;
        }

        matrix.reset();
        matrix.postScale(scale, scale);
        matrix.postTranslate(dx, dy);
        minScale = scale;
        setImageMatrix(matrix);
    }

    @Override
    public boolean performClick() {
        super.performClick();
        return true;
    }

    @Override
    public boolean onTouchEvent(MotionEvent event) {
        scaleGestureDetector.onTouchEvent(event);
        gestureDetector.onTouchEvent(event);

        matrix.getValues(matrixValues);
        float currentScale = matrixValues[Matrix.MSCALE_X];

        Drawable drawable = getDrawable();
        if (drawable == null) return true;

        int action = event.getAction();
        switch (action & MotionEvent.ACTION_MASK) {
            case MotionEvent.ACTION_DOWN:
                savedMatrix.set(matrix);
                startX = event.getX();
                startY = event.getY();
                mode = DRAG;
                break;

            case MotionEvent.ACTION_POINTER_DOWN:
                mode = ZOOM;
                break;

            case MotionEvent.ACTION_MOVE:
                if (mode == DRAG && currentScale > minScale) {
                    matrix.set(savedMatrix);
                    float deltaX = event.getX() - startX;
                    float deltaY = event.getY() - startY;
                    matrix.postTranslate(deltaX, deltaY);
                    checkBounds();
                    setImageMatrix(matrix);
                }
                break;

            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_POINTER_UP:
                if (mode == DRAG && Math.abs(event.getX() - startX) < 10 && Math.abs(event.getY() - startY) < 10) {
                    performClick();
                }
                mode = NONE;
                break;
        }
        return true;
    }

    private void checkBounds() {
        matrix.getValues(matrixValues);
        float currX = matrixValues[Matrix.MTRANS_X];
        float currY = matrixValues[Matrix.MTRANS_Y];
        float currentScale = matrixValues[Matrix.MSCALE_X];

        Drawable drawable = getDrawable();
        if (drawable == null) return;

        float width = drawable.getIntrinsicWidth() * currentScale;
        float height = drawable.getIntrinsicHeight() * currentScale;

        float vWidth = getWidth();
        float vHeight = getHeight();

        float deltaX = 0;
        float deltaY = 0;

        if (width < vWidth) {
            deltaX = (vWidth - width) / 2f - currX;
        } else {
            if (currX > 0) deltaX = -currX;
            if (currX + width < vWidth) deltaX = vWidth - (currX + width);
        }

        if (height < vHeight) {
            deltaY = (vHeight - height) / 2f - currY;
        } else {
            if (currY > 0) deltaY = -currY;
            if (currY + height < vHeight) deltaY = vHeight - (currY + height);
        }

        matrix.postTranslate(deltaX, deltaY);
    }

    private class ScaleListener extends ScaleGestureDetector.SimpleOnScaleGestureListener {
        @Override
        public boolean onScale(@NonNull ScaleGestureDetector detector) {
            matrix.getValues(matrixValues);
            float currentScale = matrixValues[Matrix.MSCALE_X];
            float newScale = currentScale * detector.getScaleFactor();

            if (newScale < minScale) {
                newScale = minScale;
            }
            if (newScale > maxScale) {
                newScale = maxScale;
            }

            float factor = newScale / currentScale;
            matrix.postScale(factor, factor, detector.getFocusX(), detector.getFocusY());
            checkBounds();
            setImageMatrix(matrix);
            return true;
        }
    }

    private class GestureListener extends GestureDetector.SimpleOnGestureListener {
        @Override
        public boolean onDoubleTap(@NonNull MotionEvent e) {
            matrix.getValues(matrixValues);
            float currentScale = matrixValues[Matrix.MSCALE_X];
            float targetScale = (currentScale < minScale * 2f) ? minScale * 2.5f : minScale;

            float factor = targetScale / currentScale;
            matrix.postScale(factor, factor, e.getX(), e.getY());
            checkBounds();
            setImageMatrix(matrix);
            return true;
        }

        @Override
        public boolean onSingleTapConfirmed(@NonNull MotionEvent e) {
            performClick();
            return super.onSingleTapConfirmed(e);
        }
    }
}
