package td.teladoum.baobab.adapters;

import android.content.Context;
import android.graphics.Color;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.core.content.ContextCompat;
import androidx.recyclerview.widget.RecyclerView;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.List;
import java.util.Locale;

import td.teladoum.baobab.R;
import td.teladoum.baobab.models.Message;
import td.teladoum.baobab.utils.ImageUtils;
import td.teladoum.baobab.utils.ToastUtils;

/**
 * Adaptateur RecyclerView pour l'affichage des messages dans le Chat.
 * Gère les deux types de vues : messages envoyés (droite) et reçus (gauche),
 * les statuts de lecture (✓/✓✓ bleu), les réponses ciblées (Quote Reply) et les réactions émojis.
 */
public class ChatAdapter extends RecyclerView.Adapter<RecyclerView.ViewHolder> {

    private static final int VIEW_TYPE_SENT = 1;
    private static final int VIEW_TYPE_RECEIVED = 2;

    private final List<Message> messageList;
    private final int currentUserId;
    private String receiverProfileImage;
    private String receiverName;
    private String currentUserProfileImage;
    private boolean hideSeenAvatar = false;
    private boolean readReceiptsEnabled = true;

    public void setReadReceiptsEnabled(boolean enabled) {
        this.readReceiptsEnabled = enabled;
        notifyDataSetChanged();
    }

    public void setHideSeenAvatar(boolean hide) {
        this.hideSeenAvatar = hide;
        notifyDataSetChanged();
    }

    public void setReceiverName(String receiverName) {
        this.receiverName = receiverName;
    }

    public void setCurrentUserProfileImage(String currentUserProfileImage) {
        this.currentUserProfileImage = currentUserProfileImage;
        notifyDataSetChanged();
    }
    private OnMessageLongClickListener longClickListener;
    private OnMessageDoubleClickListener doubleClickListener;
    private OnImageClickListener imageClickListener;
    private OnVideoClickListener videoClickListener;
    private OnAudioClickListener audioClickListener;
    private OnCallbackClickListener callbackClickListener;

    public interface OnMessageLongClickListener {
        void onMessageLongClick(Message message);
    }

    public interface OnMessageDoubleClickListener {
        void onMessageDoubleClick(Message message);
    }

    public interface OnImageClickListener {
        void onImageClick(String imagePath);
    }

    public interface OnVideoClickListener {
        void onVideoClick(String videoPath);
    }

    public interface OnAudioClickListener {
        void onAudioClick(String audioPath, td.teladoum.baobab.views.WaveformView waveformView);
    }

    public interface OnCallbackClickListener {
        void onCallbackClick(Message message);
    }

    public interface OnQuoteClickListener {
        void onQuoteClick(Message message);
    }

    private OnQuoteClickListener quoteClickListener;
    public void setOnQuoteClickListener(OnQuoteClickListener listener) {
        this.quoteClickListener = listener;
    }

    public void setOnCallbackClickListener(OnCallbackClickListener listener) {
        this.callbackClickListener = listener;
    }

    public ChatAdapter(List<Message> messageList,
                       int currentUserId) {
        this.messageList = messageList;
        this.currentUserId = currentUserId;
    }

    public ChatAdapter(List<Message> messageList,
                       int currentUserId,
                       OnMessageLongClickListener longClickListener) {
        this.messageList = messageList;
        this.currentUserId = currentUserId;
        this.longClickListener = longClickListener;
    }

    public ChatAdapter(List<Message> messageList,
                       int currentUserId,
                       OnMessageLongClickListener longClickListener,
                       OnMessageDoubleClickListener doubleClickListener) {
        this.messageList = messageList;
        this.currentUserId = currentUserId;
        this.longClickListener = longClickListener;
        this.doubleClickListener = doubleClickListener;
    }

    public ChatAdapter(List<Message> messageList,
                       int currentUserId,
                       OnMessageLongClickListener longClickListener,
                       OnImageClickListener imageClickListener) {
        this.messageList = messageList;
        this.currentUserId = currentUserId;
        this.longClickListener = longClickListener;
        this.imageClickListener = imageClickListener;
    }

