package td.teladoum.baobab.activities;

import android.Manifest;
import android.animation.AnimatorSet;
import android.animation.ObjectAnimator;
import android.animation.ValueAnimator;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.Menu;
import android.view.MenuItem;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.Toolbar;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsControllerCompat;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.canhub.cropper.CropImageContract;
import com.canhub.cropper.CropImageContractOptions;
import com.canhub.cropper.CropImageOptions;
import com.canhub.cropper.CropImageView;

import java.io.File;
import java.util.ArrayList;
import java.util.List;

import es.dmoral.toasty.Toasty;
import td.teladoum.baobab.R;
import td.teladoum.baobab.helpers.DialogUtils;
import td.teladoum.baobab.helpers.GeminiHelper;
import td.teladoum.baobab.models.Group;
import td.teladoum.baobab.models.GroupMessage;
import td.teladoum.baobab.repositories.GroupRepository;
import td.teladoum.baobab.utils.ChatStateManager;
import td.teladoum.baobab.utils.ImageUtils;
import td.teladoum.baobab.utils.SessionManager;

/**
 * Écran de discussion de groupe (GroupChatActivity).
 * Gère l'affichage des messages de groupe, la sélection multi-images, l'envoi de vidéo,
 * l'envoi de documents PDF, les messages vocaux (audio) avec option de désactivation administrateur,
 * et les réactions/likes sur les messages.
 */
public class GroupChatActivity extends AppCompatActivity {

    private Toolbar toolbarGroupChat;
    private TextView tvGroupChatTitle;
    private TextView tvGroupChatSubTitle;
    private ImageButton ibGroupSettings;

    private LinearLayout layoutGroupLockedBanner;
    private RecyclerView rvGroupMessages;

    private LinearLayout layoutGroupSend;
    private ImageButton ibAttachGroupImage;
    private ImageButton ibRecordAudio;
    private EditText etGroupMessage;
    private Button btnSendGroupMessage;
    private ProgressBar groupprogressChars;
    private TextView tvCounter;
    private static final int MAX_CHARS = 500;

    private GroupRepository groupRepository;
    private td.teladoum.baobab.viewmodels.GroupChatViewModel groupChatViewModel;
    private SessionManager sessionManager;
    private int currentUserId;
    private int groupId;

    private Group currentGroup;
    private boolean isAdmin = false;

    private final List<GroupMessage> messageList = new ArrayList<>();
    private GroupMessageAdapter adapter;

    // Réponse ciblée (Quote Reply)
    private static final String KEY_DRAFT = "draft_message";
    private static final String KEY_REPLY_ID = "reply_message_id";
    private static final String KEY_REPLY_TEXT = "reply_message_text";
    private static final String PREF_GROUP_CHAT_DRAFTS = "group_chat_drafts";
    private static final String KEY_DRAFT_PREFIX = "group_draft_";
    private static final String KEY_REPLY_ID_PREFIX = "group_reply_id_";
    private static final String KEY_REPLY_TEXT_PREFIX = "group_reply_text_";
    private Integer savedGroupReplyId = null;

    private GroupMessage replyingToGroupMessage;
    private LinearLayout layoutReplyBanner;
    private TextView tvReplyTextPreview;
    private ImageButton ibCancelReply;

    private void restoreDraftState(Bundle savedInstanceState) {
        if (savedInstanceState == null) {
            return;
        }

        String draft = savedInstanceState.getString(KEY_DRAFT, "");
        if (etGroupMessage != null) {
            etGroupMessage.setText(draft);
            etGroupMessage.setSelection(draft.length());
        }

        int replyId = savedInstanceState.getInt(KEY_REPLY_ID, -1);
        if (replyId != -1) {
            savedGroupReplyId = replyId;
        }

        String replyText = savedInstanceState.getString(KEY_REPLY_TEXT);
        if (replyText != null && !replyText.isEmpty()) {
            if (layoutReplyBanner != null) {
                layoutReplyBanner.setVisibility(View.VISIBLE);
            }
            if (tvReplyTextPreview != null) {
                tvReplyTextPreview.setText(
                        getString(R.string.reply_to_format, replyText)
                );
            }
        }
    }

    private void saveDraft() {
        if (groupId <= 0 || etGroupMessage == null) {
            return;
        }
        getSharedPreferences(PREF_GROUP_CHAT_DRAFTS, MODE_PRIVATE)
                .edit()
                .putString(KEY_DRAFT_PREFIX + groupId, etGroupMessage.getText().toString())
                .apply();
        saveReplyDraft();
    }

    private void saveReplyDraft() {
        if (groupId <= 0) {
            return;
        }
        SharedPreferences prefs = getSharedPreferences(PREF_GROUP_CHAT_DRAFTS, MODE_PRIVATE);
        SharedPreferences.Editor editor = prefs.edit();

        Integer rId = getActiveReplyId();
        String rText = getActiveReplyText();

        if (rId != null && rText != null) {
            editor.putInt(KEY_REPLY_ID_PREFIX + groupId, rId);
            editor.putString(KEY_REPLY_TEXT_PREFIX + groupId, rText);
        } else {
            editor.remove(KEY_REPLY_ID_PREFIX + groupId);
            editor.remove(KEY_REPLY_TEXT_PREFIX + groupId);
        }
        editor.apply();
    }

    private void restoreDraft() {
        if (groupId <= 0) {
            return;
        }
        SharedPreferences prefs = getSharedPreferences(PREF_GROUP_CHAT_DRAFTS, MODE_PRIVATE);
        String draft = prefs.getString(KEY_DRAFT_PREFIX + groupId, "");
        if (!draft.isEmpty() && etGroupMessage != null) {
            etGroupMessage.setText(draft);
            etGroupMessage.setSelection(draft.length());
        }
        restoreReplyDraft();
    }

    private boolean replyDraftRestored = false;

    private void restoreReplyDraft() {
        if (replyDraftRestored || groupId <= 0) {
            return;
        }
        SharedPreferences prefs = getSharedPreferences(PREF_GROUP_CHAT_DRAFTS, MODE_PRIVATE);
        int replyId = prefs.getInt(KEY_REPLY_ID_PREFIX + groupId, -1);
        if (replyId == -1) {
            return;
        }

        GroupMessage restoredMessage = groupRepository != null ? groupRepository.getGroupMessageById(groupId, replyId) : null;
        if (restoredMessage == null) {
            GroupMessage deletedMessage = new GroupMessage();
            deletedMessage.setId(replyId);
            deletedMessage.setDeleted(true);
            replyingToGroupMessage = deletedMessage;
            savedGroupReplyId = replyId;
            if (layoutReplyBanner != null) {
                layoutReplyBanner.setVisibility(View.VISIBLE);
            }
            if (tvReplyTextPreview != null) {
                tvReplyTextPreview.setText(
                        getString(R.string.reply_to_format, getFormattedReplyText(deletedMessage))
                );
            }
            replyDraftRestored = true;
            return;
        }

        replyingToGroupMessage = restoredMessage;
        savedGroupReplyId = replyId;
        if (layoutReplyBanner != null) {
            layoutReplyBanner.setVisibility(View.VISIBLE);
        }
        if (tvReplyTextPreview != null) {
            tvReplyTextPreview.setText(
                    getString(R.string.reply_to_format, getFormattedReplyText(restoredMessage))
            );
        }
        replyDraftRestored = true;
    }

    private void clearConversationDraft() {
        if (groupId <= 0) return;
        SharedPreferences prefs = getSharedPreferences(PREF_GROUP_CHAT_DRAFTS, MODE_PRIVATE);
        prefs.edit()
                .remove(KEY_DRAFT_PREFIX + groupId)
                .remove(KEY_REPLY_ID_PREFIX + groupId)
                .remove(KEY_REPLY_TEXT_PREFIX + groupId)
                .apply();
        savedGroupReplyId = null;
    }

    private Integer getActiveReplyId() {
        if (replyingToGroupMessage != null) {
            return replyingToGroupMessage.getId();
        }
        return savedGroupReplyId;
    }

    private String getFormattedReplyText(GroupMessage msg) {
        if (msg == null) return getString(R.string.chat_reply_deleted);
        if (msg.isDeleted()) return getString(R.string.chat_reply_deleted);
        String author = (msg.getSenderId() == currentUserId) ? getString(R.string.chat_author_you) : (msg.getSenderName() != null && !msg.getSenderName().trim().isEmpty() ? msg.getSenderName() : getString(R.string.group_chat_member));
        String snippet = (msg.getMessage() != null && !msg.getMessage().isEmpty())
                ? msg.getMessage()
                : (msg.getImagePath() != null ? getString(R.string.group_chat_photo_emoji) : (msg.getVideoPath() != null ? getString(R.string.group_chat_video_emoji) : getString(R.string.chat_clipboard_message_label)));
        return author + " : " + snippet;
    }

    private void setupQuoteReply(GroupMessage msg) {
        replyingToGroupMessage = msg;
        if (layoutReplyBanner != null && tvReplyTextPreview != null) {
            layoutReplyBanner.setVisibility(View.VISIBLE);
            tvReplyTextPreview.setText(getString(R.string.reply_to_format, getFormattedReplyText(msg)));
        }
    }

    private void cancelQuoteReply() {
        replyingToGroupMessage = null;
        if (layoutReplyBanner != null) {
            layoutReplyBanner.setVisibility(View.GONE);
        }
    }

    private String getActiveReplyText() {
        if (replyingToGroupMessage != null) {
            return getFormattedReplyText(replyingToGroupMessage);
        }
        if (savedGroupReplyId != null && groupId > 0) {
            SharedPreferences prefs = getSharedPreferences(PREF_GROUP_CHAT_DRAFTS, MODE_PRIVATE);
            return prefs.getString(KEY_REPLY_TEXT_PREFIX + groupId, null);
        }
        return null;
    }

    private long callStartTime = 0;
    private boolean isVideoCallLaunched = false;

