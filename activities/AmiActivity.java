package td.teladoum.baobab.activities;

import android.content.Intent;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.Toolbar;
import androidx.core.content.ContextCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsControllerCompat;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import java.util.ArrayList;
import java.util.List;

import es.dmoral.toasty.Toasty;
import td.teladoum.baobab.R;
import td.teladoum.baobab.models.User;
import td.teladoum.baobab.repositories.ConversationRepository;
import td.teladoum.baobab.repositories.FriendRepository;
import td.teladoum.baobab.repositories.UserRepository;
import td.teladoum.baobab.utils.ImageUtils;
import td.teladoum.baobab.utils.SessionManager;

/**
 * Activité de gestion des amis (AmiActivity).
 * Affiche la liste des amis actuels, les demandes d'amis en attente,
 * permet d'accepter ou décliner les demandes, et d'envoyer un message directement
 * à un contact (même sans être ami).
 */
public class AmiActivity extends AppCompatActivity {

    private TextView btnOpenTrouverAmis;
    private EditText etSearchFriend;
    private TextView tvHeaderRequests;
    private RecyclerView rvPendingRequests;
    private TextView tvHeaderSentRequests;
    private RecyclerView rvFriendsList;

    private FriendRepository friendRepository;
    private ConversationRepository conversationRepository;
    private UserRepository userRepository;
    private SessionManager sessionManager;

    private PendingRequestsAdapter requestsAdapter;
    private FriendsListAdapter friendsAdapter;

    private final List<FriendRepository.FriendRequestItem> requestsList = new ArrayList<>();
    private final List<FriendRepository.FriendRequestItem> sentRequestsList = new ArrayList<>();
    private final List<User> friendsList = new ArrayList<>();

    private int currentUserId;

    /**
     * Point d'entrée de l'activité des amis : initialisation des vues,
     * récupération de l'ID utilisateur et chargement des listes d'amis et de requêtes.
     */
    @Override
    protected void onCreate(Bundle savedInstanceState) {
       // androidx.activity.EdgeToEdge.enable(this);
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_ami);

        td.teladoum.baobab.utils.WindowUtils.setupEdgeToEdge(this);

        WindowInsetsControllerCompat controller = WindowCompat.getInsetsController(getWindow(), getWindow().getDecorView());
        if (controller != null) {
            // true = icônes sombres (pour fond clair), false = icônes blanches (pour fond sombre)
            controller.setAppearanceLightStatusBars(true);
            controller.setAppearanceLightNavigationBars(true);
        }

        Toolbar toolbar = findViewById(R.id.toolbarAmi);
        setSupportActionBar(toolbar);
        if (getSupportActionBar() != null) {
            getSupportActionBar().setDisplayHomeAsUpEnabled(true);
        }

        friendRepository = new FriendRepository(this);
        conversationRepository = new ConversationRepository(this);
        userRepository = new UserRepository(this);
        sessionManager = new SessionManager(this);
        currentUserId = sessionManager.getUserId();

        td.teladoum.baobab.helpers.BottomNavigationHelper.setupBottomNavigation(this, td.teladoum.baobab.helpers.BottomNavigationHelper.TAB_FRIENDS);

        initViews();
        setupRecyclerViews();

        btnOpenTrouverAmis.setOnClickListener(v -> startActivity(new Intent(AmiActivity.this, TrouverAmisActivity.class)));

