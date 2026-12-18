package td.teladoum.baobab.adapters;

import android.content.Context;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.core.content.ContextCompat;
import androidx.recyclerview.widget.DiffUtil;
import androidx.recyclerview.widget.RecyclerView;

import java.util.ArrayList;
import java.util.List;

import td.teladoum.baobab.R;
import td.teladoum.baobab.adapters.diff.NotificationDiffCallback;
import td.teladoum.baobab.models.AppNotification;
import td.teladoum.baobab.utils.ImageUtils;

/**
 * Adaptateur RecyclerView pour l'affichage de la liste des notifications avec en-têtes de section et pied de page.
 */
public class NotificationAdapter extends RecyclerView.Adapter<RecyclerView.ViewHolder> {

    public static class NotificationDisplayItem {
        public static final int TYPE_HEADER = 0;
        public static final int TYPE_NOTIFICATION = 1;
        public static final int TYPE_FOOTER = 2;

        private final int type;
        private String headerTitle;
        private AppNotification notification;

        public NotificationDisplayItem(String headerTitle) {
            this.type = TYPE_HEADER;
            this.headerTitle = headerTitle;
        }

        public NotificationDisplayItem(AppNotification notification) {
            this.type = TYPE_NOTIFICATION;
            this.notification = notification;
        }

        public NotificationDisplayItem(int footerType) {
            this.type = TYPE_FOOTER;
        }

        public int getType() { return type; }
        public String getHeaderTitle() { return headerTitle; }
        public AppNotification getNotification() { return notification; }
    }

    private final Context context;
    private final List<NotificationDisplayItem> displayItems = new ArrayList<>();
    private final OnNotificationClickListener listener;
    private final Runnable onPreviousClickListener;

    public interface OnNotificationClickListener {
        void onNotificationClick(AppNotification notification);
    }

    public NotificationAdapter(Context context, List<AppNotification> rawNotifications, OnNotificationClickListener listener, Runnable onPreviousClickListener) {
        this.context = context;
        this.listener = listener;
        this.onPreviousClickListener = onPreviousClickListener;
        updateData(rawNotifications);
    }

    /**
     * Met à jour et groupe les notifications par date (Nouveau, Aujourd'hui, etc.)
     * avec insertion d'en-têtes et de boutons de pagination.
     */
    public void updateData(List<AppNotification> rawNotifications) {
        List<NotificationDisplayItem> newDisplayItems = new ArrayList<>();
        if (rawNotifications != null && !rawNotifications.isEmpty()) {
            List<AppNotification> unreadList = new ArrayList<>();
            List<AppNotification> todayList = new ArrayList<>();

            for (AppNotification notif : rawNotifications) {
                if (notif != null) {
                    if (!notif.isRead()) {
                        unreadList.add(notif);
                    } else {
                        todayList.add(notif);
                    }
                }
            }

            if (!unreadList.isEmpty()) {
                String newText = context != null ? context.getString(R.string.notification_new) : "Nouveau";
                newDisplayItems.add(new NotificationDisplayItem(newText));
                for (AppNotification n : unreadList) {
                    newDisplayItems.add(new NotificationDisplayItem(n));
                }
            }

            if (!todayList.isEmpty()) {
                String todayText = context != null ? context.getString(R.string.notification_today) : "Aujourd'hui";
                newDisplayItems.add(new NotificationDisplayItem(todayText));
                for (AppNotification n : todayList) {
                    newDisplayItems.add(new NotificationDisplayItem(n));
                }
            }

            // Footer
            newDisplayItems.add(new NotificationDisplayItem(NotificationDisplayItem.TYPE_FOOTER));
        }

        DiffUtil.DiffResult diffResult = DiffUtil.calculateDiff(
                new NotificationDiffCallback(
                        new ArrayList<>(displayItems),
                        newDisplayItems
                )
        );

        displayItems.clear();
        displayItems.addAll(newDisplayItems);
        diffResult.dispatchUpdatesTo(this);
    }

    /**
     * Détermine le type de vue (en-tête, notification, pied de page).
     */
    @Override
    public int getItemViewType(int position) {
        return displayItems.get(position).getType();
    }

