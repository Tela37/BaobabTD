package td.teladoum.baobab.activities;

import android.content.Intent;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.Menu;
import android.view.MenuItem;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ArrayAdapter;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.Toolbar;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsControllerCompat;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.floatingactionbutton.FloatingActionButton;

import java.util.ArrayList;
import java.util.List;

import es.dmoral.toasty.Toasty;
import td.teladoum.baobab.R;
import td.teladoum.baobab.models.CallLogItem;
import td.teladoum.baobab.models.User;
import td.teladoum.baobab.repositories.CallLogRepository;
import td.teladoum.baobab.repositories.UserRepository;
import td.teladoum.baobab.utils.ImageUtils;
import td.teladoum.baobab.utils.SessionManager;

/**
 * 📚 [GUIDE PÉDAGOGIQUE - CallHistoryActivity]
 * Cette activité affiche l'historique de tous les appels émis, reçus et manqués (style WhatsApp).
 * Elle permet de :
 * - Consulter la liste des appels récents.
 * - Supprimer un journal d'appel ou tout l'historique.
 * - Relancer un appel audio ou vidéo instantanément.
 * - Créer un lien de réunion partageable ou initier un nouvel appel avec un contact.
 */
public class CallHistoryActivity extends AppCompatActivity {

    private RecyclerView rvCallHistory;
    private CallLogRepository callLogRepository;
    private UserRepository userRepository;
    private SessionManager sessionManager;
    private int currentUserId;
    private CallHistoryAdapter adapter;
    private final List<CallLogItem> callLogList = new ArrayList<>();