        etSearchFriend.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {}

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
                loadFriends(s.toString());
            }

            @Override
            public void afterTextChanged(Editable s) {}
        });

        loadData();

        if (getIntent().getBooleanExtra("open_requests", false)) {
            if (rvPendingRequests != null) {
                rvPendingRequests.getParent().requestChildFocus(rvPendingRequests, rvPendingRequests);
            }
        }
    }

    /**
     * Initialise et lie les vues graphiques de l'activité (barre de recherche, listes de demandes et d'amis).
     */
    private void initViews() {
        btnOpenTrouverAmis = findViewById(R.id.btnOpenTrouverAmis);
        etSearchFriend = findViewById(R.id.etSearchFriend);
        tvHeaderRequests = findViewById(R.id.tvHeaderRequests);
        rvPendingRequests = findViewById(R.id.rvPendingRequests);
        tvHeaderSentRequests = findViewById(R.id.tvHeaderSentRequests);
        rvFriendsList = findViewById(R.id.rvFriendsList);
    }

    /**
     * Ouvre une discussion directe (Chat) avec un ami sélectionné.
     */
    private void openChatWithUser(int receiverId, String receiverName, String receiverProfileImage) {
        int conversationId = conversationRepository.createConversationIfNotExists(currentUserId, receiverId);
        Intent intent = new Intent(AmiActivity.this, ChatActivity.class);
        intent.putExtra("conversation_id", conversationId);
        intent.putExtra("receiver_id", receiverId);
        intent.putExtra("receiver_name", receiverName);
        intent.putExtra("receiver_profile_image", receiverProfileImage);
        startActivity(intent);
    }

    /**
     * Configure les RecyclerViews pour les demandes d'amis en attente, envoyées et la liste d'amis.
     */
    private void setupRecyclerViews() {
        rvPendingRequests.setLayoutManager(new LinearLayoutManager(this));
        rvPendingRequests.setHasFixedSize(true);
        requestsAdapter = new PendingRequestsAdapter(requestsList, new OnRequestActionListener() {
            @Override
            public void onAccept(FriendRepository.FriendRequestItem item) {
                boolean accepted = friendRepository.acceptFriendRequest(item.requestId, item.senderId, currentUserId);
                if (accepted) {
                    Toasty.success(AmiActivity.this, getString(R.string.toast_request_accepted), Toasty.LENGTH_SHORT).show();
                    loadData();
                } else {
                    Toasty.error(AmiActivity.this, getString(R.string.toast_error), Toasty.LENGTH_SHORT).show();
                }
            }

            @Override
            public void onDecline(FriendRepository.FriendRequestItem item) {
                boolean declined = friendRepository.declineFriendRequest(item.requestId);
                if (declined) {
                    Toasty.info(AmiActivity.this, getString(R.string.toast_request_declined), Toasty.LENGTH_SHORT).show();
                    loadData();
                }
            }
        });
        rvPendingRequests.setAdapter(requestsAdapter);

        rvFriendsList.setLayoutManager(new LinearLayoutManager(this));
        rvFriendsList.setHasFixedSize(true);
        tvHeaderSentRequests.setOnClickListener(v -> showSentRequestsDialog());
        friendsAdapter = new FriendsListAdapter(friendsList, new OnFriendActionListener() {
            @Override
            public void onMessageFriend(User friend) {
                openChatWithUser(friend.getId(), friend.getName(), friend.getProfileImage());
            }
        });
        rvFriendsList.setAdapter(friendsAdapter);
    }

    /**
     * Charge l'ensemble des données d'amitié (demandes reçues, envoyées et liste d'amis).
     */
    private void loadData() {
        // Load local data instantly first for zero-latency UI response
        loadPendingRequests();
        loadSentRequests();
        loadFriends(etSearchFriend.getText().toString());

        // Sync from cloud in the background asynchronously
        if (userRepository != null) {
            new Thread(() -> {
                userRepository.syncAllUsersFromCloud(() -> {
                    runOnUiThread(() -> {
                        loadPendingRequests();
                        loadSentRequests();
                        loadFriends(etSearchFriend.getText().toString());
                    });
                });
            }).start();
        }
    }

    private void loadSentRequests() {
        List<FriendRepository.FriendRequestItem> sent = friendRepository.getSentRequests(currentUserId);
        sentRequestsList.clear();
        sentRequestsList.addAll(sent);

        if (sent.isEmpty()) {
            if (tvHeaderSentRequests != null) tvHeaderSentRequests.setVisibility(View.GONE);
        } else {
            if (tvHeaderSentRequests != null) tvHeaderSentRequests.setVisibility(View.VISIBLE);
        }
    }



    private void loadPendingRequests() {
        List<FriendRepository.FriendRequestItem> pending = friendRepository.getPendingRequests(currentUserId);
        requestsList.clear();
        requestsList.addAll(pending);
        requestsAdapter.notifyDataSetChanged();

        if (pending.isEmpty()) {
            tvHeaderRequests.setVisibility(View.GONE);
            rvPendingRequests.setVisibility(View.GONE);
        } else {
            tvHeaderRequests.setVisibility(View.VISIBLE);
            rvPendingRequests.setVisibility(View.VISIBLE);
        }
    }

    private void loadFriends(String query) {
        List<User> list = friendRepository.getFriendsList(currentUserId, query);
        friendsList.clear();
        friendsList.addAll(list);
        friendsAdapter.notifyDataSetChanged();
    }

    @Override
    protected void onResume() {
        super.onResume();
        loadData();
    }

    @Override
    public boolean onSupportNavigateUp() {
        finish();
        return true;
    }

    private interface OnRequestActionListener {
        void onAccept(FriendRepository.FriendRequestItem item);
        void onDecline(FriendRepository.FriendRequestItem item);
    }

    private interface OnSentRequestActionListener {
        void onCancel(FriendRepository.FriendRequestItem item);
    }

    private interface OnFriendActionListener {
        void onMessageFriend(User friend);
    }

    /**
     * Affiche une boîte de dialogue contenant la liste des demandes d'amis envoyées.
     */
    private void showSentRequestsDialog() {
        if (sentRequestsList.isEmpty()) {
            Toasty.info(this, getString(R.string.toast_no_sent_friend_requests), Toasty.LENGTH_SHORT).show();
            return;
        }
        RecyclerView rvDialog = new RecyclerView(this);
        rvDialog.setLayoutManager(new LinearLayoutManager(this));
        SentRequestsAdapter dialogAdapter = new SentRequestsAdapter(sentRequestsList, item -> {
            boolean canceled = friendRepository.cancelFriendRequest(currentUserId, item.receiverId);
            if (canceled) {
                Toasty.info(AmiActivity.this, getString(R.string.toast_request_canceled), Toasty.LENGTH_SHORT).show();
                loadData();
            } else {
                Toasty.error(AmiActivity.this, getString(R.string.toast_cancel_error), Toasty.LENGTH_SHORT).show();
            }
        });
        rvDialog.setAdapter(dialogAdapter);
        int padding = (int) (16 * getResources().getDisplayMetrics().density);
        rvDialog.setPadding(padding, padding, padding, padding);

        new AlertDialog.Builder(this)
                .setTitle(getString(R.string.sent_friend_requests_title))
                .setView(rvDialog)
                .setPositiveButton(android.R.string.ok, null)
                .show();
    }

    private static class PendingRequestsAdapter extends RecyclerView.Adapter<PendingRequestsAdapter.ViewHolder> {
        private final List<FriendRepository.FriendRequestItem> list;
        private final OnRequestActionListener listener;

        public PendingRequestsAdapter(List<FriendRepository.FriendRequestItem> list, OnRequestActionListener listener) {
            this.list = list;
            this.listener = listener;
        }

        @NonNull
        @Override
        public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            View v = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_friend, parent, false);
            return new ViewHolder(v);
        }

        @Override
        public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
            FriendRepository.FriendRequestItem item = list.get(position);
            holder.tvFriendName.setText(item.senderName != null ? item.senderName : holder.itemView.getContext().getString(R.string.default_user));
            ImageUtils.loadProfileImage(holder.itemView.getContext(), item.senderProfileImage, holder.imgFriendAvatar);

            View.OnClickListener profileClickListener = v -> {
                Intent intent = new Intent(v.getContext(), UserPageActivity.class);
                intent.putExtra("user_id", item.senderId);
                intent.putExtra("user_name", item.senderName);
                intent.putExtra("user_profile_image", item.senderProfileImage);
                v.getContext().startActivity(intent);
            };

            holder.imgFriendAvatar.setOnClickListener(profileClickListener);
            holder.tvFriendName.setOnClickListener(profileClickListener);

            holder.btnAccept.setVisibility(View.VISIBLE);
            holder.btnDecline.setVisibility(View.VISIBLE);
            holder.btnRemoveFriend.setVisibility(View.GONE);

            holder.btnAccept.setOnClickListener(v -> {
                if (listener != null) listener.onAccept(item);
            });
            holder.btnDecline.setOnClickListener(v -> {
                if (listener != null) listener.onDecline(item);
            });
        }

        @Override
        public int getItemCount() {
            return list.size();
        }

        static class ViewHolder extends RecyclerView.ViewHolder {
            ImageView imgFriendAvatar;
            TextView tvFriendName;
            Button btnAccept, btnDecline, btnRemoveFriend;

            public ViewHolder(@NonNull View itemView) {
                super(itemView);
                imgFriendAvatar = itemView.findViewById(R.id.imgFriendAvatar);
                tvFriendName = itemView.findViewById(R.id.tvFriendName);
                btnAccept = itemView.findViewById(R.id.btnAcceptRequest);
                btnDecline = itemView.findViewById(R.id.btnDeclineRequest);
                btnRemoveFriend = itemView.findViewById(R.id.btnRemoveFriend);
            }
        }
    }

    private static class SentRequestsAdapter extends RecyclerView.Adapter<SentRequestsAdapter.ViewHolder> {
        private final List<FriendRepository.FriendRequestItem> list;
        private final OnSentRequestActionListener listener;

        public SentRequestsAdapter(List<FriendRepository.FriendRequestItem> list, OnSentRequestActionListener listener) {
            this.list = list;
            this.listener = listener;
        }

        @NonNull
        @Override
        public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            View v = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_friend_suggestion_card, parent, false);
            return new ViewHolder(v);
        }

        @Override
        public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
            FriendRepository.FriendRequestItem item = list.get(position);
            UserRepository uRepo = new UserRepository(holder.itemView.getContext());
            User receiverUser = uRepo.getUserById(item.receiverId);
            String name = receiverUser != null && receiverUser.getName() != null ? receiverUser.getName() : holder.itemView.getContext().getString(R.string.default_user);
            String avatar = receiverUser != null ? receiverUser.getProfileImage() : null;

            holder.tvUserSearchName.setText(name);
            ImageUtils.loadProfileImage(holder.itemView.getContext(), avatar, holder.imgUserSearchAvatar);

            View.OnClickListener profileClickListener = v -> {
                Intent intent = new Intent(v.getContext(), UserPageActivity.class);
                intent.putExtra("user_id", item.receiverId);
                intent.putExtra("user_name", name);
                intent.putExtra("user_profile_image", avatar);
                v.getContext().startActivity(intent);
            };

            holder.imgUserSearchAvatar.setOnClickListener(profileClickListener);
            holder.tvUserSearchName.setOnClickListener(profileClickListener);

            holder.btnAddFriend.setText(R.string.cancel);
            holder.btnAddFriend.setBackgroundTintList(android.content.res.ColorStateList.valueOf(ContextCompat.getColor(holder.itemView.getContext(), R.color.color_dark_red)));
            holder.btnAddFriend.setTextColor(android.graphics.Color.WHITE);
            holder.btnAddFriend.setOnClickListener(v -> {
                if (listener != null) listener.onCancel(item);
            });

            if (holder.btnCancelRequest != null) {
                holder.btnCancelRequest.setVisibility(View.GONE);
            }
        }

        @Override
        public int getItemCount() {
            return list.size();
        }

        static class ViewHolder extends RecyclerView.ViewHolder {
            ImageView imgUserSearchAvatar;
            TextView tvUserSearchName;
            Button btnAddFriend;
            Button btnCancelRequest;

            public ViewHolder(@NonNull View itemView) {
                super(itemView);
                imgUserSearchAvatar = itemView.findViewById(R.id.imgUserSearchAvatar);
                tvUserSearchName = itemView.findViewById(R.id.tvUserSearchName);
                btnAddFriend = itemView.findViewById(R.id.btnAddFriend);
                btnCancelRequest = itemView.findViewById(R.id.btnCancelRequest);
            }
        }
    }

    private static class FriendsListAdapter extends RecyclerView.Adapter<FriendsListAdapter.ViewHolder> {
        private final List<User> list;
        private final OnFriendActionListener listener;

        public FriendsListAdapter(List<User> list, OnFriendActionListener listener) {
            this.list = list;
            this.listener = listener;
        }

        @NonNull
        @Override
        public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            View v = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_friend, parent, false);
            return new ViewHolder(v);
        }

        @Override
        public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
            User user = list.get(position);
            holder.tvFriendName.setText(user.getName() != null ? user.getName() : holder.itemView.getContext().getString(R.string.friend_default_name));
            ImageUtils.loadProfileImage(holder.itemView.getContext(), user.getProfileImage(), holder.imgFriendAvatar);

            View.OnClickListener profileClickListener = v -> {
                Intent intent = new Intent(v.getContext(), UserPageActivity.class);
                intent.putExtra("user_id", user.getId());
                intent.putExtra("user_name", user.getName());
                intent.putExtra("user_profile_image", user.getProfileImage());
                v.getContext().startActivity(intent);
            };

            holder.imgFriendAvatar.setOnClickListener(profileClickListener);
            holder.tvFriendName.setOnClickListener(profileClickListener);

            holder.btnAccept.setVisibility(View.GONE);
            holder.btnDecline.setVisibility(View.GONE);
            holder.btnRemoveFriend.setVisibility(View.VISIBLE);

            holder.btnRemoveFriend.setOnClickListener(v -> {
                if (listener != null) listener.onMessageFriend(user);
            });
        }

        @Override
        public int getItemCount() {
            return list.size();
        }

        static class ViewHolder extends RecyclerView.ViewHolder {
            ImageView imgFriendAvatar;
            TextView tvFriendName;
            Button btnAccept, btnDecline, btnRemoveFriend;

            public ViewHolder(@NonNull View itemView) {
                super(itemView);
                imgFriendAvatar = itemView.findViewById(R.id.imgFriendAvatar);
                tvFriendName = itemView.findViewById(R.id.tvFriendName);
                btnAccept = itemView.findViewById(R.id.btnAcceptRequest);
                btnDecline = itemView.findViewById(R.id.btnDeclineRequest);
                btnRemoveFriend = itemView.findViewById(R.id.btnRemoveFriend);
            }
        }
    }

}

