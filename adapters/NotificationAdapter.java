package td.teladoum.baobab.adapters;

import android.content.Context;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.ImageView;
import android.widget.PopupMenu;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.core.content.ContextCompat;
import androidx.recyclerview.widget.DiffUtil;
import androidx.recyclerview.widget.RecyclerView;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

import td.teladoum.baobab.R;
import td.teladoum.baobab.data.repository.RepositoryCallback;
import td.teladoum.baobab.models.AppNotification;
import td.teladoum.baobab.repositories.NotificationRepository;
import td.teladoum.baobab.utils.ImageUtils;

/**
 * Liste des notifications avec sections Nouveau / Aujourd'hui, menu et pagination.
 * Compatible avec le constructeur utilise dans NotificationActivity.
 */
public class NotificationAdapter extends RecyclerView.Adapter<RecyclerView.ViewHolder> {

    public static class NotificationDisplayItem {
        public static final int TYPE_HEADER = 0;
        public static final int TYPE_NOTIFICATION = 1;
        public static final int TYPE_FOOTER = 2;

        private final int type;
        private final String headerTitle;
        private final AppNotification notification;

        public NotificationDisplayItem(String title) {
            type = TYPE_HEADER;
            headerTitle = title;
            notification = null;
        }

        public NotificationDisplayItem(AppNotification notification) {
            type = TYPE_NOTIFICATION;
            headerTitle = null;
            this.notification = notification;
        }

        public NotificationDisplayItem(int footerType) {
            type = TYPE_FOOTER;
            headerTitle = null;
            notification = null;
        }

        public int getType() { return type; }
        public String getHeaderTitle() { return headerTitle; }
        public AppNotification getNotification() { return notification; }
    }

    public interface OnNotificationClickListener {
        void onNotificationClick(AppNotification notification);
    }

    private final Context context;
    private final NotificationRepository notificationRepository;
    private final OnNotificationClickListener listener;
    private final Runnable onPreviousClickListener;
    private final List<AppNotification> sourceNotifications = new ArrayList<>();
    private final List<NotificationDisplayItem> displayItems = new ArrayList<>();

    public NotificationAdapter(Context context, List<AppNotification> notifications,
                               OnNotificationClickListener listener,
                               Runnable onPreviousClickListener) {
        this.context = context;
        this.listener = listener;
        this.onPreviousClickListener = onPreviousClickListener;
        this.notificationRepository = new NotificationRepository(context);
        updateData(notifications);
    }

    public void updateData(List<AppNotification> notifications) {
        // Copie de la source : l'Activity peut reutiliser et modifier sa propre liste.
        sourceNotifications.clear();
        if (notifications != null) sourceNotifications.addAll(notifications);

        List<NotificationDisplayItem> updated = new ArrayList<>();
        List<AppNotification> unread = new ArrayList<>();
        List<AppNotification> read = new ArrayList<>();

        for (AppNotification notification : sourceNotifications) {
            if (notification == null) continue;
            // Les anciennes lignes conservent un instantane des valeurs : DiffUtil
            // peut alors detecter correctement le changement isRead.
            if (notification.isRead()) read.add(copyOf(notification));
            else unread.add(copyOf(notification));
        }

        if (!unread.isEmpty()) {
            updated.add(new NotificationDisplayItem(context.getString(R.string.notification_new)));
            for (AppNotification notification : unread) {
                updated.add(new NotificationDisplayItem(notification));
            }
        }
        if (!read.isEmpty()) {
            updated.add(new NotificationDisplayItem(context.getString(R.string.notification_today)));
            for (AppNotification notification : read) {
                updated.add(new NotificationDisplayItem(notification));
            }
        }
        if (!unread.isEmpty() || !read.isEmpty()) {
            updated.add(new NotificationDisplayItem(NotificationDisplayItem.TYPE_FOOTER));
        }

        final List<NotificationDisplayItem> previous = new ArrayList<>(displayItems);
        DiffUtil.DiffResult diff = DiffUtil.calculateDiff(new DiffUtil.Callback() {
            @Override public int getOldListSize() { return previous.size(); }
            @Override public int getNewListSize() { return updated.size(); }

            @Override public boolean areItemsTheSame(int oldPosition, int newPosition) {
                NotificationDisplayItem a = previous.get(oldPosition);
                NotificationDisplayItem b = updated.get(newPosition);
                if (a.getType() != b.getType()) return false;
                if (a.getType() == NotificationDisplayItem.TYPE_NOTIFICATION) {
                    AppNotification x = a.getNotification();
                    AppNotification y = b.getNotification();
                    return x != null && y != null && x.getId() == y.getId()
                            && x.getRecipientId() == y.getRecipientId();
                }
                if (a.getType() == NotificationDisplayItem.TYPE_HEADER) {
                    return Objects.equals(a.getHeaderTitle(), b.getHeaderTitle());
                }
                return true;
            }

            @Override public boolean areContentsTheSame(int oldPosition, int newPosition) {
                NotificationDisplayItem a = previous.get(oldPosition);
                NotificationDisplayItem b = updated.get(newPosition);
                if (a.getType() != b.getType()) return false;
                if (a.getType() != NotificationDisplayItem.TYPE_NOTIFICATION) {
                    return Objects.equals(a.getHeaderTitle(), b.getHeaderTitle());
                }
                AppNotification x = a.getNotification();
                AppNotification y = b.getNotification();
                return x != null && y != null
                        && x.isRead() == y.isRead()
                        && Objects.equals(x.getMessage(), y.getMessage())
                        && Objects.equals(x.getCreatedAt(), y.getCreatedAt())
                        && Objects.equals(x.getSenderName(), y.getSenderName())
                        && Objects.equals(x.getSenderAvatar(), y.getSenderAvatar())
                        && Objects.equals(x.getType(), y.getType())
                        && Objects.equals(x.getTargetType(), y.getTargetType())
                        && x.getTargetId() == y.getTargetId();
            }
        });
        displayItems.clear();
        displayItems.addAll(updated);
        diff.dispatchUpdatesTo(this);
    }