    public ChatAdapter(List<Message> messageList,
                       int currentUserId,
                       OnMessageLongClickListener longClickListener,
                       OnMessageDoubleClickListener doubleClickListener,
                       OnImageClickListener imageClickListener,
                       OnVideoClickListener videoClickListener,
                       OnAudioClickListener audioClickListener) {
        this.messageList = messageList;
        this.currentUserId = currentUserId;
        this.longClickListener = longClickListener;
        this.doubleClickListener = doubleClickListener;
        this.imageClickListener = imageClickListener;
        this.videoClickListener = videoClickListener;
        this.audioClickListener = audioClickListener;
    }

    public ChatAdapter(List<Message> messageList,
                       int currentUserId,
                       OnMessageLongClickListener longClickListener,
                       OnImageClickListener imageClickListener,
                       OnVideoClickListener videoClickListener,
                       OnAudioClickListener audioClickListener) {
        this.messageList = messageList;
        this.currentUserId = currentUserId;
        this.longClickListener = longClickListener;
        this.imageClickListener = imageClickListener;
        this.videoClickListener = videoClickListener;
        this.audioClickListener = audioClickListener;
    }

    public void setOnMessageLongClickListener(OnMessageLongClickListener longClickListener) {
        this.longClickListener = longClickListener;
    }

    public void setOnMessageDoubleClickListener(OnMessageDoubleClickListener doubleClickListener) {
        this.doubleClickListener = doubleClickListener;
    }

    public void updateMessages(List<Message> newMessages) {
        if (newMessages == null) return;
        if (newMessages == this.messageList) {
            notifyDataSetChanged();
            return;
        }
        androidx.recyclerview.widget.DiffUtil.DiffResult diffResult = androidx.recyclerview.widget.DiffUtil.calculateDiff(new MessageDiffCallback(this.messageList, newMessages));
        this.messageList.clear();
        this.messageList.addAll(newMessages);
        diffResult.dispatchUpdatesTo(this);
    }

    private static class MessageDiffCallback extends androidx.recyclerview.widget.DiffUtil.Callback {
        private final List<Message> oldList;
        private final List<Message> newList;

        public MessageDiffCallback(List<Message> oldList, List<Message> newList) {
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
            Message oldMsg = oldList.get(oldItemPosition);
            Message newMsg = newList.get(newItemPosition);
            return oldMsg != null && newMsg != null && oldMsg.getId() == newMsg.getId();
        }

        @Override
        public boolean areContentsTheSame(int oldItemPosition, int newItemPosition) {
            Message oldMsg = oldList.get(oldItemPosition);
            Message newMsg = newList.get(newItemPosition);
            if (oldMsg == null || newMsg == null) return false;

            return oldMsg.isRead() == newMsg.isRead()
                    && java.util.Objects.equals(oldMsg.getMessage(), newMsg.getMessage())
                    && java.util.Objects.equals(oldMsg.getReaction(), newMsg.getReaction())
                    && java.util.Objects.equals(oldMsg.getImagePath(), newMsg.getImagePath());
        }
    }

    public void setReceiverProfileImage(String profileImage) {
        this.receiverProfileImage = profileImage;
        notifyDataSetChanged();
    }

    @Override
    public int getItemViewType(int position) {
        Message message = messageList.get(position);
        if (message.getSenderId() == currentUserId) {
            return VIEW_TYPE_SENT;
        }
        return VIEW_TYPE_RECEIVED;
    }

    @NonNull
    @Override
    public RecyclerView.ViewHolder onCreateViewHolder(
            @NonNull ViewGroup parent,
            int viewType) {

        LayoutInflater inflater = LayoutInflater.from(parent.getContext());

        if (viewType == VIEW_TYPE_SENT) {
            View view = inflater.inflate(
                    R.layout.item_message_sent,
                    parent,
                    false
            );
            return new SentViewHolder(view);
        } else {
            View view = inflater.inflate(
                    R.layout.item_message_received,
                    parent,
                    false
            );
            return new ReceivedViewHolder(view);
        }
    }

