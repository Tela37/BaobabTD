package td.teladoum.baobab.helpers;

import android.content.Context;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.PopupWindow;
import android.widget.TextView;
import td.teladoum.baobab.R;

public class ReactionPopupDialog {

    public interface OnReactionSelectedListener {
        void onReactionSelected(String reactionType); // "LIKE", "LOVE", "HAHA", "WOW", "SAD", "ANGRY"
    }

    public static void show(Context context, View anchorView, OnReactionSelectedListener listener) {
        if (context == null || anchorView == null) return;

        View popupView = LayoutInflater.from(context).inflate(R.layout.dialog_reaction_popup, null);
        PopupWindow popupWindow = new PopupWindow(
                popupView,
                android.view.ViewGroup.LayoutParams.WRAP_CONTENT,
                android.view.ViewGroup.LayoutParams.WRAP_CONTENT,
                true
        );

        popupWindow.setTouchable(true);
        popupWindow.setOutsideTouchable(true);

        TextView btnLike = popupView.findViewById(R.id.btnReactLike);
        TextView btnLove = popupView.findViewById(R.id.btnReactLove);
        TextView btnHaha = popupView.findViewById(R.id.btnReactHaha);
        TextView btnWow = popupView.findViewById(R.id.btnReactWow);
        TextView btnSad = popupView.findViewById(R.id.btnReactSad);
        TextView btnAngry = popupView.findViewById(R.id.btnReactAngry);

        View.OnClickListener clickListener = v -> {
            popupWindow.dismiss();
            if (listener == null) return;
            int id = v.getId();
            if (id == R.id.btnReactLike) {
                listener.onReactionSelected("LIKE");
            } else if (id == R.id.btnReactLove) {
                listener.onReactionSelected("LOVE");
            } else if (id == R.id.btnReactHaha) {
                listener.onReactionSelected("HAHA");
            } else if (id == R.id.btnReactWow) {
                listener.onReactionSelected("WOW");
            } else if (id == R.id.btnReactSad) {
                listener.onReactionSelected("SAD");
            } else if (id == R.id.btnReactAngry) {
                listener.onReactionSelected("ANGRY");
            }
        };

        btnLike.setOnClickListener(clickListener);
        btnLove.setOnClickListener(clickListener);
        btnHaha.setOnClickListener(clickListener);
        btnWow.setOnClickListener(clickListener);
        btnSad.setOnClickListener(clickListener);
        btnAngry.setOnClickListener(clickListener);

        popupView.measure(View.MeasureSpec.UNSPECIFIED, View.MeasureSpec.UNSPECIFIED);
        int offsetX = (anchorView.getWidth() - popupView.getMeasuredWidth()) / 2;
        int offsetY = -(popupView.getMeasuredHeight() + anchorView.getHeight() + 16);

        popupWindow.showAsDropDown(anchorView, offsetX, offsetY);
    }
}
