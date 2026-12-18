package td.teladoum.baobab.adapters.diff;

import android.os.Bundle;

import androidx.recyclerview.widget.DiffUtil;

import java.util.List;
import java.util.Objects;

import td.teladoum.baobab.adapters.NotificationAdapter;
import td.teladoum.baobab.models.AppNotification;

public class NotificationDiffCallback extends DiffUtil.Callback {

    public static final String PAYLOAD_READ = "payload_read";

    private final List<NotificationAdapter.NotificationDisplayItem> oldList;
    private final List<NotificationAdapter.NotificationDisplayItem> newList;

    public NotificationDiffCallback(
            List<NotificationAdapter.NotificationDisplayItem> oldList,
            List<NotificationAdapter.NotificationDisplayItem> newList) {
        this.oldList = oldList;
        this.newList = newList;
    }

    @Override
    public int getOldListSize() {
        return oldList.size();
    }

    @Override
    public int getNewListSize() {
        return newList.size();
    }

    @Override
    public boolean areItemsTheSame(int oldPosition, int newPosition) {
        NotificationAdapter.NotificationDisplayItem oldItem = oldList.get(oldPosition);
        NotificationAdapter.NotificationDisplayItem newItem = newList.get(newPosition);

        if (oldItem.getType() != newItem.getType()) {
            return false;
        }

        if (oldItem.getType() == NotificationAdapter.NotificationDisplayItem.TYPE_HEADER) {
            return Objects.equals(oldItem.getHeaderTitle(), newItem.getHeaderTitle());
        } else if (oldItem.getType() == NotificationAdapter.NotificationDisplayItem.TYPE_NOTIFICATION) {
            AppNotification oldN = oldItem.getNotification();
            AppNotification newN = newItem.getNotification();
            if (oldN == null || newN == null) {
                return false;
            }
            return oldN.getId() == newN.getId();
        } else {
            return true;
        }
    }

    @Override
    public boolean areContentsTheSame(int oldPosition, int newPosition) {
        NotificationAdapter.NotificationDisplayItem oldItem = oldList.get(oldPosition);
        NotificationAdapter.NotificationDisplayItem newItem = newList.get(newPosition);

        if (oldItem.getType() != newItem.getType()) {
            return false;
        }

        if (oldItem.getType() == NotificationAdapter.NotificationDisplayItem.TYPE_HEADER) {
            return Objects.equals(oldItem.getHeaderTitle(), newItem.getHeaderTitle());
        } else if (oldItem.getType() == NotificationAdapter.NotificationDisplayItem.TYPE_NOTIFICATION) {
            AppNotification oldN = oldItem.getNotification();
            AppNotification newN = newItem.getNotification();
            if (oldN == null || newN == null) return false;

            return oldN.getId() == newN.getId()
                    && oldN.isRead() == newN.isRead()
                    && Objects.equals(oldN.getMessage(), newN.getMessage())
                    && Objects.equals(oldN.getSenderName(), newN.getSenderName())
                    && Objects.equals(oldN.getSenderAvatar(), newN.getSenderAvatar())
                    && Objects.equals(oldN.getCreatedAt(), newN.getCreatedAt());
        } else {
            return true;
        }
    }

    @Override
    public Object getChangePayload(int oldPosition, int newPosition) {
        Bundle bundle = new Bundle();
        NotificationAdapter.NotificationDisplayItem oldItem = oldList.get(oldPosition);
        NotificationAdapter.NotificationDisplayItem newItem = newList.get(newPosition);

        if (oldItem.getType() == NotificationAdapter.NotificationDisplayItem.TYPE_NOTIFICATION
                && newItem.getType() == NotificationAdapter.NotificationDisplayItem.TYPE_NOTIFICATION) {
            AppNotification oldN = oldItem.getNotification();
            AppNotification newN = newItem.getNotification();
            if (oldN != null && newN != null) {
                if (oldN.isRead() != newN.isRead()) {
                    bundle.putBoolean(PAYLOAD_READ, newN.isRead());
                }
            }
        }

        return bundle.isEmpty() ? null : bundle;
    }
}