    @Override
    public void onBindViewHolder(
            @NonNull RecyclerView.ViewHolder holder,
            int position) {

        Message message = messageList.get(position);
        String time = formatTime(message.getCreatedAt());

        if (holder instanceof SentViewHolder) {
            SentViewHolder viewHolder = (SentViewHolder) holder;

            bindMessageContent(viewHolder.layoutTextContainer, viewHolder.txtMessage, viewHolder.imgMessageImage, viewHolder.layoutVideoContainer, viewHolder.imgVideoThumbnail, viewHolder.layoutAudioContainer, viewHolder.ibAudioPlay, viewHolder.tvAudioDuration, viewHolder.waveformView, message);
            bindExtraViews(viewHolder.layoutQuoteContainer, viewHolder.txtReplyQuote, viewHolder.txtQuotedMessage, viewHolder.txtReactionBadge, message);
            bindCallCard(viewHolder.layoutCallCard, viewHolder.imgCallIcon, viewHolder.tvCallTitle, viewHolder.tvCallDetails, viewHolder.btnCallback, message, holder.itemView.getContext());

            viewHolder.txtTime.setText(time);

            // Statut du message envoyé : ✓ (envoyé), ✓✓ gris (distribué), ✓✓ bleu (lu)
            boolean effectiveRead = message.isRead() && readReceiptsEnabled;
            if (effectiveRead) {
                viewHolder.txtStatus.setText("✓✓");
                viewHolder.txtStatus.setTextColor(ContextCompat.getColor(holder.itemView.getContext(), R.color.text_color_bleu));
            } else if (message.isDelivered()) {
                viewHolder.txtStatus.setText("✓✓");
                viewHolder.txtStatus.setTextColor(Color.LTGRAY);
            } else {
                viewHolder.txtStatus.setText("✓");
                viewHolder.txtStatus.setTextColor(Color.WHITE);
            }

            // Seen avatar (user2's small profile image when read)
            boolean isLastSentAndRead = false;
            if (message.getSenderId() == currentUserId && effectiveRead && !hideSeenAvatar) {
                Message lastReadSentMsg = null;
                for (int i = messageList.size() - 1; i >= 0; i--) {
                    Message m = messageList.get(i);
                    if (m.getSenderId() == currentUserId && (m.isRead() && readReceiptsEnabled)) {
                        lastReadSentMsg = m;
                        break;
                    }
                }
                if (message.equals(lastReadSentMsg)) {
                    isLastSentAndRead = true;
                }
            }

            if (viewHolder.imgSeenAvatar != null) {
                if (isLastSentAndRead) {
                    if (receiverProfileImage != null && !receiverProfileImage.isEmpty()) {
                        ImageUtils.loadProfileImage(viewHolder.imgSeenAvatar.getContext(), receiverProfileImage, viewHolder.imgSeenAvatar);
                    }
                    viewHolder.imgSeenAvatar.setVisibility(View.VISIBLE);
                } else {
                    viewHolder.imgSeenAvatar.setVisibility(View.GONE);
                }
            }

            if (viewHolder.imageProfilUser_sender != null) {
                if (currentUserProfileImage != null && !currentUserProfileImage.isEmpty()) {
                    ImageUtils.loadProfileImage(viewHolder.imageProfilUser_sender.getContext(), currentUserProfileImage, viewHolder.imageProfilUser_sender);
                } else {
                    viewHolder.imageProfilUser_sender.setImageResource(R.drawable.ic_profile);
                }
            }

        } else if (holder instanceof ReceivedViewHolder) {
            ReceivedViewHolder viewHolder = (ReceivedViewHolder) holder;

            bindMessageContent(viewHolder.layoutTextContainer, viewHolder.txtMessage, viewHolder.imgMessageImage, viewHolder.layoutVideoContainer, viewHolder.imgVideoThumbnail, viewHolder.layoutAudioContainer, viewHolder.ibAudioPlay, viewHolder.tvAudioDuration, viewHolder.waveformView, message);
            bindExtraViews(viewHolder.layoutQuoteContainer, viewHolder.txtReplyQuote, viewHolder.txtQuotedMessage, viewHolder.txtReactionBadge, message);
            bindCallCard(viewHolder.layoutCallCard, viewHolder.imgCallIcon, viewHolder.tvCallTitle, viewHolder.tvCallDetails, viewHolder.btnCallback, message, holder.itemView.getContext());

            viewHolder.txtTime.setText(time);
            if (viewHolder.imgSenderAvatar != null) {
                ImageUtils.loadProfileImage(viewHolder.imgSenderAvatar.getContext(), receiverProfileImage, viewHolder.imgSenderAvatar);
            }
            if (viewHolder.imageProfilUser_receiver != null) {
                if (receiverProfileImage != null && !receiverProfileImage.isEmpty()) {
                    ImageUtils.loadProfileImage(viewHolder.imageProfilUser_receiver.getContext(), receiverProfileImage, viewHolder.imageProfilUser_receiver);
                } else {
                    viewHolder.imageProfilUser_receiver.setImageResource(R.drawable.ic_profile);
                }
            }
        }

        final long[] lastClickTime = {0};
        holder.itemView.setOnClickListener(v -> {
            long clickTime = System.currentTimeMillis();
            if (clickTime - lastClickTime[0] < 300) {
                if (doubleClickListener != null) {
                    doubleClickListener.onMessageDoubleClick(message);
                }
            }
            lastClickTime[0] = clickTime;
        });

        holder.itemView.setOnLongClickListener(v -> {
            if (longClickListener != null) {
                longClickListener.onMessageLongClick(message);
                return true;
            }
            return false;
        });
    }