    private final ActivityResultLauncher<Intent> callLauncher = registerForActivityResult(
            new androidx.activity.result.contract.ActivityResultContracts.StartActivityForResult(),
            result -> {
                long durationSeconds = (System.currentTimeMillis() - callStartTime) / 1000;
                String status = durationSeconds > 3 ? "SUCCESS" : "MISSED";
                groupRepository.sendGroupCallMessage(groupId, currentUserId, isVideoCallLaunched ? "VIDEO" : "VOICE", status, durationSeconds);
                loadGroupMessages();
            }
    );
    private View layoutPinnedMessage;
    private TextView tvPinnedMessageText;
    private ImageButton ibUnpinMessage;
    private GroupMessage pinnedGroupMessage;

    private android.media.MediaPlayer activePlayer;
    private String currentlyPlayingPath;

    private void releaseActivePlayer() {
        if (activePlayer == null) {
            return;
        }
        try {
            activePlayer.setOnCompletionListener(null);
            if (activePlayer.isPlaying()) {
                activePlayer.stop();
            }
            activePlayer.reset();
            activePlayer.release();
        } catch (Exception ignored) {
        }
        activePlayer = null;
        currentlyPlayingPath = null;
    }

    private View layoutRecordingIndicator;
    private TextView tvRecordingTimer;
    private td.teladoum.baobab.views.WaveformView waveformRecording;
    private long recordingStartTime = 0;
    private android.media.MediaRecorder mediaRecorder;
    private String currentAudioRecordingPath;
    private boolean isRecording = false;
    private AnimatorSet pulsingAnimatorSet;

    private final List<Integer> recordedAmplitudes = new ArrayList<>();
    private final android.os.Handler waveformHandler = new android.os.Handler(android.os.Looper.getMainLooper());
    private final Runnable updateWaveformRunnable = new Runnable() {
        @Override
        public void run() {
            if (mediaRecorder != null && isRecording) {
                try {
                    int amp = mediaRecorder.getMaxAmplitude();
                    recordedAmplitudes.add(amp);
                    if (waveformRecording != null) {
                        long elapsed = System.currentTimeMillis() - recordingStartTime;
                        List<Float> displayAmps = td.teladoum.baobab.utils.WaveformUtils.processRawAmplitudes(recordedAmplitudes, elapsed);
                        waveformRecording.setWaveform(displayAmps);
                        waveformRecording.setProgress(displayAmps.size() - 1);
                    }
                    waveformHandler.postDelayed(this, 50);
                } catch (Exception ignored) {}
            }
        }
    };

    private final Runnable timerRunnable = new Runnable() {
        @Override
        public void run() {
            if (isRecording) {
                long elapsedMillis = System.currentTimeMillis() - recordingStartTime;
                int seconds = (int) (elapsedMillis / 1000);
                int mins = seconds / 60;
                int secs = seconds % 60;
                String timeStr = String.format(java.util.Locale.getDefault(), "%02d:%02d", mins, secs);
                if (tvRecordingTimer != null) {
                    tvRecordingTimer.setText(timeStr);
                }
                waveformHandler.postDelayed(this, 1000);
            }
        }
    };

    private void startPulsingAnimation() {
        if (ibRecordAudio == null) return;
        ObjectAnimator scaleX = ObjectAnimator.ofFloat(ibRecordAudio, "scaleX", 1f, 1.3f, 1f);
        scaleX.setDuration(700);
        scaleX.setRepeatCount(ValueAnimator.INFINITE);
        scaleX.setRepeatMode(ValueAnimator.REVERSE);

        ObjectAnimator scaleY = ObjectAnimator.ofFloat(ibRecordAudio, "scaleY", 1f, 1.3f, 1f);
        scaleY.setDuration(700);
        scaleY.setRepeatCount(ValueAnimator.INFINITE);
        scaleY.setRepeatMode(ValueAnimator.REVERSE);

        pulsingAnimatorSet = new AnimatorSet();
        pulsingAnimatorSet.playTogether(scaleX, scaleY);
        pulsingAnimatorSet.start();
    }

    private void stopPulsingAnimation() {
        if (pulsingAnimatorSet != null) {
            pulsingAnimatorSet.cancel();
            pulsingAnimatorSet = null;
        }
        if (ibRecordAudio != null) {
            ibRecordAudio.setScaleX(1f);
            ibRecordAudio.setScaleY(1f);
        }
    }

    private void updatePinnedMessageBanner(GroupMessage msg) {
        pinnedGroupMessage = msg;
        if (layoutPinnedMessage == null) {
            layoutPinnedMessage = findViewById(R.id.layoutPinnedMessage);
            tvPinnedMessageText = findViewById(R.id.tvPinnedMessageText);
            ibUnpinMessage = findViewById(R.id.ibUnpinMessage);
            if (ibUnpinMessage != null) {
                ibUnpinMessage.setOnClickListener(v -> {
                    if (pinnedGroupMessage != null) {
                        pinnedGroupMessage.setPinned(false);
                    }
                    pinnedGroupMessage = null;
                    if (layoutPinnedMessage != null) {
                        layoutPinnedMessage.setVisibility(View.GONE);
                    }
                    Toasty.info(this, getString(R.string.group_chat_msg_unpinned), Toast.LENGTH_SHORT).show();
                });
            }
        }

        if (layoutPinnedMessage != null) {
            layoutPinnedMessage.setOnClickListener(v -> {
                if (pinnedGroupMessage != null) {
                    int index = messageList.indexOf(pinnedGroupMessage);
                    if (index != -1) {
                        rvGroupMessages.smoothScrollToPosition(index);
                        Toasty.info(this, getString(R.string.group_chat_jump_to_pinned), Toast.LENGTH_SHORT).show();
                    } else {
                        Toasty.info(this, getString(R.string.group_chat_pinned_not_found), Toast.LENGTH_SHORT).show();
                    }
                }
            });
            if (msg != null && msg.isPinned()) {
                layoutPinnedMessage.setVisibility(View.VISIBLE);
                if (tvPinnedMessageText != null) {
                    tvPinnedMessageText.setText((msg.getSenderName() != null ? msg.getSenderName() + " : " : "") + (msg.getMessage() != null ? msg.getMessage() : getString(R.string.group_chat_media_placeholder)));
                }
            } else {
                layoutPinnedMessage.setVisibility(View.GONE);
            }
        }
    }



    private final ActivityResultLauncher<CropImageContractOptions> imagePickerLauncher =
            registerForActivityResult(new CropImageContract(), (CropImageView.CropResult result) -> {
                if (result.isSuccessful()) {
                    Uri uri = result.getUriContent();
                    if (uri != null) {
                        String base64 = ImageUtils.uriToBase64(this, uri);
                        String savedPath = base64 != null && !base64.trim().isEmpty() ? base64 : ImageUtils.saveImageToInternalStorage(this, uri);
                        if (savedPath != null) {
                            sendGroupImageMessage(savedPath);
                        }
                    }
                }
            });

    private final ActivityResultLauncher<Intent> directGalleryLauncher =
            registerForActivityResult(new androidx.activity.result.contract.ActivityResultContracts.StartActivityForResult(), result -> {
                if (result.getResultCode() == RESULT_OK && result.getData() != null) {
                    Uri uri = result.getData().getData();
                    if (uri != null) {
                        CropImageOptions options = ImageUtils.getDefaultCropImageOptions();
                        options.activityTitle = getString(R.string.group_chat_crop_title);
                        imagePickerLauncher.launch(new CropImageContractOptions(uri, options));
                    }
                }
            });

    private final ActivityResultLauncher<Intent> multipleImagePickerLauncher =
            registerForActivityResult(new androidx.activity.result.contract.ActivityResultContracts.StartActivityForResult(), result -> {
                if (result.getResultCode() == RESULT_OK && result.getData() != null) {
                    Intent data = result.getData();
                    List<Uri> uris = new ArrayList<>();
                    if (data.getClipData() != null) {
                        int count = data.getClipData().getItemCount();
                        for (int i = 0; i < count; i++) {
                            uris.add(data.getClipData().getItemAt(i).getUri());
                        }
                    } else if (data.getData() != null) {
                        uris.add(data.getData());
                    }

                    if (!uris.isEmpty()) {
                        int count = Math.min(uris.size(), 10);
                        if (uris.size() > 10) {
                            Toasty.info(this, getString(R.string.group_chat_max_photos_warning), Toast.LENGTH_SHORT).show();
                        }
                        boolean anySuccess = false;
                        for (int i = 0; i < count; i++) {
                            Uri u = uris.get(i);
                            String base64 = ImageUtils.uriToBase64(this, u);
                            String savedPath = base64 != null && !base64.trim().isEmpty() ? base64 : ImageUtils.saveImageToInternalStorage(this, u);
                            if (savedPath != null) {
                                boolean sent = groupRepository.sendGroupMessage(groupId, currentUserId, null, savedPath);
                                if (sent) anySuccess = true;
                            }
                        }

                        if (anySuccess) {
                            loadGroupMessages();
                            Toasty.success(this, getString(R.string.group_chat_photos_sent), Toast.LENGTH_SHORT).show();
                        } else {
                            Toasty.error(this, getString(R.string.group_chat_photos_send_error), Toast.LENGTH_SHORT).show();
                        }
                    }
                }
            });

    private final ActivityResultLauncher<String> videoPickerLauncher =
            registerForActivityResult(new androidx.activity.result.contract.ActivityResultContracts.GetContent(), videoUri -> {
                if (videoUri != null) {
                    String savedPath = ImageUtils.saveVideoToInternalStorage(this, videoUri);
                    if (savedPath != null) {
                        sendGroupVideoMessage(savedPath);
                    } else {
                        Toasty.error(this, getString(R.string.group_chat_video_save_error), Toasty.LENGTH_SHORT).show();
                    }
                }
            });

    private final ActivityResultLauncher<String> pdfPickerLauncher =
            registerForActivityResult(new androidx.activity.result.contract.ActivityResultContracts.GetContent(), pdfUri -> {
                if (pdfUri != null) {
                    String savedPath = ImageUtils.saveFileToInternalStorage(this, pdfUri, "pdf");
                    if (savedPath != null) {
                        String fileName = "Document_" + System.currentTimeMillis() + ".pdf";
                        sendGroupFileMessage(savedPath, fileName);
                    } else {
                        Toasty.error(this, getString(R.string.group_chat_pdf_save_error), Toasty.LENGTH_SHORT).show();
                    }
                }
            });

