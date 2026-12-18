package td.teladoum.baobab.utils;

import android.app.Activity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;

import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;

/**
 * WindowUtils
 *
 * Gestion centralisée de l'adaptation des écrans
 * pour l'application Baobab TD.
 */
public final class WindowUtils {

    private WindowUtils() {
    }

    public static void prepareWindow(Activity activity) {
        if (activity == null) {
            return;
        }

        WindowCompat.setDecorFitsSystemWindows(
                activity.getWindow(),
                false
        );
    }

    public static void applyToActivity(Activity activity) {
        if (activity == null) {
            return;
        }

        ViewGroup content = activity.findViewById(
                android.R.id.content
        );

        if (content == null || content.getChildCount() == 0) {
            return;
        }

        View rootView = content.getChildAt(0);

        applyToRoot(rootView);
    }

    public static void setupEdgeToEdge(Activity activity) {
        if (activity == null) {
            return;
        }

        prepareWindow(activity);
        applyToActivity(activity);
    }

    public static void applyToRoot(View root) {
        if (root == null) {
            return;
        }

        final int initialLeft =
                root.getPaddingLeft();

        final int initialTop =
                root.getPaddingTop();

        final int initialRight =
                root.getPaddingRight();

        final int initialBottom =
                root.getPaddingBottom();

        ViewCompat.setOnApplyWindowInsetsListener(
                root,
                (view, windowInsets) -> {

                    Insets systemInsets =
                            windowInsets.getInsets(
                                    WindowInsetsCompat.Type.systemBars()
                                            | WindowInsetsCompat.Type.displayCutout()
                            );

                    Insets keyboardInsets =
                            windowInsets.getInsets(
                                    WindowInsetsCompat.Type.ime()
                            );

                    int bottomInset = Math.max(
                            systemInsets.bottom,
                            keyboardInsets.bottom
                    );

                    view.setPadding(
                            initialLeft + systemInsets.left,
                            initialTop + systemInsets.top,
                            initialRight + systemInsets.right,
                            initialBottom + bottomInset
                    );

                    return windowInsets;
                }
        );

        ViewCompat.requestApplyInsets(root);
    }

    /**
     * Rend n'importe quelle vue (ex: FloatingActionButton) déplaçable (movable / draggable) par l'utilisateur.
     */
    public static void makeViewMovable(View view) {
        if (view == null) return;
        view.setOnTouchListener(new View.OnTouchListener() {
            private float dX, dY;
            private float lastX, lastY;
            private boolean isDragging = false;

            @Override
            public boolean onTouch(View v, MotionEvent event) {
                switch (event.getAction()) {
                    case MotionEvent.ACTION_DOWN:
                        dX = v.getX() - event.getRawX();
                        dY = v.getY() - event.getRawY();
                        lastX = event.getRawX();
                        lastY = event.getRawY();
                        isDragging = false;
                        return true;

                    case MotionEvent.ACTION_MOVE:
                        float newX = event.getRawX() + dX;
                        float newY = event.getRawY() + dY;

                        View parent = (View) v.getParent();
                        if (parent != null) {
                            newX = Math.max(0, Math.min(newX, parent.getWidth() - v.getWidth()));
                            newY = Math.max(0, Math.min(newY, parent.getHeight() - v.getHeight()));
                        }

                        v.setX(newX);
                        v.setY(newY);

                        if (Math.abs(event.getRawX() - lastX) > 5 || Math.abs(event.getRawY() - lastY) > 5) {
                            isDragging = true;
                        }
                        return true;

                    case MotionEvent.ACTION_UP:
                        if (!isDragging) {
                            v.performClick();
                        }
                        return true;
                }
                return false;
            }
        });
    }
}