    private void bindMessageContent(View layoutTextContainer, TextView txtMessage, ImageView imgMessageImage, View layoutVideoContainer, ImageView imgVideoThumbnail, View layoutAudioContainer, View ibAudioPlay, TextView tvAudioDuration, td.teladoum.baobab.views.WaveformView waveformView, Message message) {
        if (message.isCallMessage()) {
            if (imgMessageImage != null) imgMessageImage.setVisibility(View.GONE);
            if (layoutVideoContainer != null) layoutVideoContainer.setVisibility(View.GONE);
            if (layoutAudioContainer != null) layoutAudioContainer.setVisibility(View.GONE);
            if (layoutTextContainer != null) layoutTextContainer.setVisibility(View.GONE);
            if (txtMessage != null) txtMessage.setVisibility(View.GONE);
            return;
        }
        if (message.isDeleted()) {
            imgMessageImage.setVisibility(View.GONE);
            imgMessageImage.setOnClickListener(null);
            if (layoutVideoContainer != null) layoutVideoContainer.setVisibility(View.GONE);
            if (layoutAudioContainer != null) layoutAudioContainer.setVisibility(View.GONE);
            if (layoutTextContainer != null) layoutTextContainer.setVisibility(View.VISIBLE);
            txtMessage.setVisibility(View.VISIBLE);
            txtMessage.setText(txtMessage.getContext().getString(R.string.adapter_chat_msg_deleted));
            txtMessage.setTypeface(null, android.graphics.Typeface.ITALIC);
            txtMessage.setTextColor(Color.GRAY);
            return;
        }

        txtMessage.setTypeface(null, android.graphics.Typeface.NORMAL);

        if (message.getImagePath() != null && !message.getImagePath().trim().isEmpty()) {
            imgMessageImage.setVisibility(View.VISIBLE);
            ImageUtils.loadProfileImage(imgMessageImage.getContext(), message.getImagePath(), imgMessageImage);
            setupInteraction(imgMessageImage, message, () -> {
                if (imageClickListener != null) {
                    imageClickListener.onImageClick(message.getImagePath());
                }
            });
        } else {
            imgMessageImage.setVisibility(View.GONE);
            imgMessageImage.setOnClickListener(null);
            imgMessageImage.setOnLongClickListener(null);
        }

        if (message.getVideoPath() != null && !message.getVideoPath().trim().isEmpty() && layoutVideoContainer != null && imgVideoThumbnail != null) {
            layoutVideoContainer.setVisibility(View.VISIBLE);
            ImageUtils.loadVideoThumbnail(imgVideoThumbnail.getContext(), message.getVideoPath(), imgVideoThumbnail);
            setupInteraction(layoutVideoContainer, message, () -> {
                if (videoClickListener != null) {
                    videoClickListener.onVideoClick(message.getVideoPath());
                }
            });
        } else if (layoutVideoContainer != null) {
            layoutVideoContainer.setVisibility(View.GONE);
            layoutVideoContainer.setOnClickListener(null);
            layoutVideoContainer.setOnLongClickListener(null);
        }

        if (message.getAudioPath() != null && !message.getAudioPath().trim().isEmpty() && layoutAudioContainer != null && ibAudioPlay != null) {
            layoutAudioContainer.setVisibility(View.VISIBLE);
            if (tvAudioDuration != null) {
                tvAudioDuration.setText(ImageUtils.getAudioDuration(message.getAudioPath()));
            }
            if (waveformView != null) {
                List<Float> floatAmps;
                if (message.getWaveform() != null && !message.getWaveform().isEmpty()) {
                    long durationMs = ImageUtils.getAudioDurationMs(message.getAudioPath());
                    floatAmps = td.teladoum.baobab.utils.WaveformUtils.processRawAmplitudes(message.getWaveform(), durationMs);
                } else {
                    floatAmps = new java.util.ArrayList<>();
                    for (int i = 0; i < 20; i++) {
                        floatAmps.add((float) (Math.random() * 20f + 5f));
                    }
                }
                waveformView.setWaveform(floatAmps);
            }
            setupInteraction(layoutAudioContainer, message, () -> {
                if (audioClickListener != null) {
                    audioClickListener.onAudioClick(message.getAudioPath(), waveformView);
                }
            });
            ibAudioPlay.setOnClickListener(v -> {
                if (audioClickListener != null) {
                    audioClickListener.onAudioClick(message.getAudioPath(), waveformView);
                }
            });
            ibAudioPlay.setOnLongClickListener(v -> {
                if (longClickListener != null) {
                    longClickListener.onMessageLongClick(message);
                    return true;
                }
                return false;
            });
        } else if (layoutAudioContainer != null) {
            layoutAudioContainer.setVisibility(View.GONE);
            ibAudioPlay.setOnClickListener(null);
            ibAudioPlay.setOnLongClickListener(null);
            layoutAudioContainer.setOnClickListener(null);
            layoutAudioContainer.setOnLongClickListener(null);
        }

        if (message.getMessage() != null && !message.getMessage().trim().isEmpty()) {
            if (layoutTextContainer != null) layoutTextContainer.setVisibility(View.VISIBLE);
            txtMessage.setVisibility(View.VISIBLE);
            txtMessage.setText(message.getMessage());
        } else {
            if (layoutTextContainer != null) layoutTextContainer.setVisibility(View.GONE);
            txtMessage.setVisibility(View.GONE);
        }
    }

