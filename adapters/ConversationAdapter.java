package td.teladoum.baobab.adapters;

import android.animation.AnimatorSet;
import android.animation.ObjectAnimator;
import android.animation.ValueAnimator;
import android.graphics.Color;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.view.animation.AccelerateDecelerateInterpolator;
import android.widget.CheckBox;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.DiffUtil;
import androidx.recyclerview.widget.RecyclerView;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import td.teladoum.baobab.R;
import td.teladoum.baobab.models.ConversationItem;
import td.teladoum.baobab.utils.ImageUtils;

/**
 * Adaptateur RecyclerView pour l'affichage de la liste des conversations/discussions.
 * Prend en charge la mise à jour fluide (DiffUtil), le mode de sélection multiple,
 * les badges de messages non lus, les indicateurs de mode privé/épinglé (📌 🔒),
 * l'indicateur de présence en ligne (🟢) et l'animation des 3 points lors de la saisie (typing).
 */
public class ConversationAdapter extends RecyclerView.Adapter<ConversationAdapter.ViewHolder> {

    private final List<ConversationItem> conversationList;
    private final OnConversationClickListener listener;
    private OnConversationLongClickListener longClickListener;
    private OnSelectionChangedListener selectionChangedListener;

    private boolean selectionMode = false;
    private final Set<Integer> selectedIds = new HashSet<>();

    public ConversationAdapter(
            List<ConversationItem> conversationList,
            OnConversationClickListener listener) {
        this.conversationList = new ArrayList<>(conversationList);
        this.listener = listener;
    }

    public ConversationAdapter(
            List<ConversationItem> conversationList,
            OnConversationClickListener listener,
            OnConversationLongClickListener longClickListener) {
        this.conversationList = new ArrayList<>(conversationList);
        this.listener = listener;
        this.longClickListener = longClickListener;
    }