    private static AppNotification copyOf(AppNotification n) {
        AppNotification copy = new AppNotification(n.getId(), n.getRecipientId(),
                n.getSenderId(), n.getSenderName(), n.getSenderAvatar(), n.getType(),
                n.getTargetType(), n.getTargetId(), n.getMessage(), n.isRead(),
                n.getCreatedAt());
        copy.setSenderFirebaseUid(n.getSenderFirebaseUid());
        copy.setRecipientFirebaseUid(n.getRecipientFirebaseUid());
        return copy;
    }

    @Override
    public int getItemViewType(int position) {
        return displayItems.get(position).getType();
    }

    @NonNull
    @Override
    public RecyclerView.ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        LayoutInflater inflater = LayoutInflater.from(parent.getContext());
        if (viewType == NotificationDisplayItem.TYPE_HEADER) {
            return new HeaderViewHolder(inflater.inflate(
                    R.layout.item_notification_header, parent, false));
        }
        if (viewType == NotificationDisplayItem.TYPE_FOOTER) {
            return new FooterViewHolder(inflater.inflate(
                    R.layout.item_notification_footer, parent, false));
        }
        return new NotificationViewHolder(inflater.inflate(
                R.layout.item_notification, parent, false));
    }

    @Override
    public void onBindViewHolder(@NonNull RecyclerView.ViewHolder holder, int position) {
        NotificationDisplayItem row = displayItems.get(position);
        if (holder instanceof HeaderViewHolder) {
            ((HeaderViewHolder) holder).tvHeader.setText(row.getHeaderTitle());
            return;
        }
        if (holder instanceof FooterViewHolder) {
            ((FooterViewHolder) holder).btnPrevious.setOnClickListener(v -> {
                if (onPreviousClickListener != null) onPreviousClickListener.run();
            });
            return;
        }
        if (!(holder instanceof NotificationViewHolder)) return;
        NotificationViewHolder viewHolder = (NotificationViewHolder) holder;
        AppNotification notification = row.getNotification();
        if (notification == null) return;

        viewHolder.tvMessage.setText(notification.getMessage() == null
                ? "" : notification.getMessage());
        viewHolder.tvTime.setText(notification.getCreatedAt() == null
                ? "" : notification.getCreatedAt());
        viewHolder.layoutRoot.setBackgroundColor(ContextCompat.getColor(context,
                notification.isRead() ? R.color.white : R.color.unread_notification_bg));
        ImageUtils.loadProfileImage(context, notification.getSenderAvatar(), viewHolder.imgAvatar);

        viewHolder.itemView.setOnClickListener(v -> {
            if (listener != null) listener.onNotificationClick(notification);
        });
        viewHolder.imgMenu.setOnClickListener(v -> showMenu(v, notification));
    }

    private void showMenu(View anchor, AppNotification notification) {
        PopupMenu popup = new PopupMenu(anchor.getContext(), anchor);
        if (!notification.isRead()) {
            popup.getMenu().add("Marquer comme lu");
        }
        // La suppression n'est pas exposee tant qu'un delete Firebase complet
        // n'existe pas dans NotificationRepository.
        popup.setOnMenuItemClickListener(item -> {
            if (!context.getString(R.string.adapter_notification_mark_as_read).contentEquals(item.getTitle())) return false;
            notificationRepository.markAsRead(notification.getId(),
                    new RepositoryCallback<Boolean>() {
                        @Override public void onSuccess(Boolean result) {
                            for (AppNotification item : sourceNotifications) {
                                if (item != null && item.getId() == notification.getId()
                                        && item.getRecipientId() == notification.getRecipientId()) {
                                    item.setRead(true);
                                }
                            }
                            updateData(new ArrayList<>(sourceNotifications));
                        }
                        @Override public void onError(String message, Exception error) {
                            Toast.makeText(context, message != null ? message
                                    : context.getString(R.string.adapter_notification_mark_read_error), Toast.LENGTH_SHORT).show();
                        }
                    });
            return true;
        });
        if (popup.getMenu().size() > 0) popup.show();
    }

    @Override
    public int getItemCount() {
        return displayItems.size();
    }

    public static class HeaderViewHolder extends RecyclerView.ViewHolder {
        final TextView tvHeader;
        public HeaderViewHolder(@NonNull View itemView) {
            super(itemView);
            tvHeader = itemView.findViewById(R.id.tvSectionHeader);
        }
    }

    public static class NotificationViewHolder extends RecyclerView.ViewHolder {
        final View layoutRoot;
        final ImageView imgAvatar;
        final TextView tvMessage;
        final TextView tvTime;
        final ImageView imgMenu;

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
        final Button btnPrevious;
        public FooterViewHolder(@NonNull View itemView) {
            super(itemView);
            btnPrevious = itemView.findViewById(R.id.btnViewPreviousNotifications);
        }
    }
}