    private void setupInteraction(View view, Message message, Runnable singleClickAction) {
        if (view == null) return;
        final long[] lastClickTime = {0};
        view.setOnClickListener(v -> {
            long clickTime = System.currentTimeMillis();
            if (clickTime - lastClickTime[0] < 300) {
                if (doubleClickListener != null) {
                    doubleClickListener.onMessageDoubleClick(message);
                }
            } else {
                if (singleClickAction != null) {
                    singleClickAction.run();
                }
            }
            lastClickTime[0] = clickTime;
        });
        view.setOnLongClickListener(v -> {
            if (longClickListener != null) {
                longClickListener.onMessageLongClick(message);
                return true;
            }
            return false;
        });
    }

    private void bindExtraViews(View layoutQuoteContainer, TextView txtReplyQuote, TextView txtQuotedMessage, TextView txtReactionBadge, Message message) {
        if (message.isDeleted()) {
            if (layoutQuoteContainer != null) layoutQuoteContainer.setVisibility(View.GONE);
            if (txtReactionBadge != null) txtReactionBadge.setVisibility(View.GONE);
            return;
        }

        if (layoutQuoteContainer != null && txtReplyQuote != null && txtQuotedMessage != null) {
            if (message.getReplyToText() != null && !message.getReplyToText().trim().isEmpty()) {
                layoutQuoteContainer.setVisibility(View.VISIBLE);
                layoutQuoteContainer.setOnClickListener(v -> {
                    if (quoteClickListener != null) {
                        quoteClickListener.onQuoteClick(message);
                    }
                });
                String quoted = message.getReplyToText();
                boolean isSentByMe = (message.getSenderId() == currentUserId);
                String replyUser = isSentByMe ? txtReplyQuote.getContext().getString(R.string.adapter_chat_you) : (receiverName != null ? receiverName : txtReplyQuote.getContext().getString(R.string.adapter_chat_interlocutor));
                String citedSnippet = quoted;
                if (quoted.contains(" : ")) {
                    String[] parts = quoted.split(" : ", 2);
                    citedSnippet = parts[1];
                }
                String mention = isSentByMe ? txtReplyQuote.getContext().getString(R.string.adapter_chat_you_replied) : txtReplyQuote.getContext().getString(R.string.adapter_chat_user_replied, replyUser);
                txtReplyQuote.setText("↩ " + mention);
                txtQuotedMessage.setText(citedSnippet);
            } else {
                layoutQuoteContainer.setVisibility(View.GONE);
            }
        }

        if (txtReactionBadge != null) {
            if (message.getReaction() != null && !message.getReaction().trim().isEmpty()) {
                txtReactionBadge.setVisibility(View.VISIBLE);
                txtReactionBadge.setText(message.getReaction());
            } else {
                txtReactionBadge.setVisibility(View.GONE);
            }
        }
    }

