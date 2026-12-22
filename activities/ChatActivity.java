package td.teladoum.baobab.activities;

import android.Manifest;
import android.animation.AnimatorSet;
import android.animation.ObjectAnimator;
import android.animation.ValueAnimator;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.LayoutInflater;
import android.view.Menu;
import android.view.MenuItem;
import android.view.MotionEvent;
import android.view.View;
import android.view.animation.AccelerateDecelerateInterpolator;
import android.view.inputmethod.InputMethodManager;
import android.widget.EditText;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.LinearLayout;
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
import com.google.firebase.database.DataSnapshot;
import com.google.firebase.database.DatabaseError;
import com.google.firebase.database.FirebaseDatabase;
import com.google.firebase.database.ValueEventListener;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Date;
import java.util.List;
import java.util.Locale;

import es.dmoral.toasty.Toasty;
import td.teladoum.baobab.R;
import td.teladoum.baobab.adapters.ChatAdapter;
import td.teladoum.baobab.helpers.DialogUtils;
import td.teladoum.baobab.helpers.GeminiHelper;
import td.teladoum.baobab.models.Message;
import td.teladoum.baobab.models.User;
import td.teladoum.baobab.repositories.ConversationRepository;
import td.teladoum.baobab.repositories.MessageRepository;
import td.teladoum.baobab.repositories.UserRepository;
import td.teladoum.baobab.utils.ChatStateManager;
import td.teladoum.baobab.utils.ImageUtils;
import td.teladoum.baobab.utils.SessionManager;
import td.teladoum.baobab.utils.TimeUtils;

/**
 * Activité principale de discussion en direct (Chat).
 * Gère l'envoi/réception de messages et photos, l'affichage de l'indicateur de saisie,
 * les statuts de lecture (✓/✓✓ bleu), les réactions émojis et les réponses ciblées (Quote Reply).
 */
public class ChatActivity extends AppCompatActivity {

    public static boolean isChatVisible = false;

    private Toolbar toolbar;
    private TextView tvChatName;
    private TextView tvUserStatus;
    private TextView tvTypingIndicator;
    private ImageView imgChatAvatar;
    private View viewOnlineIndicator;

    private boolean lastKnownIsOnline = false;
    private String lastKnownLastSeen = null;
    private boolean isReceiverTyping = false;

    private RecyclerView rvMessages;

    private View layoutPinnedMessage;
    private TextView tvPinnedMessageText;
    private ImageButton ibUnpinMessage;
    private Message pinnedMessage;

    private EditText etMessage;
    private ImageButton ibAttachImage;
    private ImageButton btnSend;

    private static final String KEY_DRAFT = "draft_message";
    private static final String KEY_REPLY_ID = "reply_message_id";
    private static final String KEY_REPLY_TEXT = "reply_message_text";
    private static final String PREF_CHAT_DRAFTS = "chat_drafts";
    private static final String KEY_DRAFT_PREFIX = "draft_";
    private static final String KEY_REPLY_ID_PREFIX = "reply_id_";
    private static final String KEY_REPLY_TEXT_PREFIX = "reply_text_";
    private Integer savedReplyId = null;

    // Bandeau de réponse ciblée (Quote Reply)
    private LinearLayout layoutReplyBanner;
    private TextView tvReplyTextPreview;
    private ImageButton ibCancelReply;
    private Message replyingToMessage;

    private MessageRepository messageRepository;
    private UserRepository userRepository;
    private ConversationRepository conversationRepository;
    private SessionManager sessionManager;

    private ChatAdapter adapter;
    private List<Message> messageList;

    private int conversationId;
    private int receiverId = -1;
    private String receiverName;
    private String receiverProfileImage;

    private AlertDialog activeImageDialog;
    private long callStartTime = 0;

    private final ActivityResultLauncher<CropImageContractOptions> imagePickerLauncher =
            registerForActivityResult(new CropImageContract(), (CropImageView.CropResult result) -> {
                if (result.isSuccessful()) {
                    Uri uri = result.getUriContent();
                    if (uri != null) {
                        sendImageMessage(uri);
                    }
                } else if (result.getError() != null) {
                    // Toasty.error(this, "Auccune image selectionnée", Toasty.LENGTH_SHORT).show();
                }
            });