    /**
     * Point d'entrée de l'activité de chat de groupe : récupération des données
     * du groupe depuis l'intent et initialisation de l'interface.
     */
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        //   androidx.activity.EdgeToEdge.enable(this);
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_group_chat);

        td.teladoum.baobab.utils.WindowUtils.setupEdgeToEdge(this);

        WindowInsetsControllerCompat controller = WindowCompat.getInsetsController(getWindow(), getWindow().getDecorView());
        if (controller != null) {
            // true = icônes sombres (pour fond clair), false = icônes blanches (pour fond sombre)
            controller.setAppearanceLightStatusBars(true);
            controller.setAppearanceLightNavigationBars(true);
        }

        if (savedInstanceState != null) {
            groupId = savedInstanceState.getInt("group_id", groupId);
            String draft = savedInstanceState.getString("draft_message", "");
            if (etGroupMessage != null) {
                etGroupMessage.setText(draft);
            }
        } else {
            groupId = getIntent().getIntExtra("group_id", -1);
        }

        if (groupId != -1) {
            try {
                int notifId = (("group_" + groupId).hashCode() & 0x7fffffff);
                androidx.core.app.NotificationManagerCompat.from(this).cancel(notifId);
            } catch (Exception ignored) {}
        }

        groupRepository = new GroupRepository(this);
        sessionManager = new SessionManager(this);
        currentUserId = sessionManager.getUserId();

        initViews();

        setupToolbar();
        setupRecyclerView();

        groupChatViewModel = new androidx.lifecycle.ViewModelProvider(this).get(td.teladoum.baobab.viewmodels.GroupChatViewModel.class);
        groupChatViewModel.getGroupMessagesLiveData().observe(this, messages -> {
            if (messages != null) {
                messageList.clear();
                messageList.addAll(messages);
                adapter.notifyDataSetChanged();
                if (!messageList.isEmpty()) {
                    rvGroupMessages.smoothScrollToPosition(messageList.size() - 1);
                }
            }
        });
        groupChatViewModel.getGroupInfoLiveData().observe(this, group -> {
            if (group != null) {
                currentGroup = group;
                loadGroupInfo();
            }
        });

        if (groupId != -1) {
            groupChatViewModel.loadMessages(groupId, currentUserId);
            groupChatViewModel.loadGroupInfo(groupId, currentUserId);
            groupChatViewModel.listenToCloudMessages(groupId, currentUserId);
        }

        ibGroupSettings.setOnClickListener(v -> {
            Intent intent = new Intent(GroupChatActivity.this, GroupSettingsActivity.class);
            intent.putExtra("group_id", groupId);
            startActivity(intent);
        });

        btnSendGroupMessage.setOnClickListener(v -> sendTextMessage());
        ibAttachGroupImage.setOnClickListener(v -> launchCropper());

        if (ibRecordAudio != null) {
            ibRecordAudio.setOnTouchListener((v, event) -> {
                switch (event.getAction()) {
                    case MotionEvent.ACTION_DOWN:
                        if (currentGroup != null && !currentGroup.isVoiceEnabled() && !isAdmin) {
                            Toasty.warning(this, getString(R.string.voice_messages_disabled_admin), Toast.LENGTH_SHORT).show();
                            return true;
                        }
                        if (!isRecording) {
                            if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
                                requestPermissions(new String[]{Manifest.permission.RECORD_AUDIO}, 102);
                            } else {
                                startGroupVoiceRecording();
                                startPulsingAnimation();
                            }
                        }
                        v.performClick();
                        return true;

                    case MotionEvent.ACTION_UP:
                    case MotionEvent.ACTION_CANCEL:
                        if (isRecording) {
                            stopAndSendGroupVoice();
                            stopPulsingAnimation();
                        }
                        return true;
                }
                return false;
            });
        }
    }

    @Override
    public void onConfigurationChanged(@NonNull android.content.res.Configuration newConfig) {
        super.onConfigurationChanged(newConfig);
        ChatStateManager.setRotating(true);
    }

    @Override
    protected void onSaveInstanceState(@NonNull Bundle outState) {
        super.onSaveInstanceState(outState);
        outState.putInt("group_id", groupId);
        if (etGroupMessage != null) {
            outState.putString("draft_message", etGroupMessage.getText().toString());
        }
        if (replyingToGroupMessage != null) {
            outState.putInt("reply_message_id", replyingToGroupMessage.getId());
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        ChatStateManager.enterGroupChat(groupId);
        ChatStateManager.setRotating(false);
        if (groupId > 0) {
            int notificationId = ("group_" + groupId).hashCode() & 0x7fffffff;
            androidx.core.app.NotificationManagerCompat.from(this).cancel(notificationId);
        }
        loadGroupInfo();
        loadGroupMessages();
        if (groupId > 0 && groupRepository != null) {
            groupRepository.syncUserGroupsFromCloud(currentUserId, () -> {
                if (isFinishing() || isDestroyed()) return;
                runOnUiThread(() -> {
                    loadGroupInfo();
                    groupChatViewModel.loadGroupInfo(groupId, currentUserId);
                });
            });
            groupChatViewModel.listenToCloudMessages(groupId, currentUserId);
        }
    }

    @Override
    protected void onPause() {
        if (!isChangingConfigurations()) {
            ChatStateManager.leaveChat();
        }
        super.onPause();
    }

    @Override
    protected void onStop() {
        if (!isChangingConfigurations()) {
            releaseActivePlayer();
        }
        super.onStop();
    }

    @Override
    protected void onDestroy() {
        if (!isChangingConfigurations()) {
            releaseActivePlayer();
        }
        super.onDestroy();
    }

    /**
     * Initialise et lie les vues graphiques de l'activité de groupe
     * (barre d'outils, RecyclerView des messages, champ de saisie, boutons d'envoi et d'attachement).
     */
    private void initViews() {
        toolbarGroupChat = findViewById(R.id.toolbarGroupChat);
        tvGroupChatTitle = findViewById(R.id.tvGroupChatTitle);
        tvGroupChatSubTitle = findViewById(R.id.tvGroupChatSubTitle);
        ibGroupSettings = findViewById(R.id.ibGroupSettings);

        ImageButton ibAudioCallGroup = findViewById(R.id.ibAudioCallGroup);
        ImageButton ibVideoCallGroup = findViewById(R.id.ibVideoCallGroup);

        if (ibAudioCallGroup != null) {
            ibAudioCallGroup.setOnClickListener(v -> {
                callStartTime = System.currentTimeMillis();
                isVideoCallLaunched = false;
                String callID = "group_call_" + groupId;
                Intent intent = new Intent(GroupChatActivity.this, CallActivity.class);
                intent.putExtra("call_id", callID);
                intent.putExtra("is_video_call", false);
                intent.putExtra("is_group_call", true);
                intent.putExtra("target_user_name", currentGroup != null ? currentGroup.getName() : getString(R.string.group_chat_group_label));
                callLauncher.launch(intent);
                Toasty.info(GroupChatActivity.this, getString(R.string.group_chat_voice_call_progress), Toast.LENGTH_SHORT).show();
            });
        }

        if (ibVideoCallGroup != null) {
            ibVideoCallGroup.setOnClickListener(v -> {
                callStartTime = System.currentTimeMillis();
                isVideoCallLaunched = true;
                String callID = "group_call_" + groupId;
                Intent intent = new Intent(GroupChatActivity.this, CallActivity.class);
                intent.putExtra("call_id", callID);
                intent.putExtra("is_video_call", true);
                intent.putExtra("is_group_call", true);
                intent.putExtra("target_user_name", currentGroup != null ? currentGroup.getName() : getString(R.string.group_chat_group_label));
                callLauncher.launch(intent);
                Toasty.info(GroupChatActivity.this, getString(R.string.group_chat_video_call_progress), Toast.LENGTH_SHORT).show();
            });
        }

        layoutGroupLockedBanner = findViewById(R.id.layoutGroupLockedBanner);
        rvGroupMessages = findViewById(R.id.rvGroupMessages);

        layoutReplyBanner = findViewById(R.id.layoutReplyBanner);
        tvReplyTextPreview = findViewById(R.id.tvReplyTextPreview);
        ibCancelReply = findViewById(R.id.ibCancelReply);
        if (ibCancelReply != null) {
            ibCancelReply.setOnClickListener(v -> cancelQuoteReply());
        }

        layoutGroupSend = findViewById(R.id.layoutGroupSend);
        ibAttachGroupImage = findViewById(R.id.ibAttachGroupImage);
        ibRecordAudio = findViewById(R.id.ibRecordAudio);
        etGroupMessage = findViewById(R.id.etGroupMessage);
        if (etGroupMessage != null) {
            etGroupMessage.addTextChangedListener(new td.teladoum.baobab.utils.CapitalizeTextWatcher(etGroupMessage));
        }
        btnSendGroupMessage = findViewById(R.id.btnSendGroupMessage);
        groupprogressChars = findViewById(R.id.groupprogressChars);
        tvCounter = findViewById(R.id.tvCounter);
        if (groupprogressChars != null) groupprogressChars.setMax(MAX_CHARS);
        setupCharacterCounter();
    }

    private void setupCharacterCounter() {
        if (etGroupMessage == null) return;
        etGroupMessage.addTextChangedListener(new android.text.TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {}

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
                int length = s.length();
                if (tvCounter != null) tvCounter.setText(length + "/" + MAX_CHARS);
                if (groupprogressChars != null) groupprogressChars.setProgress(length);
                if (btnSendGroupMessage != null) btnSendGroupMessage.setEnabled(length <= MAX_CHARS);
            }

            @Override
            public void afterTextChanged(android.text.Editable s) {}
        });
    }

    private void setupToolbar() {
        setSupportActionBar(toolbarGroupChat);
        if (getSupportActionBar() != null) {
            getSupportActionBar().setDisplayHomeAsUpEnabled(true);
            getSupportActionBar().setDisplayShowTitleEnabled(false);
        }
    }

    /**
     * Configure le RecyclerView pour afficher les messages du groupe avec gestion
     * des clics, likes, réponses et réactions.
     */
    private void setupRecyclerView() {
        LinearLayoutManager layoutManager = new LinearLayoutManager(this);
        layoutManager.setStackFromEnd(true);
        rvGroupMessages.setLayoutManager(layoutManager);

        adapter = new GroupMessageAdapter(
                messageList,
                currentUserId,
                imagePath -> showImagePreviewDialog(imagePath),
                videoPath -> showVideoPreviewDialog(videoPath),
                filePath -> openPdfFile(filePath),
                audioPath -> playAudioMessage(audioPath),
                message -> toggleGroupMessageLike(message)
        );
        adapter.setOnGroupMessageLongClickListener(msg -> showGroupMessageOptionsDialog(msg));
        adapter.setOnGroupMessageDoubleClickListener(msg -> showGroupMessageOptionsDialog(msg));
        rvGroupMessages.setAdapter(adapter);
    }

    /**
     * Charge les informations du groupe et gère l'état de verrouillage ou de blocage
     * selon les privilèges administrateur de l'utilisateur.
     */
    private void loadGroupInfo() {
        Group cachedGroup = groupRepository.getGroupById(groupId);
        if (cachedGroup != null) currentGroup = cachedGroup;
        // Un cache vide sur un nouveau telephone n'est pas une preuve de suppression.
        if (currentGroup == null) return;

        isAdmin = groupRepository.isUserAdmin(groupId, currentUserId);

        tvGroupChatTitle.setText(currentGroup.getName());
        tvGroupChatSubTitle.setText(getString(R.string.group_chat_members_count_format, currentGroup.getMemberCount()));

        TextView tvLockedInfo = layoutGroupLockedBanner != null ? (TextView) layoutGroupLockedBanner.findViewById(R.id.tvGroupLockedInfo) : null;

        if (currentGroup.isBlocked()) {
            layoutGroupSend.setVisibility(View.GONE);
            if (layoutGroupLockedBanner != null) {
                layoutGroupLockedBanner.setVisibility(View.VISIBLE);
                if (tvLockedInfo != null) {
                    tvLockedInfo.setText(getString(R.string.group_chat_blocked_admin));
                }
            }
        } else if (currentGroup.isLocked() && !isAdmin) {
            layoutGroupSend.setVisibility(View.GONE);
            if (layoutGroupLockedBanner != null) {
                layoutGroupLockedBanner.setVisibility(View.VISIBLE);
                if (tvLockedInfo != null) {
                    tvLockedInfo.setText(getString(R.string.group_chat_locked_admin));
                }
            }
        } else {
            layoutGroupSend.setVisibility(View.VISIBLE);
            if (layoutGroupLockedBanner != null) {
                layoutGroupLockedBanner.setVisibility(View.GONE);
            }
        }

        if (!currentGroup.isVoiceEnabled() && !isAdmin) {
            if (ibRecordAudio != null) ibRecordAudio.setVisibility(View.GONE);
        } else {
            if (ibRecordAudio != null) ibRecordAudio.setVisibility(View.VISIBLE);
        }
    }

    /**
     * Charge et synchronise les messages du groupe depuis le ViewModel.
     */
    private void loadGroupMessages() {
        if (groupChatViewModel != null) {
            groupChatViewModel.loadMessages(groupId, currentUserId);
        } else {
            List<GroupMessage> list = groupRepository.getGroupMessages(groupId, currentUserId);
            messageList.clear();
            messageList.addAll(list);
            adapter.notifyDataSetChanged();
            if (!messageList.isEmpty()) {
                rvGroupMessages.smoothScrollToPosition(messageList.size() - 1);
            }
        }
    }

    /**
     * Valide et envoie un message texte dans le groupe via le ViewModel.
     */
    private void sendTextMessage() {
        if (currentGroup != null && currentGroup.isBlocked()) {
            Toasty.warning(this, getString(R.string.group_chat_blocked_toast), Toast.LENGTH_SHORT).show();
            return;
        }
        if (currentGroup != null && currentGroup.isLocked() && !isAdmin) {
            Toasty.warning(this, getString(R.string.group_chat_locked_admin_toast), Toast.LENGTH_SHORT).show();
            return;
        }

        String text = etGroupMessage.getText().toString().trim();
        if (text.isEmpty()) return;

        Integer replyId = replyingToGroupMessage != null ? replyingToGroupMessage.getId() : null;
        String replyText = replyingToGroupMessage != null ? getFormattedReplyText(replyingToGroupMessage) : null;
        cancelQuoteReply();

        if (groupChatViewModel != null) {
            groupChatViewModel.sendTextMessage(groupId, currentUserId, text, replyId, replyText);
        } else {
            groupRepository.sendGroupMessage(groupId, currentUserId, text, null, replyId, replyText);
            loadGroupMessages();
        }

        etGroupMessage.setText("");
        if (tvCounter != null) tvCounter.setText("0/" + MAX_CHARS);
        if (groupprogressChars != null) groupprogressChars.setProgress(0);
    }

    private void sendGroupImageMessage(String imagePath) {
        if (currentGroup != null && currentGroup.isBlocked()) {
            Toasty.warning(this, getString(R.string.group_chat_blocked_toast), Toast.LENGTH_SHORT).show();
            return;
        }
        if (currentGroup != null && currentGroup.isLocked() && !isAdmin) {
            Toasty.warning(this, getString(R.string.group_chat_locked_admin_toast), Toasty.LENGTH_SHORT).show();
            return;
        }

        Integer replyId = replyingToGroupMessage != null ? replyingToGroupMessage.getId() : null;
        String replyText = replyingToGroupMessage != null ? getFormattedReplyText(replyingToGroupMessage) : null;
        boolean sent = groupRepository.sendGroupMessage(groupId, currentUserId, null, imagePath, replyId, replyText);
        cancelQuoteReply();
        if (sent) {
            loadGroupMessages();
        }
    }

    private void sendGroupVideoMessage(String videoPath) {
        Integer replyId = replyingToGroupMessage != null ? replyingToGroupMessage.getId() : null;
        String replyText = replyingToGroupMessage != null ? getFormattedReplyText(replyingToGroupMessage) : null;
        boolean sent = groupRepository.sendGroupVideoMessage(groupId, currentUserId, videoPath, replyId, replyText);
        cancelQuoteReply();
        if (sent) {
            loadGroupMessages();
        }
    }

    private void sendGroupFileMessage(String filePath, String fileName) {
        Integer replyId = replyingToGroupMessage != null ? replyingToGroupMessage.getId() : null;
        String replyText = replyingToGroupMessage != null ? getFormattedReplyText(replyingToGroupMessage) : null;
        boolean sent = groupRepository.sendGroupFileMessage(groupId, currentUserId, filePath, fileName, replyId, replyText);
        cancelQuoteReply();
        if (sent) {
            loadGroupMessages();
        } else {
            Toasty.error(this, getString(R.string.group_chat_file_send_error), Toast.LENGTH_SHORT).show();
        }
    }

    private void startGroupVoiceRecording() {
        startRecordingAudio();
    }

    private void startRecordingAudio() {
        try {
            File dir = new File(getFilesDir(), "voice_messages");
            if (!dir.exists()) dir.mkdirs();
            currentAudioRecordingPath = new File(dir, "audio_" + System.currentTimeMillis() + ".3gp").getAbsolutePath();

            mediaRecorder = new android.media.MediaRecorder();
            mediaRecorder.setAudioSource(android.media.MediaRecorder.AudioSource.MIC);
            mediaRecorder.setOutputFormat(android.media.MediaRecorder.OutputFormat.THREE_GPP);
            mediaRecorder.setAudioEncoder(android.media.MediaRecorder.AudioEncoder.AMR_NB);
            mediaRecorder.setOutputFile(currentAudioRecordingPath);
            mediaRecorder.prepare();
            mediaRecorder.start();
            isRecording = true;
            recordedAmplitudes.clear();
            waveformHandler.post(updateWaveformRunnable);

            if (layoutRecordingIndicator != null) layoutRecordingIndicator.setVisibility(View.VISIBLE);
            if (etGroupMessage != null) etGroupMessage.setVisibility(View.GONE);
            if (btnSendGroupMessage != null) btnSendGroupMessage.setVisibility(View.GONE);
            if (ibAttachGroupImage != null) ibAttachGroupImage.setVisibility(View.GONE);
            if (ibRecordAudio != null) ibRecordAudio.setVisibility(View.GONE);

            recordingStartTime = System.currentTimeMillis();
            waveformHandler.post(timerRunnable);

            startPulsingAnimation();
            Toasty.info(this, getString(R.string.group_chat_voice_hint), Toast.LENGTH_SHORT).show();
        } catch (Exception e) {
            e.printStackTrace();
            Toasty.error(this, getString(R.string.group_chat_mic_error), Toast.LENGTH_SHORT).show();
            isRecording = false;
        }
    }

    private void cancelAudioRecording() {
        if (!isRecording) return;
        try {
            waveformHandler.removeCallbacks(updateWaveformRunnable);
            waveformHandler.removeCallbacks(timerRunnable);
            mediaRecorder.stop();
            mediaRecorder.release();
            mediaRecorder = null;
            isRecording = false;

            if (currentAudioRecordingPath != null) {
                new File(currentAudioRecordingPath).delete();
            }

            if (layoutRecordingIndicator != null) layoutRecordingIndicator.setVisibility(View.GONE);
            if (waveformRecording != null) waveformRecording.setWaveform(new ArrayList<>());
            if (etGroupMessage != null) etGroupMessage.setVisibility(View.VISIBLE);
            if (btnSendGroupMessage != null) btnSendGroupMessage.setVisibility(View.VISIBLE);
            if (ibAttachGroupImage != null) ibAttachGroupImage.setVisibility(View.VISIBLE);
            if (ibRecordAudio != null) {
                ibRecordAudio.setVisibility(View.VISIBLE);
                ibRecordAudio.setImageResource(R.drawable.mic);
            }
            stopPulsingAnimation();
            Toasty.info(this, getString(R.string.group_chat_recording_cancelled), Toast.LENGTH_SHORT).show();
        } catch (Exception e) {
            e.printStackTrace();
            isRecording = false;
        }
    }

    private void stopAndSendGroupVoice() {
        if (!isRecording) return;
        try {
            waveformHandler.removeCallbacks(updateWaveformRunnable);
            waveformHandler.removeCallbacks(timerRunnable);
            mediaRecorder.stop();
            mediaRecorder.release();
            mediaRecorder = null;
            isRecording = false;

            if (layoutRecordingIndicator != null) layoutRecordingIndicator.setVisibility(View.GONE);
            if (waveformRecording != null) waveformRecording.setWaveform(new ArrayList<>());
            if (etGroupMessage != null) etGroupMessage.setVisibility(View.VISIBLE);
            if (btnSendGroupMessage != null) btnSendGroupMessage.setVisibility(View.VISIBLE);
            if (ibAttachGroupImage != null) ibAttachGroupImage.setVisibility(View.VISIBLE);
            if (ibRecordAudio != null) {
                ibRecordAudio.setVisibility(View.VISIBLE);
                ibRecordAudio.setImageResource(R.drawable.mic);
            }
            stopPulsingAnimation();

            if (currentAudioRecordingPath != null) {
                Integer replyId = replyingToGroupMessage != null ? replyingToGroupMessage.getId() : null;
                String replyText = replyingToGroupMessage != null ? getFormattedReplyText(replyingToGroupMessage) : null;
                boolean sent = groupRepository.sendGroupAudioMessage(groupId, currentUserId, currentAudioRecordingPath, replyId, replyText, recordedAmplitudes);
                cancelQuoteReply();
                if (sent) {
                    loadGroupMessages();
                    Toasty.success(this, getString(R.string.group_chat_voice_sent), Toast.LENGTH_SHORT).show();
                }
            }
        } catch (Exception e) {
            e.printStackTrace();
            isRecording = false;
            if (layoutRecordingIndicator != null) layoutRecordingIndicator.setVisibility(View.GONE);
            if (waveformRecording != null) waveformRecording.setWaveform(new ArrayList<>());
            if (etGroupMessage != null) etGroupMessage.setVisibility(View.VISIBLE);
            if (btnSendGroupMessage != null) btnSendGroupMessage.setVisibility(View.VISIBLE);
            if (ibAttachGroupImage != null) ibAttachGroupImage.setVisibility(View.VISIBLE);
            if (ibRecordAudio != null) {
                ibRecordAudio.setVisibility(View.VISIBLE);
                ibRecordAudio.setImageResource(R.drawable.mic);
            }
            stopPulsingAnimation();
            Toasty.error(this, getString(R.string.group_chat_audio_error), Toast.LENGTH_SHORT).show();
        }
    }

    private void playAudioMessage(String audioPath) {
        if (audioPath == null || audioPath.trim().isEmpty()) return;
        if (activePlayer != null && activePlayer.isPlaying()) {
            releaseActivePlayer();
        }
        try {
            activePlayer = new android.media.MediaPlayer();
            activePlayer.setDataSource(audioPath);
            activePlayer.setOnErrorListener((mp, what, extra) -> {
                releaseActivePlayer();
                Toasty.error(
                        GroupChatActivity.this,
                        getString(R.string.group_chat_audio_play_error),
                        Toast.LENGTH_SHORT
                ).show();
                return true;
            });
            activePlayer.setOnCompletionListener(mp -> releaseActivePlayer());
            activePlayer.prepare();
            activePlayer.start();
            currentlyPlayingPath = audioPath;
            Toasty.info(this, getString(R.string.group_chat_audio_playing), Toast.LENGTH_SHORT).show();
        } catch (Exception e) {
            e.printStackTrace();
            releaseActivePlayer();
            Toasty.error(this, getString(R.string.group_chat_audio_play_error), Toast.LENGTH_SHORT).show();
        }
    }

    /**
     * Affiche le menu de sélection de médias et fichiers pour le groupe
     * (photos, vidéos, documents PDF, etc.).
     */
    private void showMediaSelectionOptions() {
        String[] options = {
                getString(R.string.group_chat_media_opt_1),
                getString(R.string.group_chat_media_opt_2),
                getString(R.string.group_chat_media_opt_3),
                getString(R.string.group_chat_media_opt_4)
        };
        new AlertDialog.Builder(this)
                .setTitle(getString(R.string.group_chat_attach_title))
                .setItems(options, (dialog, which) -> {
                    if (which == 0) {
                        launchCropper();
                    } else if (which == 1) {
                        Intent intent = new Intent(Intent.ACTION_PICK);
                        intent.setDataAndType(android.provider.MediaStore.Images.Media.EXTERNAL_CONTENT_URI, "image/*");
                        intent.putExtra(Intent.EXTRA_ALLOW_MULTIPLE, true);
                        intent.putExtra(android.provider.DocumentsContract.EXTRA_INITIAL_URI, android.provider.MediaStore.Images.Media.EXTERNAL_CONTENT_URI);
                        multipleImagePickerLauncher.launch(intent);
                    } else if (which == 2) {
                        videoPickerLauncher.launch("video/*");
                    } else if (which == 3) {
                        pdfPickerLauncher.launch("application/pdf");
                    }
                })
                .show();
    }

    private void launchCropper() {
        CropImageOptions options = ImageUtils.getDefaultCropImageOptions();
        options.imageSourceIncludeGallery = true;
        options.imageSourceIncludeCamera = true;
        options.activityTitle = getString(R.string.group_chat_attach_photo_title);
        imagePickerLauncher.launch(new CropImageContractOptions(null, options));
    }

    private void showImagePreviewDialog(String imagePath) {
        if (imagePath == null || imagePath.trim().isEmpty()) return;

        List<String> imageList = new ArrayList<>();
        int clickedIndex = 0;
        if (messageList != null) {
            for (GroupMessage msg : messageList) {
                if (msg.getImagePath() != null && !msg.getImagePath().trim().isEmpty()) {
                    imageList.add(msg.getImagePath());
                    if (msg.getImagePath().equals(imagePath)) {
                        clickedIndex = imageList.size() - 1;
                    }
                }
            }
        }
        if (imageList.isEmpty()) {
            imageList.add(imagePath);
        }

        showImagePreviewDialog(imageList, clickedIndex, imagePath);
    }

    private void showImagePreviewDialog(List<String> imageList, int initialIndex, String singleImagePath) {
        View dialogView = LayoutInflater.from(this).inflate(R.layout.dialog_image_preview, null);
        androidx.viewpager2.widget.ViewPager2 viewPagerPreview = dialogView.findViewById(R.id.viewPagerPreview);
        ImageView imgEnlarged = dialogView.findViewById(R.id.imgEnlarged);
        TextView tvPageIndicator = dialogView.findViewById(R.id.tvPageIndicator);
        ImageButton ibClose = dialogView.findViewById(R.id.ibClosePreview);
        ImageButton ibShare = dialogView.findViewById(R.id.ibSharePreview);
        ImageButton ibDownload = dialogView.findViewById(R.id.ibDownloadPreview);

        if (ibClose != null) ibClose.bringToFront();
        if (ibShare != null) {
            ibShare.bringToFront();
            ibShare.setOnClickListener(v -> {
                int currentItem = viewPagerPreview != null ? viewPagerPreview.getCurrentItem() : 0;
                String path = (currentItem < imageList.size()) ? imageList.get(currentItem) : singleImagePath;
                Intent shareIntent = new Intent(Intent.ACTION_SEND);
                shareIntent.setType("text/plain");
                shareIntent.putExtra(Intent.EXTRA_TEXT, "Regarde cette image sur BaobabTD : " + (path != null ? path : ""));
                startActivity(Intent.createChooser(shareIntent, getString(R.string.share_via)));
            });
        }
        if (ibDownload != null) {
            ibDownload.bringToFront();
            ibDownload.setOnClickListener(v -> {
                int currentItem = viewPagerPreview != null ? viewPagerPreview.getCurrentItem() : 0;
                if (currentItem < imageList.size()) {
                    ImageUtils.downloadImageToGallery(this, imageList.get(currentItem));
                }
            });
        }

        if (imageList.size() > 1) {
            if (viewPagerPreview != null) viewPagerPreview.setVisibility(View.VISIBLE);
            if (imgEnlarged != null) imgEnlarged.setVisibility(View.GONE);

            td.teladoum.baobab.adapters.ImagePreviewPagerAdapter adapter = new td.teladoum.baobab.adapters.ImagePreviewPagerAdapter(this, imageList);
            if (viewPagerPreview != null) {
                viewPagerPreview.setAdapter(adapter);
                viewPagerPreview.setCurrentItem(initialIndex, false);
            }
            if (tvPageIndicator != null) {
                tvPageIndicator.setVisibility(View.VISIBLE);
                tvPageIndicator.setText((initialIndex + 1) + " / " + imageList.size());
                if (viewPagerPreview != null) {
                    viewPagerPreview.registerOnPageChangeCallback(new androidx.viewpager2.widget.ViewPager2.OnPageChangeCallback() {
                        @Override
                        public void onPageSelected(int position) {
                            super.onPageSelected(position);
                            tvPageIndicator.setText((position + 1) + " / " + imageList.size());
                        }
                    });
                }
            }
        } else {
            if (viewPagerPreview != null) viewPagerPreview.setVisibility(View.GONE);
            if (tvPageIndicator != null) tvPageIndicator.setVisibility(View.GONE);
            if (imgEnlarged != null) {
                imgEnlarged.setVisibility(View.VISIBLE);
                String path = !imageList.isEmpty() ? imageList.get(0) : singleImagePath;
                ImageUtils.loadFullImage(this, path, imgEnlarged);
                ImageUtils.enablePinchToZoom(imgEnlarged);
            }
        }

        AlertDialog dialog = new AlertDialog.Builder(this, android.R.style.Theme_Black_NoTitleBar_Fullscreen)
                .setView(dialogView)
                .create();

        if (ibClose != null) {
            ibClose.bringToFront();
            ibClose.setOnClickListener(v -> DialogUtils.safeDismiss(dialog));
        }

        dialog.show();
    }

    private void showGroupMessageOptionsDialog(GroupMessage message) {
        View dialogView = LayoutInflater.from(this).inflate(R.layout.dialog_messenger_message_options, null);
        AlertDialog dialog = new AlertDialog.Builder(this)
                .setView(dialogView)
                .create();

        if (dialog.getWindow() != null) {
            dialog.getWindow().setBackgroundDrawable(new android.graphics.drawable.ColorDrawable(android.graphics.Color.TRANSPARENT));
        }

        // Réactions émojis (Style Messenger)
        LinearLayout container = dialogView.findViewById(R.id.layoutReactionsContainer);
        if (container != null) {
            String[] emojis = new String[]{
                    "👍", "❤️", "🥰", "😄", "😮", "😢", "😡",
                    "👁️", "👍🏽", "☝🏽", "🐘", "🦣", "🦏", "🐓", "🐦", "🦅",
                    "🍏", "⚽", "📚", "🔐", "🌟", "🐅", "🦮", "🐪", "🐫",
                    "🐿️", "🦔", "🦌", "⭐"
            };
            for (String emoji : emojis) {
                TextView tv = new TextView(this);
                int size = (int) (40 * getResources().getDisplayMetrics().density);
                tv.setLayoutParams(new LinearLayout.LayoutParams(size, size));
                tv.setGravity(android.view.Gravity.CENTER);
                tv.setText(emoji);
                tv.setTextSize(22f);
                android.util.TypedValue outValue = new android.util.TypedValue();
                getTheme().resolveAttribute(android.R.attr.selectableItemBackgroundBorderless, outValue, true);
                tv.setBackgroundResource(outValue.resourceId);
                tv.setOnClickListener(v -> {
                    applyGroupChatReaction(message, emoji);
                    dialog.dismiss();
                });
                container.addView(tv);
            }
        }

        // Actions d'interaction
        dialogView.findViewById(R.id.actionReply).setOnClickListener(v -> {
            setupQuoteReply(message);
            dialog.dismiss();
        });

        dialogView.findViewById(R.id.actionCopy).setOnClickListener(v -> {
            android.content.ClipboardManager clipboard = (android.content.ClipboardManager) getSystemService(CLIPBOARD_SERVICE);
            android.content.ClipData clip = android.content.ClipData.newPlainText("Message", message.getMessage());
            if (clipboard != null) clipboard.setPrimaryClip(clip);
            Toasty.success(this, getString(R.string.group_chat_msg_copied), Toast.LENGTH_SHORT).show();
            dialog.dismiss();
        });

        dialogView.findViewById(R.id.actionTranslate).setOnClickListener(v -> {
            if (message.getMessage() != null && !message.getMessage().isEmpty()) {
                GeminiHelper.showTranslateDialog(this, message.getMessage());
            } else {
                Toasty.info(this, getString(R.string.group_chat_no_text_to_translate), Toast.LENGTH_SHORT).show();
            }
            dialog.dismiss();
        });

        TextView actionPin = dialogView.findViewById(R.id.actionPin);
        if (actionPin != null) {
            actionPin.setText(message.isPinned() ? getString(R.string.group_chat_unpin_message) : getString(R.string.group_chat_pin_message));
            actionPin.setOnClickListener(v -> {
                boolean newPinned = !message.isPinned();
                message.setPinned(newPinned);
                updatePinnedMessageBanner(newPinned ? message : null);
                Toasty.success(this, newPinned ? getString(R.string.group_chat_msg_pinned) : getString(R.string.group_chat_msg_unpinned), Toast.LENGTH_SHORT).show();
                dialog.dismiss();
            });
        }

        View layoutOwnerActions = dialogView.findViewById(R.id.layoutOwnerActions);
        View actionEdit = dialogView.findViewById(R.id.actionEdit);
        if (actionEdit != null) {
            if (message.getSenderId() == currentUserId || isAdmin) {
                actionEdit.setVisibility(View.VISIBLE);
                actionEdit.setOnClickListener(v -> {
                    showEditGroupMessageDialog(message);
                    dialog.dismiss();
                });
            } else {
                actionEdit.setVisibility(View.GONE);
            }
        }

        if (layoutOwnerActions != null) layoutOwnerActions.setVisibility(View.VISIBLE);

        View actionDelete = dialogView.findViewById(R.id.actionDelete);
        if (actionDelete != null) {
            actionDelete.setOnClickListener(v -> {
                boolean isMyMessage = (message.getSenderId() == currentUserId);
                if (isMyMessage || isAdmin) {
                    String[] options = new String[] {
                            getString(R.string.chat_delete_for_me),
                            getString(R.string.chat_delete_for_everyone)
                    };
                    new AlertDialog.Builder(this)
                            .setTitle(getString(R.string.delete))
                            .setItems(options, (dlg, which) -> {
                                boolean deleted = false;
                                if (which == 0) {
                                    deleted = groupRepository.deleteGroupMessageForMe(groupId, message.getId());
                                } else if (which == 1) {
                                    deleted = groupRepository.deleteGroupMessage(groupId, message.getId(), currentUserId);
                                }
                                if (deleted) {
                                    Toasty.success(this, getString(R.string.group_chat_msg_deleted), Toast.LENGTH_SHORT).show();
                                    loadGroupMessages();
                                } else {
                                    Toasty.error(this, getString(R.string.group_chat_delete_error), Toast.LENGTH_LONG).show();
                                }
                                dialog.dismiss();
                            })
                            .show();
                } else {
                    new AlertDialog.Builder(this)
                            .setTitle(getString(R.string.delete))
                            .setMessage(getString(R.string.chat_delete_for_me_confirm))
                            .setPositiveButton(getString(R.string.chat_delete_for_me), (dlg, which) -> {
                                boolean deleted = groupRepository.deleteGroupMessageForMe(groupId, message.getId());
                                if (deleted) {
                                    Toasty.success(this, getString(R.string.group_chat_msg_deleted), Toast.LENGTH_SHORT).show();
                                    loadGroupMessages();
                                } else {
                                    Toasty.error(this, getString(R.string.group_chat_delete_error), Toast.LENGTH_LONG).show();
                                }
                                dialog.dismiss();
                            })
                            .setNegativeButton(getString(R.string.cancel), null)
                            .show();
                }
                dialog.dismiss();
            });
        }

        dialog.show();
    }

    private void showEditGroupMessageDialog(GroupMessage message) {
        EditText input = new EditText(this);
        input.setText(message.getMessage());
        input.setSelection(input.getText().length());

        new AlertDialog.Builder(this)
                .setTitle(getString(R.string.dialog_title_edit_message))
                .setView(input)
                .setPositiveButton(getString(R.string.btn_save), (dialog, which) -> {
                    String newText = input.getText().toString().trim();
                    if (!newText.isEmpty()) {
                        boolean updated = groupRepository.updateGroupMessage(groupId, message.getId(), currentUserId, newText);
                        if (updated) {
                            Toasty.success(this, getString(R.string.chat_message_edited), Toast.LENGTH_SHORT).show();
                            loadGroupMessages();
                        } else {
                            Toasty.error(this, getString(R.string.chat_edit_error), Toast.LENGTH_LONG).show();
                        }
                    }
                })
                .setNegativeButton(getString(R.string.cancel), null)
                .show();
    }



    private void applyGroupChatReaction(GroupMessage message, String emoji) {
        String newReaction = emoji.equals(message.getReaction()) ? null : emoji;
        message.setReaction(newReaction);
        groupRepository.setGroupMessageReaction(groupId, message.getId(), currentUserId, newReaction);
        if (adapter != null) {
            adapter.notifyDataSetChanged();
        }
        loadGroupMessages();
    }

    private void showVideoPreviewDialog(String videoPath) {
        if (videoPath == null || videoPath.trim().isEmpty()) return;

        android.widget.VideoView videoView = new android.widget.VideoView(this);
        videoView.setVideoPath(videoPath);
        android.widget.MediaController mediaController = new android.widget.MediaController(this);
        mediaController.setAnchorView(videoView);
        videoView.setMediaController(mediaController);

        AlertDialog dialog = new AlertDialog.Builder(this, android.R.style.Theme_Black_NoTitleBar_Fullscreen)
                .setView(videoView)
                .create();

        dialog.setOnDismissListener(d -> videoView.stopPlayback());
        dialog.show();
        videoView.start();
    }

    private void openPdfFile(String filePath) {
        if (filePath == null || filePath.trim().isEmpty()) return;
        try {
            File file = new File(filePath);
            Uri uri = androidx.core.content.FileProvider.getUriForFile(this, getApplicationContext().getPackageName() + ".fileprovider", file);
            Intent intent = new Intent(Intent.ACTION_VIEW);
            intent.setDataAndType(uri, "application/pdf");
            intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
            startActivity(intent);
        } catch (Exception e) {
            Toasty.error(this, getString(R.string.group_chat_pdf_error), Toast.LENGTH_SHORT).show();
        }
    }

    private void toggleGroupMessageLike(GroupMessage message) {
        boolean isLiked = groupRepository.toggleLikeGroupMessage(message.getId(), currentUserId);
        if (isLiked) {
            Toasty.info(this, getString(R.string.group_chat_like_toast), Toast.LENGTH_SHORT).show();
        }
        loadGroupMessages();
    }



    @Override
    public boolean onCreateOptionsMenu(Menu menu) {
        menu.add(0, 4003, 0, getString(R.string.group_chat_ai_summary_menu));
        menu.add(0, 4004, 0, getString(R.string.group_chat_search_message_menu));
        menu.add(0, 4001, 0, getString(R.string.group_chat_voice_call_menu));
        menu.add(0, 4002, 0, getString(R.string.group_chat_video_call_menu));
        return true;
    }

    private void showSearchGroupMessageDialog() {
        EditText input = new EditText(this);
        input.setHint(getString(R.string.hint_keyword_or_text));
        new AlertDialog.Builder(this)
                .setTitle(getString(R.string.group_chat_search_title))
                .setView(input)
                .setPositiveButton(R.string.action_search, (dialog, which) -> {
                    String query = input.getText().toString().trim().toLowerCase();
                    if (query.isEmpty()) return;
                    List<GroupMessage> matching = new ArrayList<>();
                    for (int i = 0; i < messageList.size(); i++) {
                        GroupMessage m = messageList.get(i);
                        if (m.getMessage() != null && m.getMessage().toLowerCase().contains(query)) {
                            matching.add(m);
                        }
                    }
                    if (matching.isEmpty()) {
                        Toasty.info(this, getString(R.string.group_chat_no_messages_found_query, query), Toast.LENGTH_SHORT).show();
                    } else {
                        String[] titles = new String[matching.size()];
                        for (int i = 0; i < matching.size(); i++) {
                            GroupMessage m = matching.get(i);
                            titles[i] = (m.getCreatedAt() != null ? m.getCreatedAt() : "") + " : " + m.getMessage();
                        }
                        new AlertDialog.Builder(this)
                                .setTitle(getString(R.string.group_chat_results_format, matching.size()))
                                .setItems(titles, (d, w) -> {
                                    GroupMessage selected = matching.get(w);
                                    int index = messageList.indexOf(selected);
                                    if (index != -1) {
                                        rvGroupMessages.smoothScrollToPosition(index);
                                    }
                                })
                                .setNegativeButton(R.string.close, null)
                                .show();
                    }
                })
                .setNegativeButton(android.R.string.cancel, null)
                .show();
    }

    @Override
    public boolean onOptionsItemSelected(@NonNull MenuItem item) {
        if (item.getItemId() == android.R.id.home) {
            finish();
            return true;
        } else if (item.getItemId() == 4003) {
            summarizeGroupWithAi();
            return true;
        } else if (item.getItemId() == 4004) {
            showSearchGroupMessageDialog();
            return true;
        } else if (item.getItemId() == 4001) {
            Toasty.info(GroupChatActivity.this, getString(R.string.group_chat_voice_call_configuring), Toast.LENGTH_SHORT).show();
            return true;
        } else if (item.getItemId() == 4002) {
            Toasty.info(GroupChatActivity.this, getString(R.string.group_chat_video_call_configuring), Toast.LENGTH_SHORT).show();
            return true;
        }
        return super.onOptionsItemSelected(item);
    }

    /**
     * Résume les discussions du groupe en cours à l'aide de l'assistant IA (Gemini).
     */
    private void summarizeGroupWithAi() {
        if (messageList == null || messageList.isEmpty()) {
            Toasty.info(this, getString(R.string.group_chat_no_messages_to_summarize), Toast.LENGTH_SHORT).show();
            return;
        }

        List<String> formattedMsgs = new ArrayList<>();
        for (GroupMessage m : messageList) {
            if (m.getMessage() != null && !m.getMessage().trim().isEmpty()) {
                String sender = m.getSenderName() != null ? m.getSenderName() : getString(R.string.group_member_default);
                formattedMsgs.add(sender + ": " + m.getMessage());
            }
        }

        Toasty.info(this, getString(R.string.group_chat_generating_ai_summary), Toast.LENGTH_SHORT).show();
        GeminiHelper.summarizeChatMessages(this, formattedMsgs, new GeminiHelper.AiCallback() {
            @Override
            public void onSuccess(String result) {
                new AlertDialog.Builder(GroupChatActivity.this)
                        .setTitle(getString(R.string.group_chat_ai_summary_title))
                        .setMessage(result)
                        .setPositiveButton(android.R.string.ok, null)
                        .show();
            }

            @Override
            public void onError(String error) {
                Toasty.error(GroupChatActivity.this, getString(R.string.toast_ai_error, error), Toast.LENGTH_SHORT).show();
            }
        });
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, @NonNull String[] permissions, @NonNull int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode == 102) {
            if (grantResults.length > 0 && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
                startGroupVoiceRecording();
            } else {
                Toasty.error(this, getString(R.string.permission_microphone_denied), Toast.LENGTH_SHORT).show();
            }
        }
    }

    /**
     * Adaptateur RecyclerView pour l'affichage des messages de groupe.
     */
    private static class GroupMessageAdapter extends RecyclerView.Adapter<GroupMessageAdapter.ViewHolder> {

        private final List<GroupMessage> list;
        private final int currentUserId;
        private final OnGroupImageClickListener imageClickListener;
        private final OnGroupVideoClickListener videoClickListener;
        private final OnGroupFileClickListener fileClickListener;
        private final OnGroupAudioClickListener audioClickListener;
        private final OnGroupMessageLikeListener likeListener;
        private OnGroupMessageLongClickListener longClickListener;

        interface OnGroupImageClickListener {
            void onImageClick(String imagePath);
        }

        interface OnGroupVideoClickListener {
            void onVideoClick(String videoPath);
        }

        interface OnGroupFileClickListener {
            void onFileClick(String filePath);
        }

        interface OnGroupAudioClickListener {
            void onAudioClick(String audioPath);
        }

        interface OnGroupMessageLikeListener {
            void onMessageLike(GroupMessage message);
        }

        interface OnGroupMessageLongClickListener {
            void onMessageLongClick(GroupMessage message);
        }

        interface OnGroupMessageDoubleClickListener {
            void onMessageDoubleClick(GroupMessage message);
        }

        private OnGroupMessageDoubleClickListener doubleClickListener;

        public void setOnGroupMessageLongClickListener(OnGroupMessageLongClickListener listener) {
            this.longClickListener = listener;
        }

        public void setOnGroupMessageDoubleClickListener(OnGroupMessageDoubleClickListener listener) {
            this.doubleClickListener = listener;
        }

        public GroupMessageAdapter(List<GroupMessage> list,
                                   int currentUserId,
                                   OnGroupImageClickListener imageClickListener,
                                   OnGroupVideoClickListener videoClickListener,
                                   OnGroupFileClickListener fileClickListener,
                                   OnGroupAudioClickListener audioClickListener,
                                   OnGroupMessageLikeListener likeListener) {
            this.list = list;
            this.currentUserId = currentUserId;
            this.imageClickListener = imageClickListener;
            this.videoClickListener = videoClickListener;
            this.fileClickListener = fileClickListener;
            this.audioClickListener = audioClickListener;
            this.likeListener = likeListener;
        }

        @NonNull
        @Override
        public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            View view = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_group_message, parent, false);
            return new ViewHolder(view);
        }

        @Override
        public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
            GroupMessage msg = list.get(position);

            boolean isMe = (msg.getSenderId() == currentUserId);

            if (isMe) {
                holder.layoutMessageContainer.setGravity(android.view.Gravity.END);
                holder.layoutBubble.setBackgroundResource(R.drawable.message_sent_background);
                holder.tvSenderName.setVisibility(View.GONE);
                holder.imgSenderAvatar.setVisibility(View.GONE);
            } else {
                holder.layoutMessageContainer.setGravity(android.view.Gravity.START);
                holder.layoutBubble.setBackgroundResource(R.drawable.message_received_background);
                holder.tvSenderName.setVisibility(View.VISIBLE);
                holder.tvSenderName.setText(msg.getSenderName());
                holder.imgSenderAvatar.setVisibility(View.VISIBLE);
                ImageUtils.loadProfileImage(holder.itemView.getContext(), msg.getSenderAvatar(), holder.imgSenderAvatar);
            }

            // Call Message
            if (msg.isCallMessage()) {
                if (holder.layoutCallCardGroup != null) holder.layoutCallCardGroup.setVisibility(View.VISIBLE);
                if (holder.imgGroupMessagePhoto != null) holder.imgGroupMessagePhoto.setVisibility(View.GONE);
                if (holder.layoutGroupVideoContainer != null) holder.layoutGroupVideoContainer.setVisibility(View.GONE);
                if (holder.layoutGroupFileContainer != null) holder.layoutGroupFileContainer.setVisibility(View.GONE);
                if (holder.layoutAudioContainer != null) holder.layoutAudioContainer.setVisibility(View.GONE);
                if (holder.tvGroupMessageText != null) holder.tvGroupMessageText.setVisibility(View.GONE);

                android.content.Context ctx = holder.itemView.getContext();
                if (holder.tvCallTitleGroup != null) {
                    holder.tvCallTitleGroup.setText(msg.isVideoCall() ? ctx.getString(R.string.group_video_call) : ctx.getString(R.string.group_voice_call));
                }
                if (holder.tvCallDetailsGroup != null) {
                    String status = msg.getCallStatus();
                    if ("SUCCESS".equals(status)) {
                        long secs = msg.getCallDurationSeconds();
                        long mins = secs / 60;
                        long remSecs = secs % 60;
                        holder.tvCallDetailsGroup.setText(ctx.getString(R.string.call_duration_format, mins, remSecs));
                    } else if ("MISSED".equals(status)) {
                        holder.tvCallDetailsGroup.setText(ctx.getString(R.string.call_missed));
                    } else {
                        holder.tvCallDetailsGroup.setText(ctx.getString(R.string.toast_call_ended));
                    }
                }
                if (holder.imgCallIconGroup != null) {
                    holder.imgCallIconGroup.setImageResource(msg.isVideoCall() ? android.R.drawable.ic_menu_camera : android.R.drawable.ic_menu_call);
                }
                if (holder.btnCallbackGroup != null) {
                    holder.btnCallbackGroup.setOnClickListener(v -> {
                        Toasty.info(ctx, ctx.getString(R.string.callback_config_toast), Toast.LENGTH_SHORT).show();
                    });
                }
            } else {
                if (holder.layoutCallCardGroup != null) holder.layoutCallCardGroup.setVisibility(View.GONE);
            }
            if (msg.getImagePath() != null && !msg.getImagePath().trim().isEmpty()) {
                holder.imgGroupMessagePhoto.setVisibility(View.VISIBLE);
                ImageUtils.loadFullImage(holder.itemView.getContext(), msg.getImagePath(), holder.imgGroupMessagePhoto);
                setupGroupInteraction(holder.imgGroupMessagePhoto, msg, () -> {
                    if (imageClickListener != null) imageClickListener.onImageClick(msg.getImagePath());
                });
            } else {
                holder.imgGroupMessagePhoto.setVisibility(View.GONE);
                holder.imgGroupMessagePhoto.setOnClickListener(null);
                holder.imgGroupMessagePhoto.setOnLongClickListener(null);
            }

            // Video
            if (msg.getVideoPath() != null && !msg.getVideoPath().trim().isEmpty() && holder.layoutGroupVideoContainer != null && holder.imgGroupVideoThumbnail != null) {
                holder.layoutGroupVideoContainer.setVisibility(View.VISIBLE);
                ImageUtils.loadVideoThumbnail(holder.itemView.getContext(), msg.getVideoPath(), holder.imgGroupVideoThumbnail);
                setupGroupInteraction(holder.layoutGroupVideoContainer, msg, () -> {
                    if (videoClickListener != null) videoClickListener.onVideoClick(msg.getVideoPath());
                });
            } else if (holder.layoutGroupVideoContainer != null) {
                holder.layoutGroupVideoContainer.setVisibility(View.GONE);
                holder.layoutGroupVideoContainer.setOnClickListener(null);
                holder.layoutGroupVideoContainer.setOnLongClickListener(null);
            }

            // PDF File
            if (msg.getFilePath() != null && !msg.getFilePath().trim().isEmpty() && holder.layoutGroupFileContainer != null && holder.tvGroupFileName != null) {
                holder.layoutGroupFileContainer.setVisibility(View.VISIBLE);
                holder.tvGroupFileName.setText(msg.getFileName());
                setupGroupInteraction(holder.layoutGroupFileContainer, msg, () -> {
                    if (fileClickListener != null) fileClickListener.onFileClick(msg.getFilePath());
                });
            } else if (holder.layoutGroupFileContainer != null) {
                holder.layoutGroupFileContainer.setVisibility(View.GONE);
                holder.layoutGroupFileContainer.setOnClickListener(null);
                holder.layoutGroupFileContainer.setOnLongClickListener(null);
            }

            // Audio
            if (msg.getAudioPath() != null && !msg.getAudioPath().trim().isEmpty() && holder.layoutAudioContainer != null && holder.ibAudioPlay != null) {
                holder.layoutAudioContainer.setVisibility(View.VISIBLE);
                if (holder.tvAudioDuration != null) {
                    holder.tvAudioDuration.setText(ImageUtils.getAudioDuration(msg.getAudioPath()));
                }
                if (holder.waveformViewGroup != null) {
                    List<Float> floatAmps;
                    if (msg.getWaveform() != null && !msg.getWaveform().isEmpty()) {
                        long durationMs = ImageUtils.getAudioDurationMs(msg.getAudioPath());
                        floatAmps = td.teladoum.baobab.utils.WaveformUtils.processRawAmplitudes(msg.getWaveform(), durationMs);
                    } else {
                        floatAmps = new ArrayList<>();
                        for (int i = 0; i < 20; i++) {
                            floatAmps.add((float) (Math.random() * 20f + 5f));
                        }
                    }
                    holder.waveformViewGroup.setWaveform(floatAmps);
                }
                setupGroupInteraction(holder.layoutAudioContainer, msg, () -> {
                    if (audioClickListener != null) audioClickListener.onAudioClick(msg.getAudioPath());
                });
                holder.ibAudioPlay.setOnClickListener(v -> {
                    if (audioClickListener != null) audioClickListener.onAudioClick(msg.getAudioPath());
                });
                holder.ibAudioPlay.setOnLongClickListener(v -> {
                    if (longClickListener != null) {
                        longClickListener.onMessageLongClick(msg);
                        return true;
                    }
                    return false;
                });
            } else if (holder.layoutAudioContainer != null) {
                holder.layoutAudioContainer.setVisibility(View.GONE);
                holder.layoutAudioContainer.setOnClickListener(null);
                holder.layoutAudioContainer.setOnLongClickListener(null);
            }

            // Text
            if (msg.getMessage() != null && !msg.getMessage().trim().isEmpty()) {
                holder.tvGroupMessageText.setVisibility(View.VISIBLE);
                holder.tvGroupMessageText.setText(msg.getMessage());
            } else {
                holder.tvGroupMessageText.setVisibility(View.GONE);
            }

            // Quote Reply
            if (holder.layoutQuoteContainer != null && holder.txtReplyQuote != null && holder.txtQuotedMessage != null) {
                if (msg.getReplyToText() != null && !msg.getReplyToText().trim().isEmpty()) {
                    holder.layoutQuoteContainer.setVisibility(View.VISIBLE);
                    if (isMe) {
                        holder.layoutQuoteContainer.setBackgroundResource(R.drawable.bg_quote_sent);
                        holder.txtReplyQuote.setTextColor(androidx.core.content.ContextCompat.getColor(holder.itemView.getContext(), R.color.white));
                        holder.txtQuotedMessage.setTextColor(androidx.core.content.ContextCompat.getColor(holder.itemView.getContext(), R.color.white));
                    } else {
                        holder.layoutQuoteContainer.setBackgroundResource(R.drawable.bg_quote_received);
                        holder.txtReplyQuote.setTextColor(androidx.core.content.ContextCompat.getColor(holder.itemView.getContext(), R.color.chat_quote_text_dark));
                        holder.txtQuotedMessage.setTextColor(androidx.core.content.ContextCompat.getColor(holder.itemView.getContext(), R.color.chat_quote_text_dark));
                    }

                    String quoted = msg.getReplyToText();
                    String replyUser = isMe ? "Vous" : (msg.getSenderName() != null ? msg.getSenderName() : "Membre");
                    String citedSnippet = quoted;
                    if (quoted.contains(" : ")) {
                        String[] parts = quoted.split(" : ", 2);
                        citedSnippet = parts[1];
                    }
                    String mention = isMe ? "Vous avez répondu" : (replyUser + " a répondu");
                    holder.txtReplyQuote.setText("↩ " + mention);
                    holder.txtQuotedMessage.setText(citedSnippet);
                } else {
                    holder.layoutQuoteContainer.setVisibility(View.GONE);
                }
            }

            holder.tvGroupMessageTime.setText(msg.getCreatedAt() != null ? msg.getCreatedAt() : "");

            if (msg.getReaction() != null && !msg.getReaction().trim().isEmpty()) {
                holder.txtReactionBadge.setVisibility(View.VISIBLE);
                holder.txtReactionBadge.setText(msg.getReaction());
            } else {
                holder.txtReactionBadge.setVisibility(View.GONE);
            }

            final long[] lastClickTime = {0};
            holder.itemView.setOnClickListener(v -> {
                long clickTime = System.currentTimeMillis();
                if (clickTime - lastClickTime[0] < 300) {
                    if (doubleClickListener != null) {
                        doubleClickListener.onMessageDoubleClick(msg);
                    }
                }
                lastClickTime[0] = clickTime;
            });

            // Like / Long Press Reaction
            holder.layoutBubble.setOnLongClickListener(v -> {
                if (longClickListener != null) {
                    longClickListener.onMessageLongClick(msg);
                    return true;
                }
                if (likeListener != null) {
                    likeListener.onMessageLike(msg);
                    return true;
                }
                return false;
            });
        }

        private void setupGroupInteraction(View view, GroupMessage msg, Runnable singleClickAction) {
            if (view == null) return;
            final long[] lastClickTime = {0};
            view.setOnClickListener(v -> {
                long clickTime = System.currentTimeMillis();
                if (clickTime - lastClickTime[0] < 300) {
                    if (doubleClickListener != null) {
                        doubleClickListener.onMessageDoubleClick(msg);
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
                    longClickListener.onMessageLongClick(msg);
                    return true;
                }
                if (likeListener != null) {
                    likeListener.onMessageLike(msg);
                    return true;
                }
                return false;
            });
        }

        @Override
        public int getItemCount() {
            return list.size();
        }

        static class ViewHolder extends RecyclerView.ViewHolder {
            LinearLayout layoutMessageContainer;
            LinearLayout layoutBubble;
            ImageView imgSenderAvatar;
            TextView tvSenderName;
            ImageView imgGroupMessagePhoto;
            View layoutGroupVideoContainer;
            ImageView imgGroupVideoThumbnail;
            View layoutGroupFileContainer;
            TextView tvGroupFileName;
            View layoutAudioContainer;
            View ibAudioPlay;
            TextView tvAudioDuration;
            td.teladoum.baobab.views.WaveformView waveformViewGroup;
            TextView tvGroupMessageText;
            TextView tvGroupMessageTime;
            TextView txtReactionBadge;
            View layoutQuoteContainer;
            TextView txtReplyQuote;
            TextView txtQuotedMessage;
            View layoutCallCardGroup;
            ImageView imgCallIconGroup;
            TextView tvCallTitleGroup;
            TextView tvCallDetailsGroup;
            Button btnCallbackGroup;

            public ViewHolder(@NonNull View itemView) {
                super(itemView);
                layoutMessageContainer = itemView.findViewById(R.id.layoutMessageContainer);
                layoutBubble = itemView.findViewById(R.id.layoutBubble);
                imgSenderAvatar = itemView.findViewById(R.id.imgSenderAvatar);
                tvSenderName = itemView.findViewById(R.id.tvSenderName);
                imgGroupMessagePhoto = itemView.findViewById(R.id.imgGroupMessagePhoto);
                layoutGroupVideoContainer = itemView.findViewById(R.id.layoutGroupVideoContainer);
                imgGroupVideoThumbnail = itemView.findViewById(R.id.imgVideoThumbnail);
                layoutGroupFileContainer = itemView.findViewById(R.id.layoutGroupFileContainer);
                tvGroupFileName = itemView.findViewById(R.id.tvGroupFileName);
                layoutAudioContainer = itemView.findViewById(R.id.layoutAudio);
                ibAudioPlay = itemView.findViewById(R.id.ibAudioPlay);
                tvAudioDuration = itemView.findViewById(R.id.tvAudioDuration);
                waveformViewGroup = itemView.findViewById(R.id.waveformViewGroup);
                tvGroupMessageText = itemView.findViewById(R.id.tvGroupMessageText);
                tvGroupMessageTime = itemView.findViewById(R.id.tvGroupMessageTime);
                txtReactionBadge = itemView.findViewById(R.id.txtReactionBadge);
                layoutQuoteContainer = itemView.findViewById(R.id.layoutQuoteContainer);
                txtReplyQuote = itemView.findViewById(R.id.txtReplyQuote);
                txtQuotedMessage = itemView.findViewById(R.id.txtQuotedMessage);
                layoutCallCardGroup = itemView.findViewById(R.id.layoutCallCardGroup);
                imgCallIconGroup = itemView.findViewById(R.id.imgCallIconGroup);
                tvCallTitleGroup = itemView.findViewById(R.id.tvCallTitleGroup);
                tvCallDetailsGroup = itemView.findViewById(R.id.tvCallDetailsGroup);
                btnCallbackGroup = itemView.findViewById(R.id.btnCallbackGroup);
            }
        }
    }
}