    @NonNull
    @Override
    public RecyclerView.ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        LayoutInflater inflater = LayoutInflater.from(parent.getContext());
        if (viewType == NotificationDisplayItem.TYPE_HEADER) {
            View view = inflater.inflate(R.layout.item_notification_header, parent, false);
            return new HeaderViewHolder(view);
        } else if (viewType == NotificationDisplayItem.TYPE_FOOTER) {
            View view = inflater.inflate(R.layout.item_notification_footer, parent, false);
            return new FooterViewHolder(view);
        } else {
            View view = inflater.inflate(R.layout.item_notification, parent, false);
            return new NotificationViewHolder(view);
        }
    }

    @Override
    public void onBindViewHolder(@NonNull RecyclerView.ViewHolder holder, int position, @NonNull List<Object> payloads) {
        if (payloads.isEmpty()) {
            onBindViewHolder(holder, position);
            return;
        }

        Object payload = payloads.get(0);
        if (!(payload instanceof Bundle)) {
            onBindViewHolder(holder, position);
            return;
        }

        Bundle bundle = (Bundle) payload;
        NotificationDisplayItem item = displayItems.get(position);

        if (holder instanceof NotificationViewHolder && item.getNotification() != null) {
            AppNotification notification = item.getNotification();
            NotificationViewHolder nHolder = (NotificationViewHolder) holder;
            Context ctx = nHolder.itemView.getContext();
            if (bundle.containsKey(NotificationDiffCallback.PAYLOAD_READ)) {
                if (notification.isRead()) {
                    nHolder.layoutRoot.setBackgroundColor(ContextCompat.getColor(ctx, R.color.white));
                } else {
                    nHolder.layoutRoot.setBackgroundColor(ContextCompat.getColor(ctx, R.color.unread_notification_bg));
                }
            }
        }
    }

    /**
     * Lie les données de la notification ou de l'en-tête à la vue correspondante.
     */
    @Override
    public void onBindViewHolder(@NonNull RecyclerView.ViewHolder holder, int position) {
        NotificationDisplayItem item = displayItems.get(position);

        if (holder instanceof HeaderViewHolder) {
            ((HeaderViewHolder) holder).tvHeader.setText(item.getHeaderTitle());
        } else if (holder instanceof NotificationViewHolder) {
            AppNotification notification = item.getNotification();
            NotificationViewHolder nHolder = (NotificationViewHolder) holder;

            if (notification != null) {
                nHolder.tvMessage.setText(notification.getMessage());
                nHolder.tvTime.setText(notification.getCreatedAt());

                Context ctx = nHolder.itemView.getContext();
                if (!notification.isRead()) {
                    nHolder.layoutRoot.setBackgroundColor(ContextCompat.getColor(ctx, R.color.unread_notification_bg)); // Light blue tint for new/unread
                } else {
                    nHolder.layoutRoot.setBackgroundColor(ContextCompat.getColor(ctx, R.color.white)); // White for read
                }

                ImageUtils.loadProfileImage(nHolder.itemView.getContext(), notification.getSenderAvatar(), nHolder.imgAvatar);

                nHolder.itemView.setOnClickListener(v -> {
                    if (listener != null) {
                        listener.onNotificationClick(notification);
                    }
                });

                nHolder.imgMenu.setOnClickListener(v -> {
                    android.widget.PopupMenu popup = new android.widget.PopupMenu(v.getContext(), v);
                    popup.getMenu().add("Marquer comme lu");
                    popup.getMenu().add("Supprimer");
                    popup.setOnMenuItemClickListener(menuItem -> {
                        if (menuItem.getTitle().equals("Marquer comme lu")) {
                            notification.setRead(true);
                            notifyItemChanged(position);
                        }
                        return true;
                    });
                    popup.show();
                });
            }
        } else if (holder instanceof FooterViewHolder) {
            ((FooterViewHolder) holder).btnPrevious.setOnClickListener(v -> {
                if (onPreviousClickListener != null) {
                    onPreviousClickListener.run();
                }
            });
        }
    }

    /**
     * Retourne le nombre total d'éléments affichés dans l'adaptateur.
     */
    @Override
    public int getItemCount() {
        return displayItems.size();
    }

    public static class HeaderViewHolder extends RecyclerView.ViewHolder {
        TextView tvHeader;
        public HeaderViewHolder(@NonNull View itemView) {
            super(itemView);
            tvHeader = itemView.findViewById(R.id.tvSectionHeader);
        }
    }

    public static class NotificationViewHolder extends RecyclerView.ViewHolder {
        View layoutRoot;
        ImageView imgAvatar;
        TextView tvMessage;
        TextView tvTime;
        ImageView imgMenu;

        public NotificationViewHolder(@NonNull View itemView) {
            super(itemView);
            layoutRoot = itemView.findViewById(R.id.layoutNotificationRoot);
            imgAvatar = itemView.findViewById(R.id.imgNotificationAvatar);
            tvMessage = itemView.findViewById(R.id.tvNotificationMessage);
            tvTime = itemView.findViewById(R.id.tvNotificationTime);
            imgMenu = itemView.findViewById(R.id.imgNotificationMenu);
        }
    }

    public static class FooterViewHolder extends RecyclerView.ViewHolder {
        Button btnPrevious;
        public FooterViewHolder(@NonNull View itemView) {
            super(itemView);
            btnPrevious = itemView.findViewById(R.id.btnViewPreviousNotifications);
        }
    }
}