    private void bindCallCard(View layoutCallCard, ImageView imgCallIcon, TextView tvCallTitle, TextView tvCallDetails, Button btnCallback, Message message, Context context) {
        if (layoutCallCard == null) return;
        if (message.isCallMessage()) {
            layoutCallCard.setVisibility(View.VISIBLE);
            boolean isVideo = message.isVideoCall();
            String status = message.getCallStatus();
            boolean isMissed = "MISSED".equals(status) || "UNANSWERED".equals(status);

            if (tvCallTitle != null) {
                if (isVideo) {
                    tvCallTitle.setText(isMissed ? tvCallTitle.getContext().getString(R.string.adapter_chat_call_video_missed) : tvCallTitle.getContext().getString(R.string.adapter_chat_call_video));
                } else {
                    tvCallTitle.setText(isMissed ? tvCallTitle.getContext().getString(R.string.adapter_chat_call_voice_missed) : tvCallTitle.getContext().getString(R.string.adapter_chat_call_voice));
                }
            }
            if (tvCallDetails != null) {
                if ("SUCCESS".equals(status)) {
                    long secs = message.getCallDurationSeconds();
                    if (secs > 0) {
                        long mins = secs / 60;
                        long remSecs = secs % 60;
                        tvCallDetails.setText(mins > 0 ? tvCallDetails.getContext().getString(R.string.adapter_chat_call_duration_min_sec, mins, remSecs) : tvCallDetails.getContext().getString(R.string.adapter_chat_call_duration_sec, remSecs));
                    } else {
                        tvCallDetails.setText(formatTime(message.getCreatedAt()));
                    }
                } else {
                    tvCallDetails.setText(formatTime(message.getCreatedAt()));
                }
            }
            if (imgCallIcon != null) {
                imgCallIcon.setImageResource(isVideo ? R.drawable.ic_video_call_modern : R.drawable.ic_phone_call_modern);
            }
            if (btnCallback != null) {
                btnCallback.setText(btnCallback.getContext().getString(R.string.adapter_chat_btn_callback));
                btnCallback.setOnClickListener(v -> {
                    if (callbackClickListener != null) {
                        callbackClickListener.onCallbackClick(message);
                    } else {
                        ToastUtils.showInfo(context, isVideo ? context.getString(R.string.adapter_chat_toast_video_call_launch) : context.getString(R.string.adapter_chat_toast_voice_call_launch));
                    }
                });
            }
        } else {
            layoutCallCard.setVisibility(View.GONE);
        }
    }