    public void setOnSelectionChangedListener(OnSelectionChangedListener listener) {
        this.selectionChangedListener = listener;
    }

    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_conversation, parent, false);
        return new ViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
        if (position < 0 || position >= conversationList.size()) {
            return;
        }

        ConversationItem conversation = conversationList.get(position);

        String userName = conversation.getUserName() == null ? holder.itemView.getContext().getString(R.string.adapter_conversation_default_user) : conversation.getUserName();
        String lastMessage = conversation.getLastMessage() == null ? holder.itemView.getContext().getString(R.string.adapter_conversation_no_message) : conversation.getLastMessage();

        holder.tvUserName.setText(userName);
        holder.tvLastMessage.setText(lastMessage);

        if (holder.viewOnlineIndicator != null) {
            holder.viewOnlineIndicator.setVisibility(conversation.isOnline() ? View.VISIBLE : View.GONE);
        }

        if (conversation.isTyping()) {
            if (holder.layoutTypingIndicator != null) {
                holder.layoutTypingIndicator.setVisibility(View.VISIBLE);
            }
            if (holder.tvLastMessage != null) {
                holder.tvLastMessage.setVisibility(View.GONE);
            }
            startTypingAnimationForHolder(holder);
        } else {
            if (holder.layoutTypingIndicator != null) {
                holder.layoutTypingIndicator.setVisibility(View.GONE);
            }
            if (holder.tvLastMessage != null) {
                holder.tvLastMessage.setVisibility(View.VISIBLE);
            }
            stopTypingAnimationForHolder(holder);
        }

        if (holder.tvLastMessageTime != null) {
            String timestamp = conversation.getLastMessageTime();
            if (timestamp != null && !timestamp.trim().isEmpty() && td.teladoum.baobab.utils.TimeUtils.isWithinHours(timestamp, 24)) {
                holder.tvLastMessageTime.setVisibility(View.VISIBLE);
                holder.tvLastMessageTime.setText(formatTimeOnly(timestamp));
            } else {
                holder.tvLastMessageTime.setVisibility(View.GONE);
            }
        }

        ImageUtils.loadProfileImage(
                holder.itemView.getContext(),
                conversation.getProfileImage(),
                holder.imgProfile
        );

        if (holder.tvPinStatus != null) {
            holder.tvPinStatus.setVisibility(conversation.isPinned() ? View.VISIBLE : View.GONE);
        }

        if (holder.tvLockStatus != null) {
            holder.tvLockStatus.setVisibility(conversation.isPrivate() ? View.VISIBLE : View.GONE);
        }

        if (selectionMode) {
            if (holder.cbSelect != null) {
                holder.cbSelect.setVisibility(View.VISIBLE);
                boolean isSelected = selectedIds.contains(conversation.getConversationId());
                holder.cbSelect.setChecked(isSelected);
            }
            boolean isSelected = selectedIds.contains(conversation.getConversationId());
            holder.itemView.setBackgroundColor(isSelected ? androidx.core.content.ContextCompat.getColor(holder.itemView.getContext(), R.color.color_status_blue_bg) : Color.TRANSPARENT);

            holder.itemView.setOnClickListener(v -> toggleSelection(conversation.getConversationId()));
            holder.itemView.setOnLongClickListener(v -> {
                toggleSelection(conversation.getConversationId());
                return true;
            });
        } else {
            if (holder.cbSelect != null) {
                holder.cbSelect.setVisibility(View.GONE);
            }
            holder.itemView.setBackgroundColor(Color.TRANSPARENT);

            holder.itemView.setOnClickListener(v -> {
                if (listener != null) {
                    listener.onConversationClick(conversation);
                }
            });

            holder.itemView.setOnLongClickListener(v -> {
                if (longClickListener != null) {
                    longClickListener.onConversationLongClick(conversation);
                    return true;
                }
                return false;
            });
        }

        if (conversation.getUnreadCount() > 0) {
            holder.tvUnreadCount.setVisibility(View.VISIBLE);
            holder.tvUnreadCount.setText(String.valueOf(conversation.getUnreadCount()));
        } else {
            holder.tvUnreadCount.setVisibility(View.GONE);
        }
    }

    @Override
    public void onViewRecycled(@NonNull ViewHolder holder) {
        super.onViewRecycled(holder);
        stopTypingAnimationForHolder(holder);
    }

    private void startTypingAnimationForHolder(ViewHolder holder) {
        if (holder.dot1 == null || holder.dot2 == null || holder.dot3 == null) return;
        if (holder.typingAnimatorSet != null && holder.typingAnimatorSet.isRunning()) {
            return;
        }

        ObjectAnimator anim1 = ObjectAnimator.ofFloat(holder.dot1, "translationY", 0f, -6f, 0f);
        anim1.setDuration(500);
        anim1.setRepeatCount(ValueAnimator.INFINITE);
        anim1.setInterpolator(new AccelerateDecelerateInterpolator());

        ObjectAnimator anim2 = ObjectAnimator.ofFloat(holder.dot2, "translationY", 0f, -6f, 0f);
        anim2.setDuration(500);
        anim2.setStartDelay(125);
        anim2.setRepeatCount(ValueAnimator.INFINITE);
        anim2.setInterpolator(new AccelerateDecelerateInterpolator());

        ObjectAnimator anim3 = ObjectAnimator.ofFloat(holder.dot3, "translationY", 0f, -6f, 0f);
        anim3.setDuration(500);
        anim3.setStartDelay(250);
        anim3.setRepeatCount(ValueAnimator.INFINITE);
        anim3.setInterpolator(new AccelerateDecelerateInterpolator());

        holder.typingAnimatorSet = new AnimatorSet();
        holder.typingAnimatorSet.playTogether(anim1, anim2, anim3);
        holder.typingAnimatorSet.start();
    }

    private void stopTypingAnimationForHolder(ViewHolder holder) {
        if (holder.typingAnimatorSet != null) {
            holder.typingAnimatorSet.cancel();
            holder.typingAnimatorSet = null;
        }
    }

    @Override
    public int getItemCount() {
        return conversationList.size();
    }

    public void updateConversations(List<ConversationItem> newItems) {
        if (newItems == null) return;
        if (newItems == this.conversationList) {
            notifyDataSetChanged();
            return;
        }
        DiffUtil.DiffResult diffResult = DiffUtil.calculateDiff(new ConversationDiffCallback(this.conversationList, newItems));
        this.conversationList.clear();
        this.conversationList.addAll(newItems);
        diffResult.dispatchUpdatesTo(this);
    }

    private static class ConversationDiffCallback extends DiffUtil.Callback {
        private final List<ConversationItem> oldList;
        private final List<ConversationItem> newList;

        public ConversationDiffCallback(List<ConversationItem> oldList, List<ConversationItem> newList) {
            this.oldList = oldList;
            this.newList = newList;
        }

        @Override
        public int getOldListSize() {
            return oldList != null ? oldList.size() : 0;
        }

        @Override
        public int getNewListSize() {
            return newList != null ? newList.size() : 0;
        }

        @Override
        public boolean areItemsTheSame(int oldItemPosition, int newItemPosition) {
            ConversationItem oldItem = oldList.get(oldItemPosition);
            ConversationItem newItem = newList.get(newItemPosition);
            return oldItem != null && newItem != null && oldItem.getConversationId() == newItem.getConversationId();
        }

        @Override
        public boolean areContentsTheSame(int oldItemPosition, int newItemPosition) {
            ConversationItem oldItem = oldList.get(oldItemPosition);
            ConversationItem newItem = newList.get(newItemPosition);
            if (oldItem == null || newItem == null) return false;

            return oldItem.getUnreadCount() == newItem.getUnreadCount()
                    && oldItem.isPrivate() == newItem.isPrivate()
                    && oldItem.isPinned() == newItem.isPinned()
                    && oldItem.isOnline() == newItem.isOnline()
                    && oldItem.isTyping() == newItem.isTyping()
                    && java.util.Objects.equals(oldItem.getLastMessage(), newItem.getLastMessage())
                    && java.util.Objects.equals(oldItem.getUserName(), newItem.getUserName());
        }
    }

    public boolean isSelectionMode() {
        return selectionMode;
    }

    public void setSelectionMode(boolean active) {
        this.selectionMode = active;
        if (!active) {
            selectedIds.clear();
        }
        notifyDataSetChanged();
        if (selectionChangedListener != null) {
            selectionChangedListener.onSelectionChanged(selectedIds.size());
        }
    }

    public void toggleSelection(int conversationId) {
        if (selectedIds.contains(conversationId)) {
            selectedIds.remove(conversationId);
        } else {
            selectedIds.add(conversationId);
        }
        notifyDataSetChanged();
        if (selectionChangedListener != null) {
            selectionChangedListener.onSelectionChanged(selectedIds.size());
        }
    }

    public void selectAll() {
        selectedIds.clear();
        for (ConversationItem item : conversationList) {
            selectedIds.add(item.getConversationId());
        }
        notifyDataSetChanged();
        if (selectionChangedListener != null) {
            selectionChangedListener.onSelectionChanged(selectedIds.size());
        }
    }

    public void clearSelection() {
        selectedIds.clear();
        notifyDataSetChanged();
        if (selectionChangedListener != null) {
            selectionChangedListener.onSelectionChanged(selectedIds.size());
        }
    }

    public Set<Integer> getSelectedIds() {
        return new HashSet<>(selectedIds);
    }

    public int getSelectedCount() {
        return selectedIds.size();
    }

    public void updateData(List<ConversationItem> newList) {
        DiffUtil.DiffResult diffResult = DiffUtil.calculateDiff(
                new ConversationDiffCallback(conversationList, newList)
        );

        conversationList.clear();
        conversationList.addAll(newList);
        diffResult.dispatchUpdatesTo(this);
    }

    public void addConversation(ConversationItem conversation) {
        conversationList.add(0, conversation);
        notifyItemInserted(0);
    }

    public void removeConversation(int position) {
        if (position >= 0 && position < conversationList.size()) {
            conversationList.remove(position);
            notifyItemRemoved(position);
        }
    }

    public ConversationItem getConversation(int position) {
        return conversationList.get(position);
    }

    private String formatTimeOnly(String dateTime) {
        try {
            if (dateTime == null || dateTime.trim().isEmpty()) return "";
            java.text.SimpleDateFormat sdf = new java.text.SimpleDateFormat("yyyy-MM-dd HH:mm:ss", java.util.Locale.getDefault());
            java.util.Date d = sdf.parse(dateTime);
            if (d == null) return "";
            java.text.SimpleDateFormat out = new java.text.SimpleDateFormat("HH:mm", java.util.Locale.getDefault());
            return out.format(d);
        } catch (Exception e) {
            return "";
        }
    }

    public static class ViewHolder extends RecyclerView.ViewHolder {
        final ImageView imgProfile;
        final View viewOnlineIndicator;
        final TextView tvUserName;
        final TextView tvLastMessage;
        final View layoutTypingIndicator;
        final View dot1, dot2, dot3;
        AnimatorSet typingAnimatorSet;
        TextView tvLastMessageTime;
        TextView tvUnreadCount;
        TextView tvPinStatus;
        TextView tvLockStatus;
        CheckBox cbSelect;

        public ViewHolder(@NonNull View itemView) {
            super(itemView);
            imgProfile = itemView.findViewById(R.id.imgProfile);
            viewOnlineIndicator = itemView.findViewById(R.id.viewOnlineIndicator);
            tvUserName = itemView.findViewById(R.id.tvUserName);
            tvLastMessage = itemView.findViewById(R.id.tvLastMessage);
            layoutTypingIndicator = itemView.findViewById(R.id.layoutTypingIndicator);
            dot1 = itemView.findViewById(R.id.dot1);
            dot2 = itemView.findViewById(R.id.dot2);
            dot3 = itemView.findViewById(R.id.dot3);
            tvLastMessageTime = itemView.findViewById(R.id.tvLastMessageTime);
            tvUnreadCount = itemView.findViewById(R.id.tvUnreadCount);
            tvPinStatus = itemView.findViewById(R.id.tvPinStatus);
            tvLockStatus = itemView.findViewById(R.id.tvLockStatus);
            cbSelect = itemView.findViewById(R.id.cbSelect);
        }
    }

    public interface OnConversationClickListener {
        void onConversationClick(ConversationItem conversation);
    }

    public interface OnConversationLongClickListener {
        void onConversationLongClick(ConversationItem conversation);
    }

    public interface OnSelectionChangedListener {
        void onSelectionChanged(int count);
    }
}