    private final ActivityResultLauncher<Intent> directGalleryLauncher =
            registerForActivityResult(new androidx.activity.result.contract.ActivityResultContracts.StartActivityForResult(), result -> {
                if (result.getResultCode() == RESULT_OK && result.getData() != null) {
                    Uri uri = result.getData().getData();
                    if (uri != null) {
                        CropImageOptions options = ImageUtils.getDefaultCropImageOptions();
                        options.activityTitle = getString(R.string.chat_crop_image_title);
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
                            Toasty.info(this, getString(R.string.chat_max_photos_warning), Toast.LENGTH_SHORT).show();
                        }
                        String captionText = etMessage.getText().toString().trim();
                        Integer replyId = null;
                        String replyText = null;
                        if (replyingToMessage != null && !replyingToMessage.isDeleted()) {
                            replyId = replyingToMessage.getId();
                            replyText = getFormattedReplyText(replyingToMessage);
                        }

                        boolean anySuccess = false;
                        for (int i = 0; i < count; i++) {
                            Uri uri = uris.get(i);
                            String savedPath = ImageUtils.saveImageToInternalStorage(this, uri);
                            if (savedPath != null) {
                                boolean success = messageRepository.sendMessage(
                                        conversationId,
                                        sessionManager.getUserId(),
                                        i == 0 ? captionText : "",
                                        savedPath,
                                        replyId,
                                        replyText
                                );
                                if (success) anySuccess = true;
                            }
                        }

                        if (anySuccess) {
                            etMessage.setText("");
                            cancelQuoteReply();
                            hideKeyboard();
                            loadMessages();
                            Toasty.success(this, getString(R.string.chat_photos_sent_success), Toast.LENGTH_SHORT).show();
                        } else {
                            Toasty.warning(this, getString(R.string.chat_photos_send_error), Toast.LENGTH_SHORT).show();
                        }
                    }
                }
            });

    private final ActivityResultLauncher<String> videoPickerLauncher =
            registerForActivityResult(new androidx.activity.result.contract.ActivityResultContracts.GetContent(), videoUri -> {
                if (videoUri != null) {
                    String savedPath = ImageUtils.saveVideoToInternalStorage(this, videoUri);
                    if (savedPath != null) {
                        sendVideoMessage(savedPath);
                    } else {
                        Toasty.error(this, getString(R.string.chat_video_save_error), Toasty.LENGTH_SHORT).show();
                    }
                }
            });

    private void launchImageCropper() {
        Intent intent = new Intent(Intent.ACTION_PICK);
        intent.setDataAndType(android.provider.MediaStore.Images.Media.EXTERNAL_CONTENT_URI, "image/*");
        directGalleryLauncher.launch(intent);
    }

    private void showMediaSelectionOptions() {
        String[] options = {getString(R.string.chat_media_option_photo), getString(R.string.chat_media_option_multiple_photos), getString(R.string.chat_media_option_video)};
        new AlertDialog.Builder(this)
                .setTitle(getString(R.string.send))
                .setItems(options, (dialog, which) -> {
                    if (which == 0) {
                        launchImageCropper();
                    } else if (which == 1) {
                        Intent intent = new Intent(Intent.ACTION_PICK);
                        intent.setDataAndType(android.provider.MediaStore.Images.Media.EXTERNAL_CONTENT_URI, "image/*");
                        intent.putExtra(Intent.EXTRA_ALLOW_MULTIPLE, true);
                        intent.putExtra(android.provider.DocumentsContract.EXTRA_INITIAL_URI, android.provider.MediaStore.Images.Media.EXTERNAL_CONTENT_URI);
                        multipleImagePickerLauncher.launch(intent);
                    } else if (which == 2) {
                        videoPickerLauncher.launch("video/*");
                    }
                })
                .show();
    }

    private void sendVideoMessage(String videoPath) {
        Integer replyId = null;
        String replyText = null;
        if (replyingToMessage != null && !replyingToMessage.isDeleted()) {
            replyId = replyingToMessage.getId();
            replyText = getFormattedReplyText(replyingToMessage);
        }
        boolean sent = messageRepository.sendVideoMessage(conversationId, sessionManager.getUserId(), videoPath, replyId, replyText);
        if (sent) {
            cancelQuoteReply();
            loadMessages();
        }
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

    /**
     * Point d'entrée de l'activité de chat : initialisation de la conversation,
     * lecture des données de l'intent, configuration de la barre d'outils et des écouteurs.
     */
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        //   androidx.activity.EdgeToEdge.enable(this);
        super.onCreate(savedInstanceState);
        //  getWindow().setFlags(android.view.WindowManager.LayoutParams.FLAG_SECURE, android.view.WindowManager.LayoutParams.FLAG_SECURE);
        setContentView(R.layout.activity_chat);

        td.teladoum.baobab.utils.WindowUtils.setupEdgeToEdge(this);

        WindowInsetsControllerCompat controller = WindowCompat.getInsetsController(getWindow(), getWindow().getDecorView());
        if (controller != null) {
            // true = icônes sombres (pour fond clair), false = icônes blanches (pour fond sombre)
            controller.setAppearanceLightStatusBars(true);
            controller.setAppearanceLightNavigationBars(true);
        }

        initViews();
        restoreDraftState(savedInstanceState);

        messageRepository = new MessageRepository(this);
        userRepository = new UserRepository(this);
        conversationRepository = new ConversationRepository(this);
        sessionManager = new SessionManager(this);

        td.teladoum.baobab.helpers.AnalyticsHelper.logScreenView(this, "ChatActivity");

        setupToolbar();
        setupRecyclerView();
        setupCharacterCounter();
        readIntentData();
        restoreDraft();
        setupZegoCalls();

        messageList = new ArrayList<>();

        adapter = new ChatAdapter(
                messageList,
                sessionManager.getUserId(),
                message -> showMessageOptionsDialog(message),
                message -> showChatReactionPopup(message),
                imagePath -> showImagePreviewDialog(imagePath),
                videoPath -> showVideoPreviewDialog(videoPath),
                (audioPath, waveformView) -> playAudioMessage(audioPath, waveformView)
        );

        adapter.setOnCallbackClickListener(msg -> {
            com.zegocloud.uikit.prebuilt.call.invite.widget.ZegoSendCallInvitationButton ibAudioCall = findViewById(R.id.ibAudioCall);
            com.zegocloud.uikit.prebuilt.call.invite.widget.ZegoSendCallInvitationButton ibVideoCall = findViewById(R.id.ibVideoCall);
            if (msg.isVideoCall()) {
                if (ibVideoCall != null) ibVideoCall.performClick();
            } else {
                if (ibAudioCall != null) ibAudioCall.performClick();
            }
        });

        rvMessages.setAdapter(adapter);
        if (adapter != null) {
            adapter.setReadReceiptsEnabled(isReadReceiptsEnabled());
            if (receiverProfileImage != null) {
                adapter.setReceiverProfileImage(receiverProfileImage);
            }
            if (receiverName != null) {
                adapter.setReceiverName(receiverName);
            }
            if (sessionManager != null) {
                adapter.setCurrentUserProfileImage(sessionManager.getProfileImage());
            }
            adapter.setOnQuoteClickListener(message -> {
                if (message.getReplyToMessageId() > 0) {
                    for (int i = 0; i < messageList.size(); i++) {
                        if (messageList.get(i).getId() == message.getReplyToMessageId()) {
                            rvMessages.smoothScrollToPosition(i);
                            break;
                        }
                    }
                }
            });
        }

        chatViewModel = new androidx.lifecycle.ViewModelProvider(this).get(td.teladoum.baobab.viewmodels.ChatViewModel.class);
        chatViewModel.init(this, conversationId, receiverId, sessionManager.getUserId());
        setupViewModelObservers();

        loadMessages();

        btnSend.setOnClickListener(v -> sendMessage());
        ibAttachImage.setOnClickListener(v -> launchImageCropper());
        if (ibCancelReply != null) {
            ibCancelReply.setOnClickListener(v -> cancelQuoteReply());
        }
    }



    private td.teladoum.baobab.viewmodels.ChatViewModel chatViewModel;

    /**
     * Observe les flux de données du chat (ViewModel) pour mettre à jour
     * la liste des messages et l'interface utilisateur en temps réel.
     */
    private void setupViewModelObservers() {
        if (chatViewModel == null) return;

        chatViewModel.getMessagesLiveData().observe(this, newMessages -> {
            if (newMessages == null) return;
            boolean wasAtBottom = isScrolledToBottom();
            // Garder la liste utilisee par le defilement et les actions synchronisee.
            if (messageList == null) messageList = new ArrayList<>();
            messageList.clear();
            messageList.addAll(newMessages);
            if (adapter != null) {
                adapter.updateMessages(new ArrayList<>(newMessages));
                if (!newMessages.isEmpty()) {
                    Message lastMsg = newMessages.get(newMessages.size() - 1);
                    if (lastMsg.getSenderId() != sessionManager.getUserId()) {
                        adapter.setHideSeenAvatar(true);
                    }
                }
            }
            restoreReplyDraft();
            if (wasAtBottom) {
                scrollToBottom();
            }
            synchronizeReplyState(newMessages);
        });

        // L'indicateur de saisie est pilote exclusivement par listenToTypingStatus().

        chatViewModel.getReceiverPresenceLiveData().observe(this, presence -> {
            if (presence != null) {
                updatePresenceUI(presence.isOnline, presence.lastSeen);
            }
        });
    }

    /**
     * Initialise et lie les vues graphiques de l'activité de chat
     * (champs de message, boutons d'envoi, avatar, indicateurs, etc.).
     */
    private void initViews() {
        toolbar = findViewById(R.id.toolbar);
        tvChatName = findViewById(R.id.tvChatName);
        tvUserStatus = findViewById(R.id.tvUserStatus);
        tvTypingIndicator = findViewById(R.id.tvTypingIndicator);
        imgChatAvatar = findViewById(R.id.imgChatAvatar);
        viewOnlineIndicator = findViewById(R.id.viewOnlineIndicator);

        View layoutChatHeaderInfo = findViewById(R.id.layoutChatHeaderInfo);
        if (layoutChatHeaderInfo != null) {
            layoutChatHeaderInfo.setOnClickListener(v -> openUserProfile());
        }
        if (imgChatAvatar != null) {
            imgChatAvatar.setOnClickListener(v -> openUserProfile());
        }

        rvMessages = findViewById(R.id.rvMessages);

        etMessage = findViewById(R.id.etMessage);
        if (etMessage != null) {
            etMessage.addTextChangedListener(new td.teladoum.baobab.utils.CapitalizeTextWatcher(etMessage));
        }
        ibAttachImage = findViewById(R.id.ibAttachImage);
        ibRecordAudio = findViewById(R.id.ibRecordAudio);
        btnSend = findViewById(R.id.btnSend);

        layoutReplyBanner = findViewById(R.id.layoutReplyBanner);
        tvReplyTextPreview = findViewById(R.id.tvReplyTextPreview);
        ibCancelReply = findViewById(R.id.ibCancelReply);

        layoutRecordingIndicator = findViewById(R.id.layoutRecordingIndicator);
        tvRecordingTimer = findViewById(R.id.tvRecordingTimer);
        waveformRecording = findViewById(R.id.waveformRecording);
        ImageButton ibCancelRecording = findViewById(R.id.ibCancelRecording);
        ImageButton ibSendRecording = findViewById(R.id.ibSendRecording);

        if (ibCancelRecording != null) {
            ibCancelRecording.setOnClickListener(v -> cancelAudioRecording());
        }
        if (ibSendRecording != null) {
            ibSendRecording.setOnClickListener(v -> {
                stopAndSendAudioMessage();
                stopPulsingAnimation();
            });
        }

        if (ibRecordAudio != null) {
            ibRecordAudio.setOnTouchListener((v, event) -> {
                switch (event.getAction()) {
                    case MotionEvent.ACTION_DOWN:
                        if (!isRecording) {
                            if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
                                requestPermissions(new String[]{Manifest.permission.RECORD_AUDIO}, 102);
                            } else {
                                startRecordingAudio();
                                startPulsingAnimation();
                            }
                        }
                        v.performClick();
                        return true;

                    case MotionEvent.ACTION_UP:
                    case MotionEvent.ACTION_CANCEL:
                        if (isRecording) {
                            stopAndSendAudioMessage();
                            stopPulsingAnimation();
                        }
                        return true;
                }
                return false;
            });
        }
    }

    private void openUserProfile() {
        if (receiverId != -1) {
            Intent intent = new Intent(ChatActivity.this, UserProfileActivity.class);
            intent.putExtra("user_id", receiverId);
            intent.putExtra("user_name", receiverName);
            intent.putExtra("user_profile_image", receiverProfileImage);
            startActivity(intent);
        } else {
            Toasty.info(this, getString(R.string.chat_user_profile_unavailable), Toasty.LENGTH_SHORT).show();
        }
    }

    private ImageButton ibRecordAudio;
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
                String timeStr = String.format(Locale.getDefault(), "%02d:%02d", mins, secs);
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

    /**
     * Démarre l'enregistrement d'un message vocal audio.
     */
    private void startRecordingAudio() {
        try {
            java.io.File dir = new java.io.File(getFilesDir(), "voice_messages");
            if (!dir.exists()) dir.mkdirs();
            currentAudioRecordingPath = new java.io.File(dir, "audio_" + System.currentTimeMillis() + ".3gp").getAbsolutePath();

            mediaRecorder = new android.media.MediaRecorder();
            mediaRecorder.setAudioSource(android.media.MediaRecorder.AudioSource.MIC);
            mediaRecorder.setOutputFormat(android.media.MediaRecorder.OutputFormat.THREE_GPP);
            mediaRecorder.setAudioEncoder(android.media.MediaRecorder.AudioEncoder.AMR_NB);
            mediaRecorder.setOutputFile(currentAudioRecordingPath);
            mediaRecorder.prepare();
            mediaRecorder.start();
            isRecording = true;
            updateActivityState(td.teladoum.baobab.utils.PresenceState.RECORDING);
            recordedAmplitudes.clear();
            waveformHandler.post(updateWaveformRunnable);

            if (layoutRecordingIndicator != null) layoutRecordingIndicator.setVisibility(View.VISIBLE);
            if (etMessage != null) etMessage.setVisibility(View.GONE);
            if (btnSend != null) btnSend.setVisibility(View.GONE);
            if (ibAttachImage != null) ibAttachImage.setVisibility(View.GONE);
            if (ibRecordAudio != null) ibRecordAudio.setVisibility(View.GONE);

            recordingStartTime = System.currentTimeMillis();
            waveformHandler.post(timerRunnable);

            if (ibRecordAudio != null)
                ibRecordAudio.setImageResource(android.R.drawable.ic_media_pause);
        } catch (Exception e) {
            e.printStackTrace();
            Toasty.error(this, getString(R.string.chat_mic_start_error), Toast.LENGTH_SHORT).show();
            isRecording = false;
        }
    }

    /**
     * Annule l'enregistrement en cours.
     */
    private void cancelAudioRecording() {
        if (!isRecording) return;
        try {
            waveformHandler.removeCallbacks(updateWaveformRunnable);
            waveformHandler.removeCallbacks(timerRunnable);
            mediaRecorder.stop();
            mediaRecorder.release();
            mediaRecorder = null;
            isRecording = false;
            updateActivityState(td.teladoum.baobab.utils.PresenceState.ONLINE);

            if (currentAudioRecordingPath != null) {
                new java.io.File(currentAudioRecordingPath).delete();
            }

            if (layoutRecordingIndicator != null) layoutRecordingIndicator.setVisibility(View.GONE);
            if (waveformRecording != null) waveformRecording.setWaveform(new ArrayList<>());
            if (etMessage != null) etMessage.setVisibility(View.VISIBLE);
            if (btnSend != null) btnSend.setVisibility(View.VISIBLE);
            if (ibAttachImage != null) ibAttachImage.setVisibility(View.VISIBLE);
            if (ibRecordAudio != null) {
                ibRecordAudio.setVisibility(View.VISIBLE);
                ibRecordAudio.setImageResource(android.R.drawable.ic_btn_speak_now);
            }
            stopPulsingAnimation();
        } catch (Exception e) {
            e.printStackTrace();
            isRecording = false;
        }
    }

    /**
     * Arrête l'enregistrement audio et envoie le message vocal dans le chat.
     */
    private void stopAndSendAudioMessage() {
        if (!isRecording) return;
        try {
            waveformHandler.removeCallbacks(updateWaveformRunnable);
            waveformHandler.removeCallbacks(timerRunnable);
            mediaRecorder.stop();
            mediaRecorder.release();
            mediaRecorder = null;
            isRecording = false;
            updateActivityState(td.teladoum.baobab.utils.PresenceState.ONLINE);

            if (layoutRecordingIndicator != null) layoutRecordingIndicator.setVisibility(View.GONE);
            if (waveformRecording != null) waveformRecording.setWaveform(new ArrayList<>());
            if (etMessage != null) etMessage.setVisibility(View.VISIBLE);
            if (btnSend != null) btnSend.setVisibility(View.VISIBLE);
            if (ibAttachImage != null) ibAttachImage.setVisibility(View.VISIBLE);
            if (ibRecordAudio != null) {
                ibRecordAudio.setVisibility(View.VISIBLE);
                ibRecordAudio.setImageResource(android.R.drawable.ic_btn_speak_now);
            }

            if (currentAudioRecordingPath != null) {
                Integer replyId = null;
                String replyText = null;
                if (replyingToMessage != null && !replyingToMessage.isDeleted()) {
                    replyId = replyingToMessage.getId();
                    replyText = getFormattedReplyText(replyingToMessage);
                }
                boolean sent = messageRepository.sendAudioMessage(conversationId, sessionManager.getUserId(), currentAudioRecordingPath, replyId, replyText, recordedAmplitudes);
                if (sent) {
                    cancelQuoteReply();
                    loadMessages();
                    Toasty.success(this, getString(R.string.chat_voice_sent_success), Toast.LENGTH_SHORT).show();
                }
            }
        } catch (Exception e) {
            e.printStackTrace();
            isRecording = false;
            if (layoutRecordingIndicator != null) layoutRecordingIndicator.setVisibility(View.GONE);
            if (waveformRecording != null) waveformRecording.setWaveform(new ArrayList<>());
            if (etMessage != null) etMessage.setVisibility(View.VISIBLE);
            if (btnSend != null) btnSend.setVisibility(View.VISIBLE);
            if (ibAttachImage != null) ibAttachImage.setVisibility(View.VISIBLE);
            if (ibRecordAudio != null) {
                ibRecordAudio.setVisibility(View.VISIBLE);
                ibRecordAudio.setImageResource(android.R.drawable.ic_btn_speak_now);
            }
            Toasty.error(this, getString(R.string.chat_audio_recording_error), Toast.LENGTH_SHORT).show();
        }
    }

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

    private void playAudioMessage(String audioPath, td.teladoum.baobab.views.WaveformView waveformView) {
        if (audioPath == null || audioPath.trim().isEmpty()) return;
        try {
            if (activePlayer != null && currentlyPlayingPath != null && currentlyPlayingPath.equals(audioPath)) {
                if (activePlayer.isPlaying()) {
                    activePlayer.pause();
                    if (waveformView != null) waveformView.stopProgressTracking();
                    return;
                } else {
                    activePlayer.start();
                    if (waveformView != null) waveformView.attachPlayer(activePlayer);
                    return;
                }
            }

            releaseActivePlayer();

            android.media.MediaPlayer player = new android.media.MediaPlayer();
            player.setDataSource(audioPath);
            player.setOnErrorListener((mp, what, extra) -> {
                releaseActivePlayer();
                Toasty.error(ChatActivity.this, getString(R.string.chat_audio_play_error), Toast.LENGTH_SHORT).show();
                return true;
            });
            player.prepare();
            player.start();
            activePlayer = player;
            currentlyPlayingPath = audioPath;

            if (waveformView != null) {
                waveformView.attachPlayer(player);
            }

            player.setOnCompletionListener(mp -> {
                mp.release();
                if (activePlayer == mp) {
                    activePlayer = null;
                    currentlyPlayingPath = null;
                }
                if (waveformView != null) {
                    waveformView.stopProgressTracking();
                }
            });
        } catch (Exception e) {
            e.printStackTrace();
            releaseActivePlayer();
            Toasty.error(this, getString(R.string.chat_audio_play_error), Toast.LENGTH_SHORT).show();
        }
    }

    /**
     * Lit un message vocal audio reçu ou envoyé.
     */
    private void playAudioMessage(String audioPath) {
        if (audioPath == null || audioPath.trim().isEmpty()) return;
        try {
            if (activePlayer != null && currentlyPlayingPath != null && currentlyPlayingPath.equals(audioPath)) {
                if (activePlayer.isPlaying()) {
                    activePlayer.pause();
                    Toasty.info(this, getString(R.string.chat_audio_paused), Toast.LENGTH_SHORT).show();
                    return;
                } else {
                    activePlayer.start();
                    Toasty.info(this, getString(R.string.chat_audio_resumed), Toast.LENGTH_SHORT).show();
                    return;
                }
            }

            releaseActivePlayer();

            android.media.MediaPlayer player = new android.media.MediaPlayer();
            player.setDataSource(audioPath);
            player.setOnErrorListener((mp, what, extra) -> {
                releaseActivePlayer();
                Toasty.error(ChatActivity.this, getString(R.string.chat_audio_play_error), Toast.LENGTH_SHORT).show();
                return true;
            });
            player.prepare();
            player.start();
            activePlayer = player;
            currentlyPlayingPath = audioPath;
            Toasty.info(this, getString(R.string.chat_audio_playing), Toast.LENGTH_SHORT).show();
            player.setOnCompletionListener(mp -> {
                mp.release();
                if (activePlayer == mp) {
                    activePlayer = null;
                    currentlyPlayingPath = null;
                }
            });
        } catch (Exception e) {
            e.printStackTrace();
            releaseActivePlayer();
            Toasty.error(this, getString(R.string.chat_audio_play_error), Toast.LENGTH_SHORT).show();
        }
    }

    /**
     * Lit les données transmises via l'Intent (ID du destinataire, nom, avatar).
     */
    private void readIntentData() {
        conversationId = getIntent().getIntExtra("conversation_id", -1);
        receiverId = getIntent().getIntExtra("receiver_id", -1);
        receiverName = getIntent().getStringExtra("receiver_name");
        receiverProfileImage = getIntent().getStringExtra("receiver_profile_image");

        int currentUserId = sessionManager.getUserId();
        if (receiverId == currentUserId) {
            receiverId = -1;
        }

        if (conversationId == -1 && receiverId != -1) {
            conversationId = conversationRepository.createConversationIfNotExists(currentUserId, receiverId);
        } else if (receiverId == -1 && conversationId != -1) {
            receiverId = conversationRepository.getOtherUserId(conversationId, currentUserId);
        }

        if (receiverId == currentUserId && conversationId != -1) {
            receiverId = conversationRepository.getOtherUserId(conversationId, currentUserId);
        }

        if (receiverId > 0 && receiverId != currentUserId) {
            // Verifie que la conversation est indexee pour les deux utilisateurs.
            // L'ID recu peut provenir d'un ancien cache uniquement local.
            int sharedConversationId = conversationRepository.createConversationIfNotExists(
                    currentUserId, receiverId);
            if (sharedConversationId > 0) conversationId = sharedConversationId;
        }
        if (receiverId != -1 && receiverId != currentUserId) {
            User user = userRepository.getUserById(receiverId);
            if (user != null) {
                receiverName = user.getName();
                receiverProfileImage = user.getProfileImage();
            }
        }

        if (receiverName != null && !receiverName.isEmpty()) {
            tvChatName.setText(receiverName);
        } else {
            tvChatName.setText(R.string.chat_title);
        }

        ImageUtils.loadProfileImage(this, receiverProfileImage, imgChatAvatar);
        loadUserPresence();
        listenToTypingStatus();
        listenToActivityStatus();

        setupZegoCalls();
    }

    /**
     * Configure les appels audio et vidéo via le SDK ZegoCloud.
     */
    private void setupZegoCalls() {
        if (receiverId == -1) return;
        try {
            long appID = 384411590L;
            String appSign = "340379f0d83fde2c97552b9fa9cc9f786d1620b53820af62badc99055fd71c67";
            String currentUserIdStr = String.valueOf(sessionManager.getUserId());
            String currentUserName = sessionManager.getName() != null && !sessionManager.getName().isEmpty() ? sessionManager.getName() : "User " + currentUserIdStr;
            com.zegocloud.uikit.prebuilt.call.ZegoUIKitPrebuiltCallService.init(
                    getApplication(), appID, appSign, currentUserIdStr, currentUserName,
                    new com.zegocloud.uikit.prebuilt.call.invite.ZegoUIKitPrebuiltCallInvitationConfig()
            );
            if (com.zegocloud.uikit.ZegoUIKit.getLocalUser() != null) {
                com.zegocloud.uikit.ZegoUIKit.getLocalUser().avatar = sessionManager.getProfileImage();
            }
        } catch (Exception ignored) {}

        String callID = "call_" + Math.min(sessionManager.getUserId(), receiverId) + "_" + Math.max(sessionManager.getUserId(), receiverId);
        com.zegocloud.uikit.service.defines.ZegoUIKitUser invitee = new com.zegocloud.uikit.service.defines.ZegoUIKitUser(
                String.valueOf(receiverId),
                receiverName != null ? receiverName : getString(R.string.chat_default_correspondent)
        );
        invitee.avatar = receiverProfileImage;
        List<com.zegocloud.uikit.service.defines.ZegoUIKitUser> invitees = Collections.singletonList(invitee);

        com.zegocloud.uikit.prebuilt.call.invite.widget.ZegoSendCallInvitationButton ibAudioCall = findViewById(R.id.ibAudioCall);
        com.zegocloud.uikit.prebuilt.call.invite.widget.ZegoSendCallInvitationButton ibVideoCall = findViewById(R.id.ibVideoCall);

        if (ibAudioCall != null) {
            ibAudioCall.setIsVideoCall(false);
            ibAudioCall.setResourceID("zego_uikit_call");
            ibAudioCall.setInvitees(invitees);
            for (android.graphics.drawable.Drawable d : ibAudioCall.getCompoundDrawables()) {
                if (d != null) {
                    androidx.core.graphics.drawable.DrawableCompat.setTint(d, Color.WHITE);
                }
            }
            ibAudioCall.setOnClickListener(v -> {
                td.teladoum.baobab.repositories.CallLogRepository callLogRepo = new td.teladoum.baobab.repositories.CallLogRepository(this);
                callLogRepo.logCall(sessionManager.getUserId(), receiverId, receiverName, receiverProfileImage, false);
            });
        }
        if (ibVideoCall != null) {
            ibVideoCall.setIsVideoCall(true);
            ibVideoCall.setResourceID("zego_uikit_call");
            ibVideoCall.setInvitees(invitees);
            for (android.graphics.drawable.Drawable d : ibVideoCall.getCompoundDrawables()) {
                if (d != null) {
                    androidx.core.graphics.drawable.DrawableCompat.setTint(d, Color.WHITE);
                }
            }
            ibVideoCall.setOnClickListener(v -> {
                td.teladoum.baobab.repositories.CallLogRepository callLogRepo = new td.teladoum.baobab.repositories.CallLogRepository(this);
                callLogRepo.logCall(sessionManager.getUserId(), receiverId, receiverName, receiverProfileImage, true);
            });
        }
    }

    private final Handler typingHandler = new Handler(Looper.getMainLooper());
    private final Runnable typingTimeout = () -> updateMyActivityStatus("online");
    private ValueEventListener receiverPresenceListener;

    /**
     * Charge et écoute le statut de présence en ligne du destinataire.
     */
    private void loadUserPresence() {
        if (receiverId == -1 && conversationId != -1) {
            receiverId = conversationRepository.getOtherUserId(conversationId, sessionManager.getUserId());
        }
        if (receiverId == -1) {
            if (viewOnlineIndicator != null) viewOnlineIndicator.setVisibility(View.GONE);
            if (tvUserStatus != null) tvUserStatus.setVisibility(View.GONE);
            return;
        }

        if (receiverPresenceListener == null) {
            receiverPresenceListener = userRepository.listenToUserPresence(receiverId, (isOnline, lastSeen) -> {
                runOnUiThread(() -> updatePresenceUI(isOnline, lastSeen));
            });
        }

        User user = userRepository.getUserById(receiverId);
        if (user != null) {
            updatePresenceUI(user.isOnline(), user.getLastSeen());
        }
    }

    private void updatePresenceUI(boolean isOnline, String lastSeen) {
        lastKnownIsOnline = isOnline;
        lastKnownLastSeen = lastSeen;

        if (isReceiverTyping) {
            if (viewOnlineIndicator != null) viewOnlineIndicator.setVisibility(View.GONE);
            if (tvUserStatus != null) tvUserStatus.setVisibility(View.GONE);
            return;
        }

        if (isOnline) {
            if (viewOnlineIndicator != null) viewOnlineIndicator.setVisibility(View.VISIBLE);
            if (tvUserStatus != null) {
                tvUserStatus.setText(R.string.status_online);
                tvUserStatus.setVisibility(View.VISIBLE);
            }
        } else {
            if (viewOnlineIndicator != null) viewOnlineIndicator.setVisibility(View.GONE);
            String formattedTime = formatLastSeenTime(lastSeen);
            if (formattedTime != null && !formattedTime.isEmpty() && tvUserStatus != null) {
                tvUserStatus.setText(formattedTime);
                tvUserStatus.setVisibility(View.VISIBLE);
            } else if (tvUserStatus != null) {
                tvUserStatus.setVisibility(View.GONE);
            }
        }
    }

    private com.google.firebase.database.DatabaseReference activityRef;
    private ValueEventListener activityListener;

    /**
     * Écoute l'indicateur d'activité en temps réel de l'interlocuteur (écriture, enregistrement vocal, envoi de photo...).
     */
    private void listenToTypingStatus() {
        if (conversationId != -1 && receiverId != -1) {
            activityRef = FirebaseDatabase.getInstance().getReference("conversations")
                    .child(String.valueOf(conversationId))
                    .child("activity")
                    .child(String.valueOf(receiverId));
            activityListener = new ValueEventListener() {
                @Override
                public void onDataChange(@NonNull DataSnapshot snapshot) {
                    Object raw = snapshot.getValue();
                    String activity = raw instanceof String ? (String) raw
                            : Boolean.TRUE.equals(raw) ? "typing" : "online";
                    if (activity.trim().isEmpty()) activity = "online";

                    boolean showActivity = !activity.equals("offline") && !activity.equals("online") && !activity.isEmpty();
                    isReceiverTyping = showActivity;

                    if (tvTypingIndicator != null) {
                        tvTypingIndicator.setVisibility(showActivity ? View.VISIBLE : View.GONE);
                        String text = "En train d'écrire...";
                        if (activity.equals("recording")) {
                            text = "🎤 Enregistre un message vocal...";
                        } else if (activity.equals("uploading")) {
                            text = "📷 Choisit une photo...";
                        } else if (activity.equals("typing")) {
                            text = "✍️ En train d'écrire...";
                        }
                        tvTypingIndicator.setText(text);
                    }
                    if (showActivity) {
                        if (viewOnlineIndicator != null) viewOnlineIndicator.setVisibility(View.GONE);
                        if (tvUserStatus != null) tvUserStatus.setVisibility(View.GONE);
                        startTypingAnimation();
                    } else {
                        updatePresenceUI(lastKnownIsOnline, lastKnownLastSeen);
                        stopTypingAnimation();
                    }
                }

                @Override
                public void onCancelled(@NonNull DatabaseError error) {
                    Log.e("ChatActivity", "Lecture indicateur de saisie refusee", error.toException());
                }
            };
            activityRef.addValueEventListener(activityListener);
        }
    }

    private void updateMyActivityStatus(String status) {
        if (conversationId != -1 && sessionManager != null) {
            FirebaseDatabase.getInstance().getReference("conversations")
                    .child(String.valueOf(conversationId))
                    .child("activity")
                    .child(String.valueOf(sessionManager.getUserId()))
                    .setValue(status);
        }
    }

    private AnimatorSet typingAnimatorSet;

    /**
     * Démarre l'animation visuelle de l'indicateur de saisie.
     */
    private void startTypingAnimation() {
        View layoutTyping = findViewById(R.id.layoutTypingIndicator);
        if (layoutTyping != null) {
            layoutTyping.setVisibility(View.VISIBLE);
            ImageView imgTypingAvatar = findViewById(R.id.imgTypingAvatar);
            if (imgTypingAvatar != null && receiverProfileImage != null) {
                ImageUtils.loadProfileImage(this, receiverProfileImage, imgTypingAvatar);
            }
        }

        View dot1 = findViewById(R.id.dot1);
        View dot2 = findViewById(R.id.dot2);
        View dot3 = findViewById(R.id.dot3);

        if (dot1 == null || dot2 == null || dot3 == null) return;

        if (typingAnimatorSet != null && typingAnimatorSet.isRunning()) {
            return;
        }

        ObjectAnimator anim1 = ObjectAnimator.ofFloat(dot1, "translationY", 0f, -8f, 0f);
        anim1.setDuration(600);
        anim1.setRepeatCount(ValueAnimator.INFINITE);
        anim1.setInterpolator(new AccelerateDecelerateInterpolator());

        ObjectAnimator anim2 = ObjectAnimator.ofFloat(dot2, "translationY", 0f, -8f, 0f);
        anim2.setDuration(600);
        anim2.setStartDelay(150);
        anim2.setRepeatCount(ValueAnimator.INFINITE);
        anim2.setInterpolator(new AccelerateDecelerateInterpolator());

        ObjectAnimator anim3 = ObjectAnimator.ofFloat(dot3, "translationY", 0f, -8f, 0f);
        anim3.setDuration(600);
        anim3.setStartDelay(300);
        anim3.setRepeatCount(ValueAnimator.INFINITE);
        anim3.setInterpolator(new AccelerateDecelerateInterpolator());

        typingAnimatorSet = new AnimatorSet();
        typingAnimatorSet.playTogether(anim1, anim2, anim3);
        typingAnimatorSet.start();

        if (rvMessages != null && messageList != null && !messageList.isEmpty()) {
            rvMessages.smoothScrollToPosition(messageList.size() - 1);
        }
    }

    private void stopTypingAnimation() {
        View layoutTyping = findViewById(R.id.layoutTypingIndicator);
        if (layoutTyping != null) {
            layoutTyping.setVisibility(View.GONE);
        }
        if (typingAnimatorSet != null) {
            typingAnimatorSet.cancel();
            typingAnimatorSet = null;
        }
    }

    private String formatLastSeenTime(String lastSeenStr) {
        if (lastSeenStr == null || lastSeenStr.trim().isEmpty()) {
            return null;
        }

        SimpleDateFormat sdf = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.getDefault());
        try {
            Date date = sdf.parse(lastSeenStr);
            if (date == null) return null;

            long diffMs = System.currentTimeMillis() - date.getTime();
            if (diffMs < 0) diffMs = 0;

            long diffMinutes = diffMs / (60 * 1000);
            long diffHours = diffMinutes / 60;
            long diffDays = diffHours / 24;

            if (diffMinutes < 1) {
                return getString(R.string.chat_presence_just_now);
            } else if (diffMinutes < 60) {
                return getString(R.string.chat_presence_minutes_ago, diffMinutes);
            } else if (diffHours < 24) {
                return getString(R.string.chat_presence_hours_ago, diffHours);
            } else if (diffDays < 7) {
                return getString(R.string.chat_presence_days_ago, diffDays);
            } else {
                SimpleDateFormat dateFmt = new SimpleDateFormat("dd/MM/yyyy", Locale.getDefault());
                return getString(R.string.chat_presence_date, dateFmt.format(date));
            }
        } catch (Exception e) {
            return null;
        }
    }

    private void setupToolbar() {
        setSupportActionBar(toolbar);
        if (getSupportActionBar() != null) {
            getSupportActionBar().setDisplayHomeAsUpEnabled(true);
            getSupportActionBar().setDisplayShowTitleEnabled(false);
        }
    }

    private boolean isLoadingOlderMessages = false;

    /**
     * Configure le RecyclerView principal pour l'affichage des messages
     * de la conversation avec défilement automatique.
     */
    private void setupRecyclerView() {
        LinearLayoutManager layoutManager = new LinearLayoutManager(this);
        layoutManager.setStackFromEnd(true);
        rvMessages.setLayoutManager(layoutManager);
        rvMessages.setHasFixedSize(true);

        rvMessages.addOnScrollListener(new RecyclerView.OnScrollListener() {
            @Override
            public void onScrolled(@NonNull RecyclerView recyclerView, int dx, int dy) {
                super.onScrolled(recyclerView, dx, dy);
                if (dy < 0) {
                    int firstVisibleItem = layoutManager.findFirstCompletelyVisibleItemPosition();
                    if (firstVisibleItem == 0 && !isLoadingOlderMessages && chatViewModel != null) {
                        isLoadingOlderMessages = true;
                        chatViewModel.loadMessagesPage(conversationId, sessionManager.getUserId());
                        rvMessages.postDelayed(() -> isLoadingOlderMessages = false, 1000);
                    }
                }
            }
        });
    }

    /**
     * Configure le compteur de caractères pour le message saisi.
     */
    private void setupCharacterCounter() {
        etMessage.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {
                if (conversationId <= 0 || sessionManager == null) return;
                typingHandler.removeCallbacks(typingTimeout);
                // Ecriture sur le MEME noeud que celui ecoute par l'autre utilisateur.
                updateMyActivityStatus(s.length() > 0 ? "typing" : "online");
                if (s.length() > 0) typingHandler.postDelayed(typingTimeout, 2500);
            }
            @Override public void afterTextChanged(Editable s) {}
        });
    }

    /**
     * Envoie un message texte simple dans la conversation active via le ViewModel.
     */
    private void sendMessage() {
        String text = etMessage.getText().toString().trim();
        if (text.isEmpty()) {
            Toast.makeText(this, getString(R.string.toast_enter_message), Toast.LENGTH_SHORT).show();
            return;
        }

        Integer replyId = null;
        String replyText = null;
        if (replyingToMessage != null && !replyingToMessage.isDeleted()) {
            replyId = replyingToMessage.getId();
            replyText = getFormattedReplyText(replyingToMessage);
        }

        td.teladoum.baobab.helpers.AnalyticsHelper.logChatUse(this, conversationId);
        if (!MessageRepository.isNetworkAvailable(this)) {
            Toasty.warning(this, getString(R.string.offline_message_saved_toast), Toasty.LENGTH_SHORT).show();
        }

        if (chatViewModel != null) {
            chatViewModel.sendTextMessage(conversationId, sessionManager.getUserId(), text, replyId, replyText);
        } else {
            messageRepository.sendMessage(conversationId, sessionManager.getUserId(), text, null, replyId, replyText);
        }

        etMessage.setText("");
        typingHandler.removeCallbacks(typingTimeout);
        updateMyActivityStatus("online");
        cancelQuoteReply();
        hideKeyboard();
        loadMessages();
    }

    /**
     * Envoie un message image dans la conversation via le ViewModel.
     */
    private void sendImageMessage(Uri imageUri) {
        String captionText = etMessage.getText().toString().trim();
        Integer replyId = null;
        String replyText = null;
        if (replyingToMessage != null && !replyingToMessage.isDeleted()) {
            replyId = replyingToMessage.getId();
            replyText = getFormattedReplyText(replyingToMessage);
        }

        if (chatViewModel != null) {
            chatViewModel.sendMediaMessage(conversationId, sessionManager.getUserId(), imageUri, captionText, false, replyId, replyText);
        } else {
            String base64Image = ImageUtils.uriToBase64(this, imageUri);
            String savedPath = base64Image != null && !base64Image.trim().isEmpty() ? base64Image : ImageUtils.saveImageToInternalStorage(this, imageUri);
            messageRepository.sendMessage(conversationId, sessionManager.getUserId(), captionText, savedPath, replyId, replyText);
        }

        etMessage.setText("");
        typingHandler.removeCallbacks(typingTimeout);
        updateMyActivityStatus("online");
        cancelQuoteReply();
        hideKeyboard();
        loadMessages();
    }

    private void updatePinnedMessageBanner(Message msg) {
        pinnedMessage = msg;
        if (layoutPinnedMessage == null) {
            layoutPinnedMessage = findViewById(R.id.layoutPinnedMessage);
            tvPinnedMessageText = findViewById(R.id.tvPinnedMessageText);
            ibUnpinMessage = findViewById(R.id.ibUnpinMessage);
            if (ibUnpinMessage != null) {
                ibUnpinMessage.setOnClickListener(v -> {
                    if (pinnedMessage != null) {
                        pinnedMessage.setPinned(false);
                    }
                    pinnedMessage = null;
                    if (layoutPinnedMessage != null) {
                        layoutPinnedMessage.setVisibility(View.GONE);
                    }
                    Toasty.info(this, getString(R.string.chat_message_unpinned), Toast.LENGTH_SHORT).show();
                });
            }
        }

        if (layoutPinnedMessage != null) {
            layoutPinnedMessage.setOnClickListener(v -> {
                if (pinnedMessage != null) {
                    int index = messageList.indexOf(pinnedMessage);
                    if (index != -1) {
                        rvMessages.smoothScrollToPosition(index);
                        Toasty.info(this, getString(R.string.chat_jump_to_pinned), Toast.LENGTH_SHORT).show();
                    } else {
                        Toasty.info(this, getString(R.string.chat_pinned_not_found), Toast.LENGTH_SHORT).show();
                    }
                }
            });
            if (msg != null && msg.isPinned() && !msg.isDeleted()) {
                layoutPinnedMessage.setVisibility(View.VISIBLE);
                if (tvPinnedMessageText != null) {
                    tvPinnedMessageText.setText(msg.getMessage() != null ? msg.getMessage() : getString(R.string.chat_media_attachment_placeholder));
                }
            } else {
                layoutPinnedMessage.setVisibility(View.GONE);
            }
        }
    }

    /**
     * Affiche les options d'interaction pour un message (répondre, épingler, supprimer, modifier, copier).
     */
    private void showMessageOptionsDialog(Message message) {
        View dialogView = LayoutInflater.from(this).inflate(R.layout.dialog_messenger_message_options, null);
        AlertDialog dialog = new AlertDialog.Builder(this)
                .setView(dialogView)
                .create();

        if (dialog.getWindow() != null) {
            dialog.getWindow().setBackgroundDrawable(new android.graphics.drawable.ColorDrawable(Color.TRANSPARENT));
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
                    applyChatReaction(message, emoji);
                    dialog.dismiss();
                });
                container.addView(tv);
            }
        }

        // Actions d'interaction (Répondre/Citer, Copier, Traduire, etc.)
        dialogView.findViewById(R.id.actionReply).setOnClickListener(v -> {
            setupQuoteReply(message);
            dialog.dismiss();
        });

        dialogView.findViewById(R.id.actionCopy).setOnClickListener(v -> {
            android.content.ClipboardManager clipboard = (android.content.ClipboardManager) getSystemService(CLIPBOARD_SERVICE);
            android.content.ClipData clip = android.content.ClipData.newPlainText(getString(R.string.chat_clipboard_message_label), message.getMessage());
            if (clipboard != null) clipboard.setPrimaryClip(clip);
            Toasty.success(this, getString(R.string.chat_message_copied), Toast.LENGTH_SHORT).show();
            dialog.dismiss();
        });

        dialogView.findViewById(R.id.actionTranslate).setOnClickListener(v -> {
            GeminiHelper.showTranslateDialog(this, message.getMessage());
            dialog.dismiss();
        });

        TextView actionPin = dialogView.findViewById(R.id.actionPin);
        if (actionPin != null) {
            actionPin.setText(message.isPinned() ? getString(R.string.chat_action_unpin_message) : getString(R.string.chat_action_pin_message));
            actionPin.setOnClickListener(v -> {
                boolean newPinned = !message.isPinned();
                message.setPinned(newPinned);
                updatePinnedMessageBanner(newPinned ? message : null);
                Toasty.success(this, newPinned ? getString(R.string.chat_message_pinned) : getString(R.string.chat_message_unpinned), Toast.LENGTH_SHORT).show();
                dialog.dismiss();
            });
        }

        View layoutOwnerActions = dialogView.findViewById(R.id.layoutOwnerActions);
        if (message.getSenderId() == sessionManager.getUserId()) {
            if (layoutOwnerActions != null) layoutOwnerActions.setVisibility(View.VISIBLE);

            View actionEdit = dialogView.findViewById(R.id.actionEdit);
            if (actionEdit != null) {
                if (TimeUtils.isWithinHours(message.getCreatedAt(), 1)) {
                    actionEdit.setVisibility(View.VISIBLE);
                    actionEdit.setOnClickListener(v -> {
                        showEditMessageDialog(message);
                        dialog.dismiss();
                    });
                } else {
                    actionEdit.setVisibility(View.GONE);
                }
            }

            View actionDelete = dialogView.findViewById(R.id.actionDelete);
            if (actionDelete != null) {
                actionDelete.setOnClickListener(v -> {
                    deleteMessageAction(message);
                    dialog.dismiss();
                });
            }
        } else {
            if (layoutOwnerActions != null) layoutOwnerActions.setVisibility(View.GONE);
        }

        dialog.show();
    }

    /**
     * Affiche le popup de sélection des réactions émojis pour un message.
     */
    private void showChatReactionPopup(Message message) {
        View dialogView = LayoutInflater.from(this).inflate(R.layout.dialog_reaction_picker, null);
        AlertDialog dialog = new AlertDialog.Builder(this)
                .setView(dialogView)
                .create();

        if (dialog.getWindow() != null) {
            dialog.getWindow().setBackgroundDrawable(new android.graphics.drawable.ColorDrawable(Color.TRANSPARENT));
        }

        LinearLayout container = dialogView.findViewById(R.id.layoutReactionsContainer);
        if (container != null) {
            String[] emojis = new String[]{ "👍", "❤️", "🥰", "😄", "😮", "😢", "😡" };
            for (String emoji : emojis) {
                TextView tv = new TextView(this);
                int size = (int) (44 * getResources().getDisplayMetrics().density);
                tv.setLayoutParams(new LinearLayout.LayoutParams(size, size));
                tv.setGravity(android.view.Gravity.CENTER);
                tv.setText(emoji);
                tv.setTextSize(24f);
                android.util.TypedValue outValue = new android.util.TypedValue();
                getTheme().resolveAttribute(android.R.attr.selectableItemBackgroundBorderless, outValue, true);
                tv.setBackgroundResource(outValue.resourceId);
                tv.setOnClickListener(v -> {
                    applyChatReaction(message, emoji);
                    dialog.dismiss();
                });
                container.addView(tv);
            }
        }

        dialog.show();
    }

    private void applyChatReaction(Message message, String emoji) {
        String newReaction = emoji.equals(message.getReaction()) ? null : emoji;
        message.setReaction(newReaction);
        messageRepository.setMessageReaction(message.getId(), sessionManager.getUserId(), newReaction);
        if (adapter != null) {
            adapter.notifyDataSetChanged();
        }
        loadMessages();
    }

    private void deleteMessageAction(Message message) {
        boolean isMyMessage = (message.getSenderId() == sessionManager.getUserId());
        if (isMyMessage) {
            String[] options = new String[] {
                    getString(R.string.chat_delete_for_me),
                    getString(R.string.chat_delete_for_everyone)
            };
            new AlertDialog.Builder(this)
                    .setTitle(getString(R.string.delete))
                    .setItems(options, (dialog, which) -> {
                        boolean deleted = false;
                        if (which == 0) {
                            deleted = messageRepository.deleteMessageForMe(conversationId, message.getId());
                        } else if (which == 1) {
                            deleted = messageRepository.deleteMessageForEveryone(message.getId());
                        }
                        if (deleted) {
                            Toasty.success(ChatActivity.this, getString(R.string.chat_message_deleted), Toast.LENGTH_SHORT).show();
                            loadMessages();
                        } else {
                            Toasty.error(ChatActivity.this, getString(R.string.chat_delete_time_limit_exceeded), Toast.LENGTH_LONG).show();
                        }
                    })
                    .show();
        } else {
            new AlertDialog.Builder(this)
                    .setTitle(getString(R.string.delete))
                    .setMessage(getString(R.string.chat_delete_for_me_confirm))
                    .setPositiveButton(getString(R.string.chat_delete_for_me), (dialog, which) -> {
                        boolean deleted = messageRepository.deleteMessageForMe(conversationId, message.getId());
                        if (deleted) {
                            Toasty.success(ChatActivity.this, getString(R.string.chat_message_deleted), Toast.LENGTH_SHORT).show();
                            loadMessages();
                        } else {
                            Toasty.error(ChatActivity.this, getString(R.string.chat_delete_time_limit_exceeded), Toast.LENGTH_LONG).show();
                        }
                    })
                    .setNegativeButton(getString(R.string.cancel), null)
                    .show();
        }
    }

    private void showEditMessageDialog(Message message) {
        EditText input = new EditText(this);
        input.setText(message.getMessage());
        input.setSelection(input.getText().length());

        new AlertDialog.Builder(this)
                .setTitle(getString(R.string.chat_dialog_edit_title))
                .setView(input)
                .setPositiveButton(getString(R.string.btn_save), (dialog, which) -> {
                    String newText = input.getText().toString().trim();
                    if (!newText.isEmpty()) {
                        boolean updated = messageRepository.updateMessage(message.getId(), newText);
                        if (updated) {
                            Toasty.success(this, getString(R.string.chat_message_edited), Toast.LENGTH_SHORT).show();
                            loadMessages();
                        } else {
                            Toasty.error(this, getString(R.string.chat_edit_error), Toast.LENGTH_SHORT).show();
                        }
                    }
                })
                .setNegativeButton(getString(R.string.cancel), null)
                .show();
    }

    private String getFormattedReplyText(Message message) {
        if (message == null) {
            return getString(R.string.chat_reply_deleted);
        }
        if (message.isDeleted()) {
            return getString(R.string.chat_reply_deleted);
        }
        String author;
        if (message.getSenderId() == sessionManager.getUserId()) {
            author = getString(R.string.chat_author_you);
        } else {
            User sender = userRepository != null ? userRepository.getUserById(message.getSenderId()) : null;
            if (sender != null && sender.getName() != null && !sender.getName().isEmpty()) {
                author = sender.getName();
            } else if (receiverName != null && !receiverName.isEmpty()) {
                author = receiverName;
            } else {
                author = getString(R.string.chat_author_user);
            }
        }
        String snippet = (message.getMessage() != null && !message.getMessage().isEmpty())
                ? message.getMessage()
                : (message.getImagePath() != null ? getString(R.string.chat_media_photo) : (message.getVideoPath() != null ? getString(R.string.chat_media_video) : getString(R.string.chat_clipboard_message_label)));
        return author + " : " + snippet;
    }

    private void setupQuoteReply(Message message) {
        replyingToMessage = message;
        savedReplyId = message != null ? message.getId() : null;
        if (layoutReplyBanner != null && tvReplyTextPreview != null) {
            layoutReplyBanner.setVisibility(View.VISIBLE);
            tvReplyTextPreview.setText(getString(R.string.reply_to_format, getFormattedReplyText(message)));
        }
        saveReplyDraft();
    }

    private void cancelQuoteReply() {
        replyingToMessage = null;
        savedReplyId = null;
        if (layoutReplyBanner != null) {
            layoutReplyBanner.setVisibility(View.GONE);
        }
        saveReplyDraft();
    }

    @Override
    protected void onSaveInstanceState(@NonNull Bundle outState) {
        super.onSaveInstanceState(outState);
        if (etMessage != null) {
            outState.putString(KEY_DRAFT, etMessage.getText().toString());
        }
        if (conversationId > 0) {
            outState.putInt("conversation_id", conversationId);
            outState.putInt("receiver_id", receiverId);
            outState.putString("receiver_name", receiverName);
        }
        Integer rId = getActiveReplyId();
        if (rId != null) {
            outState.putInt(KEY_REPLY_ID, rId);
        }
        String rText = getActiveReplyText();
        if (rText != null) {
            outState.putString(KEY_REPLY_TEXT, rText);
        }
    }

    private void restoreDraftState(Bundle savedInstanceState) {
        if (savedInstanceState == null) {
            return;
        }

        String draft = savedInstanceState.getString(KEY_DRAFT, "");
        if (etMessage != null) {
            etMessage.setText(draft);
            etMessage.setSelection(draft.length());
        }

        int replyId = savedInstanceState.getInt(KEY_REPLY_ID, -1);
        if (replyId != -1) {
            savedReplyId = replyId;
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
        if (conversationId <= 0 || etMessage == null) {
            return;
        }
        getSharedPreferences(PREF_CHAT_DRAFTS, MODE_PRIVATE)
                .edit()
                .putString(KEY_DRAFT_PREFIX + conversationId, etMessage.getText().toString())
                .apply();
        saveReplyDraft();
    }

    private void saveReplyDraft() {
        if (conversationId <= 0) {
            return;
        }
        SharedPreferences prefs = getSharedPreferences(PREF_CHAT_DRAFTS, MODE_PRIVATE);
        SharedPreferences.Editor editor = prefs.edit();

        Integer rId = getActiveReplyId();
        String rText = getActiveReplyText();

        if (rId != null && rText != null) {
            editor.putInt(KEY_REPLY_ID_PREFIX + conversationId, rId);
            editor.putString(KEY_REPLY_TEXT_PREFIX + conversationId, rText);
        } else {
            editor.remove(KEY_REPLY_ID_PREFIX + conversationId);
            editor.remove(KEY_REPLY_TEXT_PREFIX + conversationId);
        }
        editor.apply();
    }

    private void restoreDraft() {
        if (conversationId <= 0) {
            return;
        }
        SharedPreferences prefs = getSharedPreferences(PREF_CHAT_DRAFTS, MODE_PRIVATE);
        String draft = prefs.getString(KEY_DRAFT_PREFIX + conversationId, "");
        if (!draft.isEmpty() && etMessage != null) {
            etMessage.setText(draft);
            etMessage.setSelection(draft.length());
        }
        restoreReplyDraft();
    }

    private boolean replyDraftRestored = false;

    private void restoreReplyDraft() {
        if (replyDraftRestored || conversationId <= 0) {
            return;
        }
        SharedPreferences prefs = getSharedPreferences(PREF_CHAT_DRAFTS, MODE_PRIVATE);
        int replyId = prefs.getInt(KEY_REPLY_ID_PREFIX + conversationId, -1);
        if (replyId == -1) {
            return;
        }

        Message restoredMessage = messageRepository.getMessageById(conversationId, replyId);
        if (restoredMessage == null) {
            convertReplyToDeleted();
            replyDraftRestored = true;
            return;
        }

        replyingToMessage = restoredMessage;
        savedReplyId = replyId;
        if (restoredMessage.isDeleted()) {
            convertReplyToDeleted();
        } else {
            if (layoutReplyBanner != null) {
                layoutReplyBanner.setVisibility(View.VISIBLE);
            }
            if (tvReplyTextPreview != null) {
                tvReplyTextPreview.setText(
                        getString(R.string.reply_to_format, getFormattedReplyText(restoredMessage))
                );
            }
        }
        replyDraftRestored = true;
    }

    private void synchronizeReplyState(List<Message> messages) {
        if (replyingToMessage == null) {
            return;
        }

        int currentReplyId = replyingToMessage.getId();
        Message latestVersion = null;

        for (Message m : messages) {
            if (m.getId() == currentReplyId) {
                latestVersion = m;
                break;
            }
        }

        /*
         * Message supprimé du cache
         */
        if (latestVersion == null) {
            convertReplyToDeleted();
            return;
        }

        /*
         * Message supprimé dans Firebase
         */
        if (latestVersion.isDeleted()) {
            convertReplyToDeleted();
            return;
        }

        /*
         * Message toujours valide
         */
        replyingToMessage = latestVersion;
        if (layoutReplyBanner != null) {
            layoutReplyBanner.setVisibility(View.VISIBLE);
        }
        if (tvReplyTextPreview != null) {
            tvReplyTextPreview.setText(
                    getString(
                            R.string.reply_to_format,
                            getFormattedReplyText(latestVersion)
                    )
            );
        }
        saveReplyDraft();
    }

    private void convertReplyToDeleted() {
        Message deletedMessage = new Message();
        deletedMessage.setDeleted(true);

        replyingToMessage = deletedMessage;

        if (layoutReplyBanner != null) {
            layoutReplyBanner.setVisibility(
                    View.VISIBLE
            );
        }

        if (tvReplyTextPreview != null) {
            tvReplyTextPreview.setText(
                    getString(
                            R.string.chat_reply_deleted
                    )
            );
        }

        saveReplyDraft();
    }

    private void clearConversationDraft() {
        if (conversationId <= 0) return;
        SharedPreferences prefs = getSharedPreferences(PREF_CHAT_DRAFTS, MODE_PRIVATE);
        prefs.edit()
                .remove(KEY_DRAFT_PREFIX + conversationId)
                .remove(KEY_REPLY_ID_PREFIX + conversationId)
                .remove(KEY_REPLY_TEXT_PREFIX + conversationId)
                .apply();
        savedReplyId = null;
    }

    private Integer getActiveReplyId() {
        if (replyingToMessage != null) {
            return replyingToMessage.getId();
        }
        return savedReplyId;
    }

    private String getActiveReplyText() {
        if (replyingToMessage != null) {
            return getFormattedReplyText(replyingToMessage);
        }
        if (savedReplyId != null && conversationId > 0) {
            SharedPreferences prefs = getSharedPreferences(PREF_CHAT_DRAFTS, MODE_PRIVATE);
            return prefs.getString(KEY_REPLY_TEXT_PREFIX + conversationId, null);
        }
        return null;
    }

    /**
     * Affiche un aperçu plein écran d'une image avec options de téléchargement et partage.
     */
    private void showImagePreviewDialog(String imagePath) {
        if (imagePath == null || imagePath.trim().isEmpty()) return;

        List<String> imageList = new ArrayList<>();
        int clickedIndex = 0;
        if (messageList != null) {
            for (Message msg : messageList) {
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
        if (activeImageDialog != null) {
            DialogUtils.safeDismiss(activeImageDialog);
            activeImageDialog = null;
        }

        View dialogView = LayoutInflater.from(this).inflate(R.layout.dialog_image_preview, null);
        androidx.viewpager2.widget.ViewPager2 viewPagerPreview = dialogView.findViewById(R.id.viewPagerPreview);
        ImageView imgEnlarged = dialogView.findViewById(R.id.imgEnlarged);
        TextView tvPageIndicator = dialogView.findViewById(R.id.tvPageIndicator);
        ImageButton ibClose = dialogView.findViewById(R.id.ibClosePreview);
        ImageButton ibShare = dialogView.findViewById(R.id.ibSharePreview);
        ImageButton ibDownload = dialogView.findViewById(R.id.ibDownloadPreview);

        if (ibClose != null) ibClose.bringToFront();
        if (ibShare != null) ibShare.bringToFront();
        if (ibDownload != null) ibDownload.bringToFront();

        if (ibDownload != null) {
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

        activeImageDialog = new AlertDialog.Builder(this, android.R.style.Theme_Black_NoTitleBar_Fullscreen)
                .setView(dialogView)
                .create();

        if (ibClose != null) {
            ibClose.setOnClickListener(v -> DialogUtils.safeDismiss(activeImageDialog));
        }
        if (ibShare != null) {
            ibShare.setOnClickListener(v -> {
                int currentItem = viewPagerPreview != null ? viewPagerPreview.getCurrentItem() : 0;
                String path = (currentItem < imageList.size()) ? imageList.get(currentItem) : singleImagePath;
                showShareImageToFriendsDialog(path);
            });
        }
        activeImageDialog.setOnDismissListener(d -> activeImageDialog = null);
        activeImageDialog.show();
    }

    private void showShareImageToFriendsDialog(String imagePath) {
        UserRepository userRepository = new UserRepository(this);
        List<User> users = userRepository.getAllUsersExcept(sessionManager.getUserId());
        if (users == null || users.isEmpty()) {
            Toasty.info(this, getString(R.string.chat_no_users_to_share), Toast.LENGTH_SHORT).show();
            return;
        }

        String[] userNames = new String[users.size()];
        for (int i = 0; i < users.size(); i++) {
            userNames[i] = users.get(i).getName() != null ? users.get(i).getName() : getString(R.string.chat_author_user);
        }

        new AlertDialog.Builder(this)
                .setTitle(getString(R.string.chat_share_image_title))
                .setItems(userNames, (dialog, which) -> {
                    User selectedUser = users.get(which);
                    int convId = conversationRepository.createConversationIfNotExists(sessionManager.getUserId(), selectedUser.getId());
                    boolean sent = messageRepository.sendMessage(convId, sessionManager.getUserId(), null, imagePath);
                    if (sent) {
                        Toasty.success(this, getString(R.string.chat_image_shared_with, selectedUser.getName()), Toast.LENGTH_SHORT).show();
                    } else {
                        Toasty.error(this, getString(R.string.chat_share_error), Toast.LENGTH_SHORT).show();
                    }
                })
                .setNegativeButton(getString(R.string.cancel), null)
                .show();
    }

    /**
     * Charge et synchronise les messages de la conversation depuis la base de données.
     */
    private void loadMessages() {
        if (sessionManager == null || messageRepository == null) return;

        // 1. Marquer les messages comme lus et annuler la notification système
        messageRepository.markMessagesAsRead(conversationId, sessionManager.getUserId());
        try {
            int notifId = (("chat_" + conversationId).hashCode() & 0x7fffffff);
            androidx.core.app.NotificationManagerCompat.from(this).cancel(notifId);
        } catch (Exception ignored) {}

        // 2. Récupérer la liste des messages
        List<Message> newMessages = messageRepository.getMessages(conversationId);

        // 3. Éviter les rafraîchissements d'UI inutiles si rien n'a changé
        if (isMessageListIdentical(messageList, newMessages)) {
            return;
        }

        boolean wasAtBottom = isScrolledToBottom();

        if (messageList == null) {
            messageList = new ArrayList<>();
        }
        messageList.clear();
        if (newMessages != null) {
            messageList.addAll(newMessages);
        }
        if (adapter != null) {
            adapter.notifyDataSetChanged();
        }

        if (wasAtBottom) {
            scrollToBottom();
        }
    }

    private boolean isMessageListIdentical(List<Message> oldList, List<Message> newList) {
        if (oldList == null && newList == null) {
            return true;
        }
        if (oldList == null || newList == null) {
            return false;
        }
        if (oldList.size() != newList.size()) {
            return false;
        }
        for (int i = 0; i < oldList.size(); i++) {
            Message mOld = oldList.get(i);
            Message mNew = newList.get(i);
            if (mOld == null || mNew == null) {
                if (mOld != mNew) return false;
                continue;
            }
            if (mOld.getId() != mNew.getId() ||
                    mOld.isRead() != mNew.isRead() ||
                    mOld.isDeleted() != mNew.isDeleted() ||
                    !safeEquals(mOld.getMessage(), mNew.getMessage()) ||
                    !safeEquals(mOld.getReaction(), mNew.getReaction())) {
                return false;
            }
        }
        return true;
    }

    private boolean safeEquals(String a, String b) {
        if (a == null) return b == null;
        return a.equals(b);
    }

    private boolean isScrolledToBottom() {
        if (rvMessages == null || rvMessages.getAdapter() == null || messageList == null || messageList.isEmpty()) {
            return true;
        }
        LinearLayoutManager layoutManager = (LinearLayoutManager) rvMessages.getLayoutManager();
        if (layoutManager == null) return true;

        int lastVisibleItem = layoutManager.findLastCompletelyVisibleItemPosition();
        return lastVisibleItem >= messageList.size() - 2;
    }

    private void scrollToBottom() {
        if (messageList != null && !messageList.isEmpty()) {
            rvMessages.post(() -> rvMessages.smoothScrollToPosition(messageList.size() - 1));
        }
    }

    private void hideKeyboard() {
        View view = getCurrentFocus();
        if (view != null) {
            InputMethodManager imm = (InputMethodManager) getSystemService(Context.INPUT_METHOD_SERVICE);
            if (imm != null) {
                imm.hideSoftInputFromWindow(view.getWindowToken(), 0);
            }
        }
    }

    @Override
    public void onConfigurationChanged(@NonNull android.content.res.Configuration newConfig) {
        super.onConfigurationChanged(newConfig);
        ChatStateManager.setRotating(true);
    }



    @Override
    protected void onResume() {
        super.onResume();
        isChatVisible = true;
        updateMyActivityStatus("online");
        ChatStateManager.enterChat(conversationId);
        ChatStateManager.setRotating(false);
        if (conversationId > 0) {
            messageRepository.markMessagesAsRead(conversationId, sessionManager.getUserId());
            int notificationId = ("chat_" + conversationId).hashCode() & 0x7fffffff;
            androidx.core.app.NotificationManagerCompat.from(this).cancel(notificationId);
        }
        loadUserPresence();
        if (adapter != null) {
            adapter.setHideSeenAvatar(true);
        }
    }

    @Override
    protected void onPause() {
        if (!isChangingConfigurations()) {
            ChatStateManager.leaveChat();
        }
        isChatVisible = false;
        typingHandler.removeCallbacks(typingTimeout);
        if (!isChangingConfigurations()) updateMyActivityStatus("offline");
        super.onPause();
        if (!isChangingConfigurations()) {
            releaseActivePlayer();
        }
        if (conversationId != -1 && sessionManager != null && !isChangingConfigurations()) {
            FirebaseDatabase.getInstance().getReference("conversations")
                    .child(String.valueOf(conversationId))
                    .child("typing")
                    .child(String.valueOf(sessionManager.getUserId()))
                    .setValue(false);
        }
    }

    @Override
    protected void onStop() {
        if (!isChangingConfigurations()) {
            releaseActivePlayer();
        }
        super.onStop();
    }

    @Override
    public boolean onSupportNavigateUp() {
        finish();
        return true;
    }

    @Override
    public boolean onCreateOptionsMenu(Menu menu) {
        menu.add(0, 3004, 0, getString(R.string.chat_menu_ai_summary));
        menu.add(0, 3005, 0, getString(R.string.chat_menu_search_message));
        menu.add(0, 3007, 0, "📤 Partager le contact");
        menu.add(0, 3008, 0, "⏱️ Messages éphémères");
        menu.add(0, 3006, 0, getString(R.string.chat_menu_read_receipts));
        menu.add(0, 3009, 0, "💬 Indicateur de saisie");
        menu.add(0, 3010, 0, "🔒 Chiffrement de bout en bout");
        menu.add(0, 3011, 0, "🚫 Bloquer");
        menu.add(0, 3012, 0, "👁️‍🗨️ Restreindre");
        menu.add(0, 3013, 0, "⚠️ Signaler");
        menu.add(0, 3001, 0, getString(R.string.chat_menu_delete_conversation));
        return true;
    }

    /**
     * Affiche la boîte de dialogue pour rechercher des messages dans la conversation.
     */
    private void showSearchMessageDialog() {
        EditText input = new EditText(this);
        input.setHint(getString(R.string.chat_search_hint));
        new AlertDialog.Builder(this)
                .setTitle(getString(R.string.chat_search_dialog_title))
                .setView(input)
                .setPositiveButton(getString(R.string.action_search), (dialog, which) -> {
                    String query = input.getText().toString().trim().toLowerCase();
                    if (query.isEmpty()) return;
                    List<Message> matching = new ArrayList<>();
                    for (int i = 0; i < messageList.size(); i++) {
                        Message m = messageList.get(i);
                        if (m.getMessage() != null && m.getMessage().toLowerCase().contains(query)) {
                            matching.add(m);
                        }
                    }
                    if (matching.isEmpty()) {
                        Toasty.info(this, getString(R.string.chat_search_no_results, query), Toast.LENGTH_SHORT).show();
                    } else {
                        String[] titles = new String[matching.size()];
                        for (int i = 0; i < matching.size(); i++) {
                            Message m = matching.get(i);
                            titles[i] = (m.getCreatedAt() != null ? m.getCreatedAt() : "") + " : " + m.getMessage();
                        }
                        new AlertDialog.Builder(this)
                                .setTitle(getString(R.string.chat_search_results_title, matching.size()))
                                .setItems(titles, (d, w) -> {
                                    Message selected = matching.get(w);
                                    int index = messageList.indexOf(selected);
                                    if (index != -1) {
                                        rvMessages.smoothScrollToPosition(index);
                                    }
                                })
                                .setNegativeButton(getString(R.string.chat_dialog_close), null)
                                .show();
                    }
                })
                .setNegativeButton(getString(R.string.cancel), null)
                .show();
    }

    @Override
    public boolean onOptionsItemSelected(@NonNull MenuItem item) {
        if (item.getItemId() == android.R.id.home) {
            finish();
            return true;
        } else if (item.getItemId() == 3004) {
            summarizeChatWithAi();
            return true;
        } else if (item.getItemId() == 3005) {
            showSearchMessageDialog();
            return true;
        } else if (item.getItemId() == 3007) {
            shareContact();
            return true;
        } else if (item.getItemId() == 3008) {
            showDisappearingMessagesDialog();
            return true;
        } else if (item.getItemId() == 3006) {
            showReadReceiptsDialog();
            return true;
        } else if (item.getItemId() == 3009) {
            showTypingIndicatorSettingsDialog();
            return true;
        } else if (item.getItemId() == 3010) {
            showEncryptionInfoDialog();
            return true;
        } else if (item.getItemId() == 3011) {
            showBlockUserDialog();
            return true;
        } else if (item.getItemId() == 3012) {
            showRestrictUserDialog();
            return true;
        } else if (item.getItemId() == 3013) {
            showReportUserDialog();
            return true;
        } else if (item.getItemId() == 3001) {
            new AlertDialog.Builder(this)
                    .setTitle(getString(R.string.chat_delete_conversation_title))
                    .setMessage(getString(R.string.chat_delete_conversation_message))
                    .setPositiveButton(getString(R.string.delete), (dialog, which) -> {
                        boolean deleted = conversationRepository.deleteConversation(conversationId);
                        if (deleted) {
                            Toasty.success(this, getString(R.string.chat_conversation_deleted), Toast.LENGTH_SHORT).show();
                            finish();
                        } else {
                            Toasty.error(this, getString(R.string.chat_delete_conversation_error), Toast.LENGTH_SHORT).show();
                        }
                    })
                    .setNegativeButton(getString(R.string.cancel), null)
                    .show();
            return true;
        }
        return super.onOptionsItemSelected(item);
    }

    /**
     * Résume la conversation en cours à l'aide de l'assistant IA (Gemini).
     */
    private boolean isReadReceiptsEnabled() {
        android.content.SharedPreferences prefs = getSharedPreferences("ChatSettings", MODE_PRIVATE);
        return prefs.getBoolean("read_receipts_enabled_" + conversationId, true);
    }

    private void setReadReceiptsEnabled(boolean enabled) {
        android.content.SharedPreferences prefs = getSharedPreferences("ChatSettings", MODE_PRIVATE);
        prefs.edit().putBoolean("read_receipts_enabled_" + conversationId, enabled).apply();
        if (adapter != null) {
            adapter.setReadReceiptsEnabled(enabled);
            adapter.notifyDataSetChanged();
        }
        if (enabled) {
            if (messageRepository.getUnreadCount(conversationId, sessionManager.getUserId()) > 0) {
                messageRepository.markMessagesAsRead(conversationId, sessionManager.getUserId());
            }
        }
        Toasty.info(this, enabled ? getString(R.string.chat_read_receipts_enabled_toast) : getString(R.string.chat_read_receipts_disabled_toast), Toast.LENGTH_SHORT).show();
    }

    private void showReadReceiptsDialog() {
        boolean currentEnabled = isReadReceiptsEnabled();

        android.widget.LinearLayout layout = new android.widget.LinearLayout(this);
        layout.setOrientation(android.widget.LinearLayout.VERTICAL);
        layout.setPadding(48, 32, 48, 16);

        TextView tvDesc = new TextView(this);
        tvDesc.setText(getString(R.string.chat_read_receipts_desc));
        tvDesc.setTextSize(14f);
        tvDesc.setTextColor(androidx.core.content.ContextCompat.getColor(this, android.R.color.darker_gray));
        layout.addView(tvDesc);

        com.google.android.material.switchmaterial.SwitchMaterial switchReceipts = new com.google.android.material.switchmaterial.SwitchMaterial(this);
        switchReceipts.setText(getString(R.string.chat_menu_read_receipts));
        switchReceipts.setChecked(currentEnabled);
        switchReceipts.setPadding(0, 32, 0, 16);
        layout.addView(switchReceipts);

        new AlertDialog.Builder(this)
                .setTitle(getString(R.string.chat_read_receipts_dialog_title))
                .setView(layout)
                .setPositiveButton(getString(R.string.btn_save), (dialog, which) -> {
                    setReadReceiptsEnabled(switchReceipts.isChecked());
                })
                .setNegativeButton(getString(R.string.cancel), null)
                .show();
    }

    private void summarizeChatWithAi() {
        List<Message> msgs = messageRepository.getMessages(conversationId);
        if (msgs == null || msgs.isEmpty()) {
            Toasty.info(this, getString(R.string.chat_ai_no_messages), Toast.LENGTH_SHORT).show();
            return;
        }

        List<String> formattedMsgs = new ArrayList<>();
        for (Message m : msgs) {
            if (m.getMessage() != null && !m.getMessage().trim().isEmpty()) {
                String sender = (m.getSenderId() == sessionManager.getUserId()) ? getString(R.string.chat_ai_me) : (receiverName != null ? receiverName : getString(R.string.chat_default_correspondent));
                formattedMsgs.add(sender + ": " + m.getMessage());
            }
        }

        Toasty.info(this, getString(R.string.chat_ai_generating_summary), Toast.LENGTH_SHORT).show();
        GeminiHelper.summarizeChatMessages(this, formattedMsgs, new GeminiHelper.AiCallback() {
            @Override
            public void onSuccess(String result) {
                new AlertDialog.Builder(ChatActivity.this)
                        .setTitle(getString(R.string.chat_ai_summary_title))
                        .setMessage(result)
                        .setPositiveButton(getString(R.string.chat_dialog_ok), null)
                        .show();
            }

            @Override
            public void onError(String error) {
                Toasty.error(ChatActivity.this, getString(R.string.chat_ai_error, error), Toast.LENGTH_SHORT).show();
            }
        });
    }

    private void shareContact() {
        String contactInfo = "Contact BaobabTD: " + (receiverName != null ? receiverName : "Utilisateur") + " (ID: " + receiverId + ")";
        Intent intent = new Intent(Intent.ACTION_SEND);
        intent.setType("text/plain");
        intent.putExtra(Intent.EXTRA_TEXT, contactInfo);
        startActivity(Intent.createChooser(intent, getString(R.string.share_contact_chooser)));
    }

    private void showDisappearingMessagesDialog() {
        String[] options = {"Désactivé", "24 heures", "7 jours", "90 jours"};
        android.content.SharedPreferences prefs = getSharedPreferences("ChatSettings", MODE_PRIVATE);
        int currentChoice = prefs.getInt("disappearing_" + conversationId, 0);
        new AlertDialog.Builder(this)
                .setTitle(R.string.chat_disappearing_messages_title)
                .setSingleChoiceItems(options, currentChoice, (dialog, which) -> {
                    prefs.edit().putInt("disappearing_" + conversationId, which).apply();
                    dialog.dismiss();
                    Toasty.info(this, getString(R.string.chat_disappearing_toast_format, options[which]), Toast.LENGTH_SHORT).show();
                })
                .setNegativeButton(R.string.cancel, null)
                .show();
    }

    private void showTypingIndicatorSettingsDialog() {
        android.content.SharedPreferences prefs = getSharedPreferences("ChatSettings", MODE_PRIVATE);
        boolean enabled = prefs.getBoolean("typing_indicator_" + conversationId, true);
        com.google.android.material.switchmaterial.SwitchMaterial switchTyping = new com.google.android.material.switchmaterial.SwitchMaterial(this);
        switchTyping.setText(R.string.chat_typing_indicator_switch);
        switchTyping.setChecked(enabled);
        switchTyping.setPadding(48, 32, 48, 16);

        new AlertDialog.Builder(this)
                .setTitle(R.string.chat_typing_indicator_title)
                .setView(switchTyping)
                .setPositiveButton(R.string.btn_save, (d, w) -> {
                    prefs.edit().putBoolean("typing_indicator_" + conversationId, switchTyping.isChecked()).apply();
                    Toasty.info(this, switchTyping.isChecked() ? getString(R.string.chat_typing_enabled_toast) : getString(R.string.chat_typing_disabled_toast), Toast.LENGTH_SHORT).show();
                })
                .setNegativeButton(R.string.cancel, null)
                .show();
    }

    private void showEncryptionInfoDialog() {
        new AlertDialog.Builder(this)
                .setTitle(R.string.chat_encryption_title)
                .setMessage(R.string.chat_encryption_msg)
                .setPositiveButton(android.R.string.ok, null)
                .show();
    }

    private void showBlockUserDialog() {
        new AlertDialog.Builder(this)
                .setTitle(getString(R.string.chat_block_user_title_format, receiverName != null ? receiverName : getString(R.string.chat_block_user_default)))
                .setMessage(R.string.chat_block_user_msg)
                .setPositiveButton(R.string.chat_action_block, (d, w) -> {
                    Toasty.success(this, getString(R.string.chat_user_blocked_toast), Toast.LENGTH_SHORT).show();
                    finish();
                })
                .setNegativeButton(R.string.cancel, null)
                .show();
    }

    private void showRestrictUserDialog() {
        new AlertDialog.Builder(this)
                .setTitle(R.string.chat_restrict_user_title)
                .setMessage(R.string.chat_restrict_user_msg)
                .setPositiveButton(R.string.chat_action_restrict, (d, w) -> {
                    Toasty.success(this, getString(R.string.chat_user_restricted_toast), Toast.LENGTH_SHORT).show();
                })
                .setNegativeButton(R.string.cancel, null)
                .show();
    }

    private void showReportUserDialog() {
        EditText input = new EditText(this);
        input.setHint(R.string.chat_report_reason_hint);
        new AlertDialog.Builder(this)
                .setTitle(R.string.chat_report_conversation_title)
                .setView(input)
                .setPositiveButton(R.string.send, (d, w) -> {
                    Toasty.success(this, getString(R.string.chat_report_success_toast), Toast.LENGTH_SHORT).show();
                })
                .setNegativeButton(R.string.cancel, null)
                .show();
    }

    @Override
    public void finish() {
        if (activeImageDialog != null) {
            DialogUtils.safeDismiss(activeImageDialog);
            activeImageDialog = null;
        }
        super.finish();
    }

    @Override
    protected void onDestroy() {
        if (!isChangingConfigurations()) {
            releaseActivePlayer();
        }
        super.onDestroy();
        typingHandler.removeCallbacks(typingTimeout);
        stopTypingAnimation();
        if (activityRef != null && activityListener != null) {
            activityRef.removeEventListener(activityListener);
        }
        if (presenceRef != null && presenceListener != null) {
            presenceRef.removeEventListener(presenceListener);
        }
        if (receiverPresenceListener != null && receiverId > 0) {
            FirebaseDatabase.getInstance().getReference("users")
                    .child(String.valueOf(receiverId))
                    .removeEventListener(receiverPresenceListener);
        }
        if (activeImageDialog != null) {
            DialogUtils.safeDismiss(activeImageDialog);
            activeImageDialog = null;
        }
    }

    private com.google.firebase.database.DatabaseReference presenceRef;
    private ValueEventListener presenceListener;

    private void updateActivityState(String state) {
        if (conversationId == -1 || sessionManager == null) {
            return;
        }
        FirebaseDatabase.getInstance()
                .getReference("conversations")
                .child(String.valueOf(conversationId))
                .child("presence")
                .child(String.valueOf(sessionManager.getUserId()))
                .setValue(state);
    }

    private void listenToActivityStatus() {
        if (conversationId == -1 || receiverId == -1) {
            return;
        }
        presenceRef = FirebaseDatabase.getInstance()
                .getReference("conversations")
                .child(String.valueOf(conversationId))
                .child("presence")
                .child(String.valueOf(receiverId));

        presenceListener = new ValueEventListener() {
            @Override
            public void onDataChange(@NonNull com.google.firebase.database.DataSnapshot snapshot) {
                String state = snapshot.getValue(String.class);
                updatePresenceStateUi(state);
            }

            @Override
            public void onCancelled(@NonNull com.google.firebase.database.DatabaseError error) {
            }
        };
        presenceRef.addValueEventListener(presenceListener);
    }

    private void updatePresenceStateUi(String state) {
        if (tvTypingIndicator == null) {
            return;
        }
        if (td.teladoum.baobab.utils.PresenceState.RECORDING.equals(state)) {
            tvTypingIndicator.setText("🎤 Enregistre un message vocal...");
            tvTypingIndicator.setVisibility(View.VISIBLE);
        } else if (td.teladoum.baobab.utils.PresenceState.TYPING.equals(state)) {
            tvTypingIndicator.setText("✍️ Écrit...");
            tvTypingIndicator.setVisibility(View.VISIBLE);
        } else if (td.teladoum.baobab.utils.PresenceState.UPLOADING.equals(state)) {
            tvTypingIndicator.setText("📷 Choisit une photo...");
            tvTypingIndicator.setVisibility(View.VISIBLE);
        } else {
            // laisser le typingListener gérer son propre état
        }
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, @NonNull String[] permissions, @NonNull int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode == 102) {
            if (grantResults.length > 0 && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
                startRecordingAudio();
            } else {
                Toasty.error(this, getString(R.string.chat_mic_permission_denied), Toast.LENGTH_SHORT).show();
            }
        }
    }
}
