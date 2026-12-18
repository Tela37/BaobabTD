package td.teladoum.baobab.utils;

import android.content.Context;
import android.os.Handler;
import android.os.Looper;
import android.widget.Toast;

import es.dmoral.toasty.Toasty;

public class ToastUtils {
    private static final Handler handler = new Handler(Looper.getMainLooper());

    public static void showSuccess(Context context, String message) {
        if (context == null) return;
        if (Looper.myLooper() == Looper.getMainLooper()) {
            try {
                Toasty.success(context, message, Toast.LENGTH_SHORT).show();
            } catch (Exception e) {
                e.printStackTrace();
            }
        } else {
            handler.post(() -> {
                try {
                    Toasty.success(context, message, Toast.LENGTH_SHORT).show();
                } catch (Exception e) {
                    e.printStackTrace();
                }
            });
        }
    }

    public static void showSuccess(Context context, int resId) {
        if (context == null) return;
        showSuccess(context, context.getString(resId));
    }

    public static void showError(Context context, String message) {
        if (context == null) return;
        if (Looper.myLooper() == Looper.getMainLooper()) {
            try {
                Toasty.error(context, message, Toast.LENGTH_SHORT).show();
            } catch (Exception e) {
                e.printStackTrace();
            }
        } else {
            handler.post(() -> {
                try {
                    Toasty.error(context, message, Toast.LENGTH_SHORT).show();
                } catch (Exception e) {
                    e.printStackTrace();
                }
            });
        }
    }

    public static void showError(Context context, int resId) {
        if (context == null) return;
        showError(context, context.getString(resId));
    }

    public static void showInfo(Context context, String message) {
        if (context == null) return;
        if (Looper.myLooper() == Looper.getMainLooper()) {
            try {
                Toasty.info(context, message, Toast.LENGTH_SHORT).show();
            } catch (Exception e) {
                e.printStackTrace();
            }
        } else {
            handler.post(() -> {
                try {
                    Toasty.info(context, message, Toast.LENGTH_SHORT).show();
                } catch (Exception e) {
                    e.printStackTrace();
                }
            });
        }
    }

    public static void showInfo(Context context, int resId) {
        if (context == null) return;
        showInfo(context, context.getString(resId));
    }

    public static void showWarning(Context context, String message) {
        if (context == null) return;
        if (Looper.myLooper() == Looper.getMainLooper()) {
            try {
                Toasty.warning(context, message, Toast.LENGTH_SHORT).show();
            } catch (Exception e) {
                e.printStackTrace();
            }
        } else {
            handler.post(() -> {
                try {
                    Toasty.warning(context, message, Toast.LENGTH_SHORT).show();
                } catch (Exception e) {
                    e.printStackTrace();
                }
            });
        }
    }

    public static void showWarning(Context context, int resId) {
        if (context == null) return;
        showWarning(context, context.getString(resId));
    }
}
