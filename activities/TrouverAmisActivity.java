package td.teladoum.baobab.activities;

import android.content.Intent;
import android.graphics.Color;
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
import td.teladoum.baobab.helpers.ContactSyncHelper;
import td.teladoum.baobab.models.User;
import td.teladoum.baobab.repositories.FriendRepository;
import td.teladoum.baobab.repositories.UserRepository;
import td.teladoum.baobab.utils.ImageUtils;
import td.teladoum.baobab.utils.SessionManager;

/**
 * Activité de recherche d'amis.
 * Permet de rechercher des utilisateurs par nom ou email et de leur envoyer une demande d'ami.
 */
public class TrouverAmisActivity extends AppCompatActivity {

    private EditText etSearchUsersToBefriend;
    private RecyclerView rvUsersToBefriend;
    private android.widget.LinearLayout llSuggestions;
    private RecyclerView rvSuggestions;

    private FriendRepository friendRepository;
    private SessionManager sessionManager;
    private int currentUserId;

    private UserSearchAdapter adapter;
    private SuggestionsAdapter suggestionsAdapter;
    private final List<FriendRepository.UserSearchItem> userList = new ArrayList<>();
    private final List<FriendRepository.UserSearchItem> suggestionsList = new ArrayList<>();

    /**
     * Point d'entrée de l'activité de recherche d'amis : initialisation des vues,
     * configuration des RecyclerViews et chargement des suggestions.
     */
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        //   androidx.activity.EdgeToEdge.enable(this);
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_trouver_amis);

        td.teladoum.baobab.utils.WindowUtils.setupEdgeToEdge(this);

        WindowInsetsControllerCompat controller = WindowCompat.getInsetsController(getWindow(), getWindow().getDecorView());
        if (controller != null) {
            // true = icônes sombres (pour fond clair), false = icônes blanches (pour fond sombre)
            controller.setAppearanceLightStatusBars(true);
            controller.setAppearanceLightNavigationBars(true);
        }

        Toolbar toolbar = findViewById(R.id.toolbarTrouverAmis);
        setSupportActionBar(toolbar);
        if (getSupportActionBar() != null) {
            getSupportActionBar().setDisplayHomeAsUpEnabled(true);
        }

        friendRepository = new FriendRepository(this);
        sessionManager = new SessionManager(this);
        currentUserId = sessionManager.getUserId();

        etSearchUsersToBefriend = findViewById(R.id.etSearchUsersToBefriend);
        Button btnSyncPhonebookContacts = findViewById(R.id.btnSyncPhonebookContacts);
        if (btnSyncPhonebookContacts != null) {
            btnSyncPhonebookContacts.setOnClickListener(v -> checkAndSyncContacts());
        }
        rvUsersToBefriend = findViewById(R.id.rvUsersToBefriend);

        rvUsersToBefriend.setLayoutManager(new LinearLayoutManager(this));
        adapter = new UserSearchAdapter(userList, new OnUserSearchActionListener() {
            @Override
            public void onAddClick(FriendRepository.UserSearchItem item) {
                boolean sent = friendRepository.sendFriendRequest(currentUserId, item.userId);
                if (sent) {
                    Toasty.success(TrouverAmisActivity.this, getString(R.string.friend_invitation_sent_toast), Toasty.LENGTH_SHORT).show();
                    item.requestSent = true;
                    adapter.notifyDataSetChanged();
                } else {
                    Toasty.error(TrouverAmisActivity.this, getString(R.string.friend_send_error_toast), Toasty.LENGTH_SHORT).show();
                }
            }

            @Override
            public void onCancelClick(FriendRepository.UserSearchItem item) {
                boolean canceled = friendRepository.cancelFriendRequest(currentUserId, item.userId);
                if (canceled) {
                    Toasty.info(TrouverAmisActivity.this, getString(R.string.friend_request_canceled_toast), Toasty.LENGTH_SHORT).show();
                    item.requestSent = false;
                    adapter.notifyDataSetChanged();
                } else {
                    Toasty.error(TrouverAmisActivity.this, getString(R.string.friend_cancel_error_toast), Toasty.LENGTH_SHORT).show();
                }
            }
        });
        rvUsersToBefriend.setAdapter(adapter);

        llSuggestions = findViewById(R.id.ll_sugestions);
        rvSuggestions = findViewById(R.id.rvSuggestions);

        if (rvSuggestions != null) {
            rvSuggestions.setLayoutManager(new LinearLayoutManager(this, LinearLayoutManager.HORIZONTAL, false));
            rvSuggestions.setHasFixedSize(true);
            suggestionsAdapter = new SuggestionsAdapter(suggestionsList, new OnSuggestionActionListener() {
                @Override
                public void onAddClick(FriendRepository.UserSearchItem item) {
                    boolean sent = friendRepository.sendFriendRequest(currentUserId, item.userId);
                    if (sent) {
                        Toasty.success(TrouverAmisActivity.this, getString(R.string.friend_invitation_sent_toast), Toasty.LENGTH_SHORT).show();
                        item.requestSent = true;
                        suggestionsAdapter.notifyDataSetChanged();
                    } else {
                        Toasty.error(TrouverAmisActivity.this, getString(R.string.friend_send_error_toast), Toasty.LENGTH_SHORT).show();
                    }
                }

                @Override
                public void onCancelClick(FriendRepository.UserSearchItem item) {
                    boolean canceled = friendRepository.cancelFriendRequest(currentUserId, item.userId);
                    if (canceled) {
                        Toasty.info(TrouverAmisActivity.this, getString(R.string.friend_request_canceled_toast), Toasty.LENGTH_SHORT).show();
                        item.requestSent = false;
                        suggestionsAdapter.notifyDataSetChanged();
                    } else {
                        Toasty.error(TrouverAmisActivity.this, getString(R.string.friend_cancel_error_toast), Toasty.LENGTH_SHORT).show();
                    }
                }
            });
            rvSuggestions.setAdapter(suggestionsAdapter);
        }

        etSearchUsersToBefriend.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {}

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
                searchUsers(s.toString());
            }

            @Override
            public void afterTextChanged(Editable s) {}
        });

        UserRepository userRepo = new UserRepository(this);
        userRepo.syncAllUsersFromCloud(() -> {
            FriendRepository.syncFriendDataFromCloud(() -> {
                searchUsers("");
            });
        });
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (etSearchUsersToBefriend != null) {
            searchUsers(etSearchUsersToBefriend.getText().toString());
        } else {
            searchUsers("");
        }
        loadSuggestions();
    }

    /**
     * Charge les suggestions d'amis aléatoires ou basées sur des affinités pour l'utilisateur.
     */
    private void loadSuggestions() {
        if (friendRepository == null || rvSuggestions == null) return;
        List<FriendRepository.UserSearchItem> suggestions = friendRepository.getRandomSuggestions(currentUserId, 10);
        suggestionsList.clear();
        suggestionsList.addAll(suggestions);
        if (suggestionsAdapter != null) suggestionsAdapter.notifyDataSetChanged();

        if (suggestions.isEmpty()) {
            if (llSuggestions != null) llSuggestions.setVisibility(View.GONE);
        } else {
            if (llSuggestions != null) llSuggestions.setVisibility(View.VISIBLE);
        }
    }

    /**
     * Vérifie et demande la permission d'accéder aux contacts du carnet d'adresses du téléphone.
     */
    private void checkAndSyncContacts() {
        if (checkSelfPermission(android.Manifest.permission.READ_CONTACTS) != android.content.pm.PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{android.Manifest.permission.READ_CONTACTS}, 105);
        } else {
            loadAndDisplayPhonebookContacts();
        }
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, @NonNull String[] permissions, @NonNull int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode == 105) {
            if (grantResults.length > 0 && grantResults[0] == android.content.pm.PackageManager.PERMISSION_GRANTED) {
                loadAndDisplayPhonebookContacts();
            } else {
                Toasty.warning(this, getString(R.string.permission_contacts_denied_toast), Toasty.LENGTH_SHORT).show();
            }
        }
    }

    /**
     * Charge et analyse les contacts du téléphone pour suggérer les utilisateurs inscrits sur l'application.
     */
    private void loadAndDisplayPhonebookContacts() {
        List<ContactSyncHelper.PhoneContactItem> matchedList = ContactSyncHelper.matchContactsWithAppUsers(this, currentUserId);
        if (matchedList.isEmpty()) {
            Toasty.info(this, getString(R.string.contacts_none_found_toast), android.widget.Toast.LENGTH_SHORT).show();
            return;
        }

        List<ContactSyncHelper.PhoneContactItem> appContacts = new ArrayList<>();
        List<ContactSyncHelper.PhoneContactItem> otherContacts = new ArrayList<>();

        for (ContactSyncHelper.PhoneContactItem c : matchedList) {
            if (c.isRegisteredOnApp && c.matchedUser != null) {
                appContacts.add(c);
            } else {
                otherContacts.add(c);
            }
        }

        List<String> displayTitles = new ArrayList<>();
        List<ContactSyncHelper.PhoneContactItem> combinedList = new ArrayList<>();

        for (ContactSyncHelper.PhoneContactItem c : appContacts) {
            displayTitles.add("🟢 " + c.contactName + getString(R.string.contact_on_app_suffix));
            combinedList.add(c);
        }

        for (ContactSyncHelper.PhoneContactItem c : otherContacts) {
            displayTitles.add("✉️ " + c.contactName + " (" + c.phoneNumber + ")");
            combinedList.add(c);
        }

        new androidx.appcompat.app.AlertDialog.Builder(this)
                .setTitle(getString(R.string.contacts_dialog_title_format, matchedList.size()))
                .setItems(displayTitles.toArray(new String[0]), (dialog, which) -> {
                    ContactSyncHelper.PhoneContactItem selected = combinedList.get(which);
                    if (selected.isRegisteredOnApp && selected.matchedUser != null) {
                        User u = selected.matchedUser;
                        String[] actions = {getString(R.string.contact_action_chat), getString(R.string.contact_action_call), getString(R.string.contact_action_view_profile), getString(R.string.contact_action_add_friend)};
                        new androidx.appcompat.app.AlertDialog.Builder(this)
                                .setTitle(selected.contactName)
                                .setItems(actions, (dialog2, whichAction) -> {
                                    if (whichAction == 0) {
                                        td.teladoum.baobab.repositories.ConversationRepository convRepo = new td.teladoum.baobab.repositories.ConversationRepository(this);
                                        int convId = convRepo.createConversationIfNotExists(currentUserId, u.getId());
                                        Intent intent = new Intent(TrouverAmisActivity.this, ChatActivity.class);
                                        intent.putExtra("conversation_id", convId);
                                        intent.putExtra("receiver_id", u.getId());
                                        intent.putExtra("receiver_name", u.getName());
                                        intent.putExtra("receiver_profile_image", u.getProfileImage());
                                        startActivity(intent);
                                    } else if (whichAction == 1) {
                                        Toasty.info(TrouverAmisActivity.this, getString(R.string.callback_config_toast), Toasty.LENGTH_SHORT).show();
                                    } else if (whichAction == 2) {
                                        Intent intent = new Intent(TrouverAmisActivity.this, UserPageActivity.class);
                                        intent.putExtra("user_id", u.getId());
                                        startActivity(intent);
                                    } else if (whichAction == 3) {
                                        friendRepository.sendFriendRequest(currentUserId, u.getId());
                                        Toasty.success(TrouverAmisActivity.this, getString(R.string.friend_invitation_sent_to_format, u.getName()), Toasty.LENGTH_SHORT).show();
                                    }
                                })
                                .show();
                    } else {
                        new androidx.appcompat.app.AlertDialog.Builder(this)
                                .setTitle(getString(R.string.contact_invite_title_format, selected.contactName))
                                .setMessage(getString(R.string.contact_not_registered_msg))
                                .setPositiveButton(getString(R.string.contact_btn_invite), (dialog2, which2) -> {
                                    try {
                                        Intent sendIntent = new Intent(Intent.ACTION_SEND);
                                        sendIntent.setType("text/plain");
                                        sendIntent.putExtra(Intent.EXTRA_TEXT, getString(R.string.contact_invite_sms_format, getPackageName()));
                                        startActivity(Intent.createChooser(sendIntent, getString(R.string.share_via)));
                                    } catch (Exception e) {
                                        Toasty.error(TrouverAmisActivity.this, getString(R.string.contact_invite_error_toast), Toasty.LENGTH_SHORT).show();
                                    }
                                })
                                .setNegativeButton(android.R.string.cancel, null)
                                .show();
                    }
                })
                .setNegativeButton(R.string.close, null)
                .show();
    }

    /**
     * Effectue une recherche d'utilisateurs par nom ou identifiant dans la base de données.
     */
    private void searchUsers(String query) {
        List<FriendRepository.UserSearchItem> results = friendRepository.searchUsersToBefriend(currentUserId, query);
        userList.clear();
        userList.addAll(results);
        adapter.notifyDataSetChanged();
    }

    @Override
    public boolean onSupportNavigateUp() {
        finish();
        return true;
    }

    private interface OnUserSearchActionListener {
        void onAddClick(FriendRepository.UserSearchItem item);
        void onCancelClick(FriendRepository.UserSearchItem item);
    }

    private static class UserSearchAdapter extends RecyclerView.Adapter<UserSearchAdapter.ViewHolder> {
        private final List<FriendRepository.UserSearchItem> list;
        private final OnUserSearchActionListener listener;

        public UserSearchAdapter(List<FriendRepository.UserSearchItem> list, OnUserSearchActionListener listener) {
            this.list = list;
            this.listener = listener;
        }

        @NonNull
        @Override
        public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            View v = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_user_search, parent, false);
            return new ViewHolder(v);
        }

        @Override
        public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
            FriendRepository.UserSearchItem item = list.get(position);

            holder.tvUserSearchName.setText(item.name != null ? item.name : holder.itemView.getContext().getString(R.string.default_user_name));

            String avatarUrl = item.profileImage;
            if (avatarUrl == null || avatarUrl.trim().isEmpty()) {
                UserRepository uRepo = new UserRepository(holder.itemView.getContext());
                User u = uRepo.getUserById(item.userId);
                if (u != null && u.getProfileImage() != null && !u.getProfileImage().trim().isEmpty()) {
                    avatarUrl = u.getProfileImage();
                }
            }
            ImageUtils.loadProfileImage(holder.itemView.getContext(), avatarUrl, holder.imgUserSearchAvatar);

            View.OnClickListener profileClickListener = v -> {
                Intent intent = new Intent(v.getContext(), UserPageActivity.class);
                intent.putExtra("user_id", item.userId);
                intent.putExtra("user_name", item.name);
                intent.putExtra("user_profile_image", item.profileImage);
                v.getContext().startActivity(intent);
            };

            holder.imgUserSearchAvatar.setOnClickListener(profileClickListener);
            holder.tvUserSearchName.setOnClickListener(profileClickListener);

            FriendRepository friendRepo = new FriendRepository(holder.itemView.getContext());
            SessionManager sessionManager = new SessionManager(holder.itemView.getContext());
            int currentUserId = sessionManager.getUserId();
            FriendRepository.FriendRequestItem incomingReq = friendRepo.getIncomingRequestFromUser(currentUserId, item.userId);

            boolean isAlreadyFriend = item.isFriend || friendRepo.isFriend(currentUserId, item.userId);

            if (incomingReq != null) {
                holder.btnAddFriend.setText(R.string.accept);
                holder.btnAddFriend.setEnabled(true);
                holder.btnAddFriend.setTextColor(Color.WHITE);
                holder.btnAddFriend.setVisibility(View.VISIBLE);
                holder.btnAddFriend.setOnClickListener(v -> {
                    friendRepo.acceptFriendRequest(incomingReq.requestId, incomingReq.senderId, incomingReq.receiverId);
                    Toasty.success(holder.itemView.getContext(), holder.itemView.getContext().getString(R.string.toast_request_accepted), android.widget.Toast.LENGTH_SHORT).show();
                    item.isFriend = true;
                    notifyItemChanged(position);
                });
                if (holder.btnCancelRequest != null) {
                    holder.btnCancelRequest.setText(R.string.decline);
                    holder.btnCancelRequest.setVisibility(View.VISIBLE);
                    holder.btnCancelRequest.setOnClickListener(v -> {
                        friendRepo.declineFriendRequest(incomingReq.requestId);
                        Toasty.info(holder.itemView.getContext(), holder.itemView.getContext().getString(R.string.toast_request_declined), android.widget.Toast.LENGTH_SHORT).show();
                        notifyItemChanged(position);
                    });
                }
            } else if (isAlreadyFriend) {
                holder.btnAddFriend.setText(R.string.already_friends);
                holder.btnAddFriend.setEnabled(false);
                holder.btnAddFriend.setTextColor(Color.GRAY);
                holder.btnAddFriend.setVisibility(View.VISIBLE);
                if (holder.btnCancelRequest != null) holder.btnCancelRequest.setVisibility(View.GONE);
            } else if (item.requestSent) {
                holder.btnAddFriend.setText(R.string.friend_request_sent);
                holder.btnAddFriend.setEnabled(false);
                holder.btnAddFriend.setTextColor(ContextCompat.getColor(holder.itemView.getContext(), R.color.color_green_action));
                holder.btnAddFriend.setVisibility(View.VISIBLE);

                if (holder.btnCancelRequest != null) {
                    holder.btnCancelRequest.setText(R.string.cancel);
                    holder.btnCancelRequest.setVisibility(View.VISIBLE);
                    holder.btnCancelRequest.setOnClickListener(v -> {
                        if (listener != null) {
                            listener.onCancelClick(item);
                        }
                    });
                }
            } else {
                holder.btnAddFriend.setText(R.string.add);
                holder.btnAddFriend.setEnabled(true);
                holder.btnAddFriend.setTextColor(Color.WHITE);
                holder.btnAddFriend.setVisibility(View.VISIBLE);
                holder.btnAddFriend.setOnClickListener(v -> {
                    if (listener != null) {
                        listener.onAddClick(item);
                    }
                });
                if (holder.btnCancelRequest != null) holder.btnCancelRequest.setVisibility(View.GONE);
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

    private interface OnSuggestionActionListener {
        void onAddClick(FriendRepository.UserSearchItem item);
        void onCancelClick(FriendRepository.UserSearchItem item);
    }

    private static class SuggestionsAdapter extends RecyclerView.Adapter<SuggestionsAdapter.ViewHolder> {
        private final List<FriendRepository.UserSearchItem> list;
        private final OnSuggestionActionListener listener;

        public SuggestionsAdapter(List<FriendRepository.UserSearchItem> list, OnSuggestionActionListener listener) {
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
            FriendRepository.UserSearchItem item = list.get(position);
            holder.tvUserSearchName.setText(item.name != null ? item.name : holder.itemView.getContext().getString(R.string.default_user));

            String avatarUrl = item.profileImage;
            if (avatarUrl == null || avatarUrl.trim().isEmpty()) {
                UserRepository uRepo = new UserRepository(holder.itemView.getContext());
                User u = uRepo.getUserById(item.userId);
                if (u != null && u.getProfileImage() != null && !u.getProfileImage().trim().isEmpty()) {
                    avatarUrl = u.getProfileImage();
                }
            }
            ImageUtils.loadProfileImage(holder.itemView.getContext(), avatarUrl, holder.imgUserSearchAvatar);

            View.OnClickListener profileClickListener = v -> {
                Intent intent = new Intent(v.getContext(), UserPageActivity.class);
                intent.putExtra("user_id", item.userId);
                intent.putExtra("user_name", item.name);
                intent.putExtra("user_profile_image", item.profileImage);
                v.getContext().startActivity(intent);
            };

            holder.imgUserSearchAvatar.setOnClickListener(profileClickListener);
            holder.tvUserSearchName.setOnClickListener(profileClickListener);

            FriendRepository friendRepo = new FriendRepository(holder.itemView.getContext());
            SessionManager sessionManager = new SessionManager(holder.itemView.getContext());
            int currentUserId = sessionManager.getUserId();
            FriendRepository.FriendRequestItem incomingReq = friendRepo.getIncomingRequestFromUser(currentUserId, item.userId);
            boolean isAlreadyFriend = item.isFriend || friendRepo.isFriend(currentUserId, item.userId);

            if (incomingReq != null) {
                holder.btnAddFriend.setText(R.string.accept);
                holder.btnAddFriend.setEnabled(true);
                holder.btnAddFriend.setTextColor(Color.WHITE);
                holder.btnAddFriend.setOnClickListener(v -> {
                    friendRepo.acceptFriendRequest(incomingReq.requestId, incomingReq.senderId, incomingReq.receiverId);
                    Toasty.success(holder.itemView.getContext(), holder.itemView.getContext().getString(R.string.toast_request_accepted), android.widget.Toast.LENGTH_SHORT).show();
                    list.remove(position);
                    notifyItemRemoved(position);
                });
                if (holder.btnCancelRequest != null) {
                    holder.btnCancelRequest.setText(R.string.decline);
                    holder.btnCancelRequest.setVisibility(View.VISIBLE);
                    holder.btnCancelRequest.setOnClickListener(v -> {
                        friendRepo.declineFriendRequest(incomingReq.requestId);
                        Toasty.info(holder.itemView.getContext(), holder.itemView.getContext().getString(R.string.toast_request_declined), android.widget.Toast.LENGTH_SHORT).show();
                        list.remove(position);
                        notifyItemRemoved(position);
                    });
                }
            } else if (isAlreadyFriend) {
                holder.btnAddFriend.setText(R.string.already_friends);
                holder.btnAddFriend.setEnabled(false);
                holder.btnAddFriend.setTextColor(Color.GRAY);
                if (holder.btnCancelRequest != null) holder.btnCancelRequest.setVisibility(View.GONE);
            } else if (item.requestSent) {
                holder.btnAddFriend.setText(R.string.cancel);
                holder.btnAddFriend.setEnabled(true);
                holder.btnAddFriend.setTextColor(Color.RED);
                holder.btnAddFriend.setOnClickListener(v -> {
                    if (listener != null) listener.onCancelClick(item);
                });
                if (holder.btnCancelRequest != null) holder.btnCancelRequest.setVisibility(View.GONE);
            } else {
                holder.btnAddFriend.setText(R.string.add);
                holder.btnAddFriend.setEnabled(true);
                holder.btnAddFriend.setTextColor(Color.WHITE);
                holder.btnAddFriend.setOnClickListener(v -> {
                    if (listener != null) listener.onAddClick(item);
                });
                if (holder.btnCancelRequest != null) holder.btnCancelRequest.setVisibility(View.GONE);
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
}