    /**
     * [CYCLE DE VIE - onCreate]
     * Initialise l'interface, le RecyclerView, les écouteurs pour la suppression ou le rappel,
     * ainsi que la génération de liens de réunion.
     */
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_call_history);

        td.teladoum.baobab.utils.WindowUtils.setupEdgeToEdge(this);

        WindowInsetsControllerCompat controller = WindowCompat.getInsetsController(getWindow(), getWindow().getDecorView());
        if (controller != null) {
            controller.setAppearanceLightStatusBars(true);
            controller.setAppearanceLightNavigationBars(true);
        }

        Toolbar toolbar = findViewById(R.id.toolbarCallHistory);
        setSupportActionBar(toolbar);
        if (getSupportActionBar() != null) {
            getSupportActionBar().setDisplayHomeAsUpEnabled(true);
            getSupportActionBar().setTitle(R.string.title_calls);
        }

        callLogRepository = new CallLogRepository(this);
        userRepository = new UserRepository(this);
        sessionManager = new SessionManager(this);
        currentUserId = sessionManager.getUserId();

        rvCallHistory = findViewById(R.id.rvCallHistory);
        rvCallHistory.setLayoutManager(new LinearLayoutManager(this));
        rvCallHistory.setHasFixedSize(true);

        adapter = new CallHistoryAdapter(callLogList, new CallHistoryAdapter.OnCallLogActionListener() {
            @Override
            public void onDelete(CallLogItem callLog) {
                new AlertDialog.Builder(CallHistoryActivity.this)
                        .setTitle(R.string.dialog_title_delete_call)
                        .setMessage(R.string.dialog_msg_delete_call)
                        .setPositiveButton(R.string.delete, (dialog, which) -> {
                            callLogRepository.deleteCallLog(callLog.id);
                            Toasty.info(CallHistoryActivity.this, getString(R.string.call_log_deleted_toast), Toast.LENGTH_SHORT).show();
                            loadCallLogs();
                        })
                        .setNegativeButton(R.string.cancel, null)
                        .show();
            }

            @Override
            public void onAudioCall(CallLogItem callLog) {
                startCall(callLog.targetUserId, callLog.targetName, false);
            }

            @Override
            public void onVideoCall(CallLogItem callLog) {
                startCall(callLog.targetUserId, callLog.targetName, true);
            }
        });
        rvCallHistory.setAdapter(adapter);

        // Bouton pour générer et copier un lien de réunion partageable
        View btnCreateCallLink = findViewById(R.id.btnCreateCallLink);
        if (btnCreateCallLink != null) {
            btnCreateCallLink.setOnClickListener(v -> {
                android.content.ClipboardManager clipboard = (android.content.ClipboardManager) getSystemService(CLIPBOARD_SERVICE);
                android.content.ClipData clip = android.content.ClipData.newPlainText(getString(R.string.call_link_clip_label), "https://baobab.td/call/" + java.util.UUID.randomUUID().toString());
                if (clipboard != null) {
                    clipboard.setPrimaryClip(clip);
                }
                Toasty.success(this, getString(R.string.call_link_copied_toast), Toast.LENGTH_SHORT).show();
            });
        }

        // Bouton Flottant (FAB) pour démarrer un nouvel appel
        FloatingActionButton fabNewCall = findViewById(R.id.fabNewCall);
        if (fabNewCall != null) {
            fabNewCall.setOnClickListener(v -> showUserSelectionForCall());
        }

        loadCallLogs();
    }

    /**
     * Charge l'historique des appels depuis le Cloud et met à jour l'adaptateur de la liste.
     */
    private void loadCallLogs() {
        if (callLogRepository != null && currentUserId > 0) {
            callLogRepository.loadCallLogsFromCloud(currentUserId, () -> {
                List<CallLogItem> logs = callLogRepository.getCallLogs(currentUserId);
                callLogList.clear();
                callLogList.addAll(logs);
                adapter.notifyDataSetChanged();
            });
        }
    }

    /**
     * Récupère la liste des utilisateurs disponibles pour initier un appel.
     */
    private void showUserSelectionForCall() {
        List<User> cachedUsers = userRepository.getAllUsersExcept(currentUserId);
        if (!cachedUsers.isEmpty()) {
            displayUserSelectionDialog(cachedUsers);
        } else {
            userRepository.syncAllUsersFromCloud(() -> {
                List<User> userList = userRepository.getAllUsersExcept(currentUserId);
                displayUserSelectionDialog(userList);
            });
        }
    }

    /**
     * Affiche une boîte de dialogue personnalisée pour sélectionner le contact à appeler.
     */
    private void displayUserSelectionDialog(List<User> userList) {
        if (userList.isEmpty()) {
            Toast.makeText(this, getString(R.string.toast_no_user_available), Toast.LENGTH_SHORT).show();
            return;
        }

        ArrayAdapter<User> userAdapter = new ArrayAdapter<User>(this, R.layout.dialog_user_select_item, userList) {
            @NonNull
            @Override
            public View getView(int position, View convertView, @NonNull ViewGroup parent) {
                if (convertView == null) {
                    convertView = LayoutInflater.from(getContext()).inflate(R.layout.dialog_user_select_item, parent, false);
                }
                User user = getItem(position);
                if (user != null) {
                    ImageView imgAvatar = convertView.findViewById(R.id.imgDialogUserAvatar);
                    TextView tvName = convertView.findViewById(R.id.tvDialogUserName);

                    String name = user.getName() != null && !user.getName().trim().isEmpty() ? user.getName() : getString(R.string.default_user);
                    tvName.setText(name);

                    String profileImage = user.getProfileImage();
                    ImageUtils.loadProfileImage(getContext(), profileImage, imgAvatar);
                }
                return convertView;
            }
        };

        new AlertDialog.Builder(this)
                .setTitle(R.string.dialog_title_select_contact_call)
                .setAdapter(userAdapter, (dialog, which) -> {
                    User selectedUser = userList.get(which);
                    showCallTypeSelectionDialog(selectedUser);
                })
                .setNegativeButton(android.R.string.cancel, null)
                .show();
    }

    /**
     * Demande à l'utilisateur de choisir entre un appel audio ou un appel vidéo avec le contact sélectionné.
     */
    private void showCallTypeSelectionDialog(User user) {
        CharSequence[] options = new CharSequence[]{getString(R.string.call_option_audio), getString(R.string.call_option_video)};
        new AlertDialog.Builder(this)
                .setTitle(getString(R.string.dialog_title_call_type, user.getName()))
                .setItems(options, (dialog, which) -> {
                    boolean isVideo = (which == 1);
                    startCall(user.getId(), user.getName(), isVideo);
                })
                .show();
    }

    /**
     * Enregistre l'appel dans l'historique et lance l'activité d'appel (CallActivity) avec les paramètres adéquats.
     */
    private void startCall(int targetId, String targetName, boolean isVideoCall) {
        callLogRepository.logCall(currentUserId, targetId, targetName, null, isVideoCall);
        String callID = "call_" + Math.min(currentUserId, targetId) + "_" + Math.max(currentUserId, targetId);
        Intent intent = new Intent(CallHistoryActivity.this, CallActivity.class);
        intent.putExtra("call_id", callID);
        intent.putExtra("target_id", targetId);
        intent.putExtra("is_video_call", isVideoCall);
        User u = userRepository != null ? userRepository.getUserById(targetId) : null;
        if (u != null) {
            intent.putExtra("receiver_name", u.getName());
            intent.putExtra("receiver_avatar", u.getProfileImage());
        } else {
            intent.putExtra("receiver_name", targetName);
        }
        startActivity(intent);
        loadCallLogs();
    }

    @Override
    public boolean onCreateOptionsMenu(Menu menu) {
        menu.add(0, 4001, 0, getString(R.string.dialog_title_clear_call_history));
        return true;
    }

    @Override
    public boolean onOptionsItemSelected(@NonNull MenuItem item) {
        if (item.getItemId() == android.R.id.home) {
            finish();
            return true;
        } else if (item.getItemId() == 4001) {
            new AlertDialog.Builder(this)
                    .setTitle(R.string.dialog_title_clear_call_history)
                    .setMessage(R.string.dialog_msg_clear_call_history)
                    .setPositiveButton(R.string.delete, (dialog, which) -> {
                        callLogRepository.deleteAllCallLogs(currentUserId);
                        loadCallLogs();
                        Toasty.success(this, getString(R.string.call_history_cleared_toast), Toast.LENGTH_SHORT).show();
                    })
                    .setNegativeButton(R.string.cancel, null)
                    .show();
            return true;
        }
        return super.onOptionsItemSelected(item);
    }

    private static class CallHistoryAdapter extends RecyclerView.Adapter<CallHistoryAdapter.ViewHolder> {
        private final List<CallLogItem> list;
        private final OnCallLogActionListener listener;

        public interface OnCallLogActionListener {
            void onDelete(CallLogItem callLog);
            void onAudioCall(CallLogItem callLog);
            void onVideoCall(CallLogItem callLog);
        }

        public CallHistoryAdapter(List<CallLogItem> list, OnCallLogActionListener listener) {
            this.list = list;
            this.listener = listener;
        }

        @NonNull
        @Override
        public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            View view = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_call_log, parent, false);
            return new ViewHolder(view);
        }

        @Override
        public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
            android.content.Context context = holder.itemView.getContext();
            CallLogItem log = list.get(position);
            holder.tvCallLogName.setText(log.targetName != null ? log.targetName : context.getString(R.string.correspondant_default));
            holder.tvCallLogTime.setText(log.createdAt != null ? log.createdAt : context.getString(R.string.recently));

            if (log.isVideoCall) {
                holder.imgCallDirectionIcon.setImageResource(R.drawable.ic_video_call_modern);
            } else {
                holder.imgCallDirectionIcon.setImageResource(R.drawable.ic_phone_call_modern);
            }

            ImageUtils.loadProfileImage(holder.itemView.getContext(), log.targetAvatar, holder.imgCallLogAvatar);

            holder.ibAudioCallItem.setOnClickListener(v -> {
                if (listener != null) listener.onAudioCall(log);
            });

            holder.ibVideoCallItem.setOnClickListener(v -> {
                if (listener != null) listener.onVideoCall(log);
            });

            holder.ibDeleteCallLog.setOnClickListener(v -> {
                if (listener != null) listener.onDelete(log);
            });
        }

        @Override
        public int getItemCount() {
            return list.size();
        }

        static class ViewHolder extends RecyclerView.ViewHolder {
            ImageView imgCallLogAvatar, imgCallDirectionIcon;
            TextView tvCallLogName, tvCallLogTime;
            ImageButton ibAudioCallItem, ibVideoCallItem, ibDeleteCallLog;

            public ViewHolder(@NonNull View itemView) {
                super(itemView);
                imgCallLogAvatar = itemView.findViewById(R.id.imgCallLogAvatar);
                imgCallDirectionIcon = itemView.findViewById(R.id.imgCallDirectionIcon);
                tvCallLogName = itemView.findViewById(R.id.tvCallLogName);
                tvCallLogTime = itemView.findViewById(R.id.tvCallLogTime);
                ibAudioCallItem = itemView.findViewById(R.id.ibAudioCallItem);
                ibVideoCallItem = itemView.findViewById(R.id.ibVideoCallItem);
                ibDeleteCallLog = itemView.findViewById(R.id.ibDeleteCallLog);
            }
        }
    }
}