    @Override
    public int getItemCount() {
        return messageList != null ? messageList.size() : 0;
    }

    private String formatTime(String dateTime) {
        try {
            if (dateTime == null || dateTime.trim().isEmpty()) {
                return "--:--";
            }

            SimpleDateFormat inputFormat = new SimpleDateFormat(
                    "yyyy-MM-dd HH:mm:ss",
                    Locale.getDefault()
            );

            Date date = inputFormat.parse(dateTime);
            if (date == null) {
                return "--:--";
            }

            java.util.Calendar msgCal = java.util.Calendar.getInstance();
            msgCal.setTime(date);
            java.util.Calendar nowCal = java.util.Calendar.getInstance();

            boolean isToday = (msgCal.get(java.util.Calendar.YEAR) == nowCal.get(java.util.Calendar.YEAR) &&
                    msgCal.get(java.util.Calendar.DAY_OF_YEAR) == nowCal.get(java.util.Calendar.DAY_OF_YEAR));

            msgCal.add(java.util.Calendar.DAY_OF_YEAR, 1);
            boolean isYesterday = (msgCal.get(java.util.Calendar.YEAR) == nowCal.get(java.util.Calendar.YEAR) &&
                    msgCal.get(java.util.Calendar.DAY_OF_YEAR) == nowCal.get(java.util.Calendar.DAY_OF_YEAR));

            SimpleDateFormat timeFormat = new SimpleDateFormat("HH:mm", Locale.getDefault());
            String timeStr = timeFormat.format(date);

            if (isToday) {
                return "Aujourd'hui " + timeStr;
            } else if (isYesterday) {
                return "Hier " + timeStr;
            } else {
                SimpleDateFormat dateFormat = new SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.getDefault());
                return dateFormat.format(date);
            }

        } catch (Exception e) {
            return "--:--";
        }
    }

    public static class SentViewHolder extends RecyclerView.ViewHolder {

        View layoutTextContainer;
        TextView txtMessage;
        ImageView imgMessageImage;
        View layoutVideoContainer;
        ImageView imgVideoThumbnail;
        View layoutAudioContainer;
        View ibAudioPlay;
        TextView tvAudioDuration;
        td.teladoum.baobab.views.WaveformView waveformView;
        TextView txtTime;
        TextView txtStatus;
        View layoutQuoteContainer;
        TextView txtReplyQuote;
        TextView txtQuotedMessage;
        TextView txtReactionBadge;
        ImageView imgSeenAvatar;
        ImageView imageProfilUser_sender;
        View layoutCallCard;
        ImageView imgCallIcon;
        TextView tvCallTitle;
        TextView tvCallDetails;
        Button btnCallback;

        public SentViewHolder(@NonNull View itemView) {
            super(itemView);

            layoutTextContainer = itemView.findViewById(R.id.layoutTextContainer);
            txtMessage = itemView.findViewById(R.id.txtMessage);
            imgMessageImage = itemView.findViewById(R.id.imgMessageImage);
            layoutVideoContainer = itemView.findViewById(R.id.layoutVideoContainer);
            imgVideoThumbnail = itemView.findViewById(R.id.imgVideoThumbnail);
            layoutAudioContainer = itemView.findViewById(R.id.layoutAudio);
            ibAudioPlay = itemView.findViewById(R.id.ibAudioPlay);
            tvAudioDuration = itemView.findViewById(R.id.tvAudioDuration);
            waveformView = itemView.findViewById(R.id.waveformViewSent);
            txtTime = itemView.findViewById(R.id.txtTime);
            txtStatus = itemView.findViewById(R.id.txtStatus);
            layoutQuoteContainer = itemView.findViewById(R.id.layoutQuoteContainer);
            txtReplyQuote = itemView.findViewById(R.id.txtReplyQuote);
            txtQuotedMessage = itemView.findViewById(R.id.txtQuotedMessage);
            txtReactionBadge = itemView.findViewById(R.id.txtReactionBadge);
            imgSeenAvatar = itemView.findViewById(R.id.imgSeenAvatar);
            imageProfilUser_sender = itemView.findViewById(R.id.imageProfilUser_sender);
            layoutCallCard = itemView.findViewById(R.id.layoutCallCardSent);
            imgCallIcon = itemView.findViewById(R.id.imgCallIconSent);
            tvCallTitle = itemView.findViewById(R.id.tvCallTitleSent);
            tvCallDetails = itemView.findViewById(R.id.tvCallDetailsSent);
            btnCallback = itemView.findViewById(R.id.btnCallbackSent);
        }
    }

    public static class ReceivedViewHolder extends RecyclerView.ViewHolder {

        View layoutTextContainer;
        TextView txtMessage;
        ImageView imgMessageImage;
        View layoutVideoContainer;
        ImageView imgVideoThumbnail;
        View layoutAudioContainer;
        View ibAudioPlay;
        TextView tvAudioDuration;
        td.teladoum.baobab.views.WaveformView waveformView;
        TextView txtTime;
        View layoutQuoteContainer;
        TextView txtReplyQuote;
        TextView txtQuotedMessage;
        TextView txtReactionBadge;
        ImageView imgSenderAvatar;
        ImageView imageProfilUser_receiver;
        View layoutCallCard;
        ImageView imgCallIcon;
        TextView tvCallTitle;
        TextView tvCallDetails;
        Button btnCallback;

        public ReceivedViewHolder(@NonNull View itemView) {
            super(itemView);

            layoutTextContainer = itemView.findViewById(R.id.layoutTextContainer);
            txtMessage = itemView.findViewById(R.id.txtMessage);
            imgMessageImage = itemView.findViewById(R.id.imgMessageImage);
            layoutVideoContainer = itemView.findViewById(R.id.layoutVideoContainer);
            imgVideoThumbnail = itemView.findViewById(R.id.imgVideoThumbnail);
            layoutAudioContainer = itemView.findViewById(R.id.layoutAudio);
            ibAudioPlay = itemView.findViewById(R.id.ibAudioPlay);
            tvAudioDuration = itemView.findViewById(R.id.tvAudioDuration);
            waveformView = itemView.findViewById(R.id.waveformViewReceived);
            txtTime = itemView.findViewById(R.id.txtTime);
            layoutQuoteContainer = itemView.findViewById(R.id.layoutQuoteContainer);
            txtReplyQuote = itemView.findViewById(R.id.txtReplyQuote);
            txtQuotedMessage = itemView.findViewById(R.id.txtQuotedMessage);
            txtReactionBadge = itemView.findViewById(R.id.txtReactionBadge);
            imgSenderAvatar = itemView.findViewById(R.id.imgSenderAvatar);
            imageProfilUser_receiver = itemView.findViewById(R.id.imageProfilUser_receiver);
            layoutCallCard = itemView.findViewById(R.id.layoutCallCardReceived);
            imgCallIcon = itemView.findViewById(R.id.imgCallIconReceived);
            tvCallTitle = itemView.findViewById(R.id.tvCallTitleReceived);
            tvCallDetails = itemView.findViewById(R.id.tvCallDetailsReceived);
            btnCallback = itemView.findViewById(R.id.btnCallbackReceived);
        }
    }
}
