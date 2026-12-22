package td.teladoum.baobab.activities;

import android.Manifest;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.os.Build;
import android.os.Bundle;
import android.text.InputType;
import android.view.LayoutInflater;
import android.view.Menu;
import android.view.MenuItem;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.view.ActionMode;
import androidx.appcompat.widget.SearchView;
import androidx.appcompat.widget.Toolbar;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsControllerCompat;
import androidx.recyclerview.widget.DefaultItemAnimator;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.floatingactionbutton.FloatingActionButton;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

import es.dmoral.toasty.Toasty;
import td.teladoum.baobab.R;
import td.teladoum.baobab.adapters.ConversationAdapter;
import td.teladoum.baobab.helpers.BiometricHelper;
import td.teladoum.baobab.models.ConversationItem;
import td.teladoum.baobab.models.User;
import td.teladoum.baobab.repositories.ConversationRepository;
import td.teladoum.baobab.repositories.UserRepository;
import td.teladoum.baobab.utils.ImageUtils;
import td.teladoum.baobab.utils.SessionManager;

/**
 * Activité principale gérant la liste des discussions/conversations.
 * Intègre la recherche, la suppression groupée (ActionMode), l'état vide avec invitation à discuter,
 * la protection des discussions privées par Empreinte biométrique ou Code PIN, et le rafraîchissement automatique.
 */
public class MessageActivity extends AppCompatActivity {

    private RecyclerView rvConversations;
    private View layoutEmptyState;
    private Button btnStartDiscussion;

    private UserRepository userRepository;
    private ConversationRepository conversationRepository;
    private SessionManager sessionManager;

    private final List<com.google.firebase.database.DatabaseReference> activeTypingRefs = new ArrayList<>();
    private final List<com.google.firebase.database.ValueEventListener> activeTypingListeners = new ArrayList<>();

    private void clearTypingListeners() {
        for (int i = 0; i < activeTypingRefs.size(); i++) {
            if (i < activeTypingListeners.size()) {
                activeTypingRefs.get(i).removeEventListener(activeTypingListeners.get(i));
            }
        }
        activeTypingRefs.clear();
        activeTypingListeners.clear();
    }

    private ConversationAdapter adapter;

    private final List<ConversationItem> conversationList = new ArrayList<>();
    private final List<ConversationItem> fullConversationList = new ArrayList<>();

    private String currentSearchQuery = "";
    private boolean conversationsLoaded = false;

    private ActionMode actionMode;

    /**
     * Point d'entrée de l'activité de messagerie : initialisation des vues,
     * du RecyclerView, des adaptateurs et chargement des conversations.
     */
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        //   androidx.activity.EdgeToEdge.enable(this);
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_message);

        td.teladoum.baobab.utils.WindowUtils.setupEdgeToEdge(this);

        WindowInsetsControllerCompat controller = WindowCompat.getInsetsController(getWindow(), getWindow().getDecorView());
        if (controller != null) {
            // true = icônes sombres (pour fond clair), false = icônes blanches (pour fond sombre)
            controller.setAppearanceLightStatusBars(true);
            controller.setAppearanceLightNavigationBars(true);
        }

        Toolbar toolbar = findViewById(R.id.toolbar);
        setSupportActionBar(toolbar);
        if (getSupportActionBar() != null) {
            getSupportActionBar().setDisplayHomeAsUpEnabled(true);
            getSupportActionBar().setDisplayShowTitleEnabled(false);
        }

        rvConversations = findViewById(R.id.rvConversations);
        layoutEmptyState = findViewById(R.id.layoutEmptyState);
        btnStartDiscussion = findViewById(R.id.btnStartDiscussion);
        FloatingActionButton fabNewConversation = findViewById(R.id.fabNewConversation);

        if (btnStartDiscussion != null) {
            btnStartDiscussion.setOnClickListener(v -> showUserSelectionDialog());
        }

        sessionManager = new SessionManager(this);

        if (!sessionManager.isLoggedIn()) {
            startActivity(new Intent(MessageActivity.this, LoginActivity.class));
            finish();
            return;
        }

        userRepository = new UserRepository(this);
        conversationRepository = new ConversationRepository(this);

        checkPermissions();
        setupRecyclerView();
        setupAdapter();

        fabNewConversation.setOnClickListener(v -> showUserSelectionDialog());

        if (!conversationsLoaded && sessionManager != null && conversationRepository != null) {
            conversationsLoaded = true;
            conversationRepository.syncConversationsFromCloud(sessionManager.getUserId(), this::loadConversations);
        }
        loadConversations();
    }

    /**
     * Vérifie et demande les permissions nécessaires à l'application (notifications).
     */
    private void checkPermissions() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
                requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS}, 101);
            }
        }
    }

    /**
     * Configure le RecyclerView pour l'affichage de la liste des conversations.
     */
    private void setupRecyclerView() {
        rvConversations.setLayoutManager(new LinearLayoutManager(this));
        rvConversations.setHasFixedSize(true);
        rvConversations.setItemAnimator(new DefaultItemAnimator());
    }

    /**
     * Configure l'adaptateur (ConversationAdapter) avec les actions de clic, appui long et suppression.
     */
    private void setupAdapter() {
        adapter = new ConversationAdapter(
                conversationList,
                conversation -> openConversationWithCheck(conversation),
                conversation -> showConversationOptionsDialog(conversation)
        );

        adapter.setOnSelectionChangedListener(count -> {
            if (actionMode != null) {
                actionMode.setTitle(getString(R.string.selection_count_format, count));
            }
        });

        rvConversations.setAdapter(adapter);
    }

    /**
     * Ouvre une conversation en vérifiant au préalable si elle est protégée par un code PIN ou biométrie.
     */
    private void openConversationWithCheck(ConversationItem conversation) {
        if (conversation.isPrivate()) {
            if (!sessionManager.hasPrivatePin()) {
                showSetPinDialog(() -> openChatActivity(conversation));
            } else {
                verifyBiometricOrPin(() -> openChatActivity(conversation));
            }
        } else {
            openChatActivity(conversation);
        }
    }

    private void openChatActivity(ConversationItem conversation) {
        Intent intent = new Intent(MessageActivity.this, ChatActivity.class);
        intent.putExtra("conversation_id", conversation.getConversationId());
        intent.putExtra("receiver_id", conversation.getOtherUserId());
        intent.putExtra("receiver_name", conversation.getUserName());
        intent.putExtra("receiver_profile_image", conversation.getProfileImage());
        startActivity(intent);
    }

    /**
     * Affiche la boîte de dialogue pour définir un code PIN de sécurité sur une conversation.
     */
    private void showSetPinDialog(Runnable onSuccess) {
        final EditText etPin = new EditText(this);
        etPin.setInputType(InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_VARIATION_PASSWORD);
        etPin.setHint(getString(R.string.pin_hint));

        new AlertDialog.Builder(this)
                .setTitle(getString(R.string.dialog_title_create_pin))
                .setMessage(getString(R.string.dialog_msg_create_pin))
                .setView(etPin)
                .setPositiveButton(getString(R.string.btn_save), (dialog, which) -> {
                    String pin = etPin.getText().toString().trim();
                    if (pin.length() < 4) {
                        Toasty.warning(this, getString(R.string.pin_error_length), Toasty.LENGTH_SHORT).show();
                    } else {
                        sessionManager.setPrivatePin(pin);
                        Toasty.success(this, getString(R.string.pin_configured_success), Toasty.LENGTH_SHORT).show();
                        if (onSuccess != null) {
                            onSuccess.run();
                        }
                    }
                })
                .setNegativeButton(getString(R.string.cancel), null)
                .show();
    }

    private void showVerifyPinDialog(Runnable onSuccess) {
        final EditText etPin = new EditText(this);
        etPin.setInputType(InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_VARIATION_PASSWORD);
        etPin.setHint(getString(R.string.pin_verify_hint));

        new AlertDialog.Builder(this)
                .setTitle(getString(R.string.dialog_title_pin_required))
                .setMessage(getString(R.string.dialog_msg_pin_required))
                .setView(etPin)
                .setPositiveButton(getString(R.string.validate_code), (dialog, which) -> {
                    String inputPin = etPin.getText().toString().trim();
                    if (inputPin.equals(sessionManager.getPrivatePin())) {
                        if (onSuccess != null) {
                            onSuccess.run();
                        }
                    } else {
                        Toasty.error(this, getString(R.string.pin_incorrect), Toasty.LENGTH_SHORT).show();
                    }
                })
                .setNegativeButton(getString(R.string.cancel), null)
                .show();
    }

    private void verifyBiometricOrPin(Runnable onSuccess) {
        if (BiometricHelper.canAuthenticate(this)) {
            BiometricHelper.showBiometricPrompt(
                    this,
                    onSuccess,
                    () -> showVerifyPinDialog(onSuccess)
            );
        } else {
            showVerifyPinDialog(onSuccess);
        }
    }

    private final ActionMode.Callback actionModeCallback = new ActionMode.Callback() {
        @Override
        public boolean onCreateActionMode(ActionMode mode, Menu menu) {
            menu.add(0, 1001, 0, "Tout sélectionner").setIcon(android.R.drawable.ic_menu_agenda).setShowAsAction(MenuItem.SHOW_AS_ACTION_ALWAYS);
            menu.add(0, 1002, 1, "Supprimer").setIcon(android.R.drawable.ic_menu_delete).setShowAsAction(MenuItem.SHOW_AS_ACTION_ALWAYS);
            return true;
        }

        @Override
        public boolean onPrepareActionMode(ActionMode mode, Menu menu) {
            return false;
        }

        @Override
        public boolean onActionItemClicked(ActionMode mode, MenuItem item) {
            int itemId = item.getItemId();
            if (itemId == 1001) {
                if (adapter != null) {
                    adapter.selectAll();
                }
                return true;
            } else if (itemId == 1002) {
                if (adapter != null && adapter.getSelectedCount() > 0) {
                    confirmAndBatchDelete();
                } else {
                    Toasty.warning(MessageActivity.this, "Aucune conversation sélectionnée", Toasty.LENGTH_SHORT).show();
                }
                return true;
            }
            return false;
        }

        @Override
        public void onDestroyActionMode(ActionMode mode) {
            if (adapter != null) {
                adapter.setSelectionMode(false);
            }
            actionMode = null;
        }
    };

    /**
     * Supprime par lots les conversations sélectionnées après confirmation.
     */
    private void confirmAndBatchDelete() {
        Set<Integer> selectedIds = adapter.getSelectedIds();
        int count = selectedIds.size();

        new AlertDialog.Builder(this)
                .setTitle(getString(R.string.dialog_title_bulk_delete))
                .setMessage(getString(R.string.dialog_msg_bulk_delete, count))
                .setPositiveButton("Supprimer", (dialog, which) -> {
                    for (int convId : selectedIds) {
                        conversationRepository.deleteConversation(convId);
                    }
                    if (actionMode != null) {
                        actionMode.finish();
                    }
                    Toasty.success(MessageActivity.this, count + " discussion(s) supprimée(s)", Toasty.LENGTH_SHORT).show();
                    loadConversations();
                })
                .setNegativeButton("Annuler", null)
                .show();
    }

    private void showConversationOptionsDialog(ConversationItem conversation) {
        String selectOption = "Sélection multiple pour suppression 🛑";
        String pinOption = conversation.isPrivate() ? "Déverrouiller / Retirer du mode privé 🔓" : "Protéger par code PIN (Rendre privée) 🔒";
        String pinTopOption = conversation.isPinned() ? "Désépingler de la liste 📌" : "Épingler en haut 📌";
        String deleteOption = "Supprimer la discussion 🗑️";

        String[] options = new String[]{selectOption, pinOption, pinTopOption, deleteOption};

        new AlertDialog.Builder(this)
                .setTitle(conversation.getUserName())
                .setItems(options, (dialog, which) -> {
                    if (which == 0) {
                        adapter.setSelectionMode(true);
                        adapter.toggleSelection(conversation.getConversationId());
                        actionMode = startSupportActionMode(actionModeCallback);
                        if (actionMode != null) {
                            actionMode.setTitle(getString(R.string.selection_count_format, adapter.getSelectedCount()));
                        }
                    } else if (which == 1) {
                        if (!conversation.isPrivate()) {
                            if (!sessionManager.hasPrivatePin()) {
                                showSetPinDialog(() -> {
                                    conversationRepository.setConversationPrivate(conversation.getConversationId(), true);
                                    Toasty.success(MessageActivity.this, "Conversation protégée par PIN 🔒", Toasty.LENGTH_SHORT).show();
                                    loadConversations();
                                });
                            } else {
                                conversationRepository.setConversationPrivate(conversation.getConversationId(), true);
                                Toasty.success(MessageActivity.this, "Conversation protégée par PIN 🔒", Toasty.LENGTH_SHORT).show();
                                loadConversations();
                            }
                        } else {
                            showVerifyPinDialog(() -> {
                                conversationRepository.setConversationPrivate(conversation.getConversationId(), false);
                                Toasty.info(MessageActivity.this, "Conversation retirée du mode privé 🔓", Toasty.LENGTH_SHORT).show();
                                loadConversations();
                            });
                        }
                    } else if (which == 2) {
                        boolean newPinned = !conversation.isPinned();
                        conversationRepository.setConversationPinned(conversation.getConversationId(), newPinned);
                        Toasty.info(MessageActivity.this, newPinned ? "Conversation épinglée 📌" : "Conversation désépinglée", Toasty.LENGTH_SHORT).show();
                        loadConversations();
                    } else if (which == 3) {
                        new AlertDialog.Builder(MessageActivity.this)
                                .setTitle(getString(R.string.dialog_title_delete_conversation))
                                .setMessage(getString(R.string.dialog_msg_delete_conversation_user, conversation.getUserName()))
                                .setPositiveButton("Supprimer", (d, w) -> {
                                    conversationRepository.deleteConversation(conversation.getConversationId());
                                    Toasty.success(MessageActivity.this, "Discussion supprimée", Toasty.LENGTH_SHORT).show();
                                    loadConversations();
                                })
                                .setNegativeButton("Annuler", null)
                                .show();
                    }
                })
                .show();
    }

    /**
     * Charge et synchronise la liste des conversations depuis la base de données.
     */
    private void loadConversations() {
        runOnUiThread(this::clearTypingListeners);
        new Thread(() -> {
            List<ConversationItem> newList = conversationRepository.getConversations(sessionManager.getUserId());

            for (ConversationItem item : newList) {
                if (userRepository != null) {
                    User u = userRepository.getUserById(item.getOtherUserId());
                    if (u != null) {
                        item.setOnline(u.isOnline());
                    }
                }

                com.google.firebase.database.DatabaseReference typingRef = com.google.firebase.database.FirebaseDatabase.getInstance()
                        .getReference("conversations")
                        .child(String.valueOf(item.getConversationId()))
                        .child("typing")
                        .child(String.valueOf(item.getOtherUserId()));

                com.google.firebase.database.ValueEventListener typingListener = new com.google.firebase.database.ValueEventListener() {
                    @Override
                    public void onDataChange(@NonNull com.google.firebase.database.DataSnapshot snapshot) {
                        Boolean isTyping = snapshot.getValue(Boolean.class);
                        item.setTyping(isTyping != null && isTyping);
                        runOnUiThread(() -> {
                            if (adapter != null) {
                                adapter.notifyDataSetChanged();
                            }
                        });
                    }

                    @Override
                    public void onCancelled(@NonNull com.google.firebase.database.DatabaseError error) {}
                };
                typingRef.addValueEventListener(typingListener);
                synchronized (activeTypingRefs) {
                    activeTypingRefs.add(typingRef);
                    activeTypingListeners.add(typingListener);
                }
            }

            runOnUiThread(() -> {
                if (isFinishing() || isDestroyed()) return;

                fullConversationList.clear();
                fullConversationList.addAll(newList);

                updateEmptyState();
                filterConversations(currentSearchQuery);
            });
        }).start();
    }

    private void updateEmptyState() {
        boolean isEmpty = fullConversationList.isEmpty();
        if (layoutEmptyState != null) {
            layoutEmptyState.setVisibility(isEmpty ? View.VISIBLE : View.GONE);
        }
        if (rvConversations != null) {
            rvConversations.setVisibility(isEmpty ? View.GONE : View.VISIBLE);
        }
        invalidateOptionsMenu();
    }

    /**
     * Filtre la liste des conversations selon le terme de recherche saisi par l'utilisateur.
     */
    private void filterConversations(String query) {
        currentSearchQuery = query;
        if (query == null || query.trim().isEmpty()) {
            adapter.updateData(fullConversationList);
            return;
        }

        String lowerQuery = query.toLowerCase().trim();
        List<ConversationItem> filtered = new ArrayList<>();
        for (ConversationItem item : fullConversationList) {
            if (item.getUserName().toLowerCase().contains(lowerQuery) ||
                    item.getLastMessage().toLowerCase().contains(lowerQuery)) {
                filtered.add(item);
            }
        }
        adapter.updateData(filtered);
    }

    /**
     * Ouvre la boîte de sélection d'un utilisateur pour démarrer une nouvelle conversation.
     */
    private void showUserSelectionDialog() {
        UserRepository userRepository = new UserRepository(this);
        List<User> cachedUsers = userRepository.getAllUsersExcept(sessionManager.getUserId());
        if (!cachedUsers.isEmpty()) {
            displayUserSelectionDialog(cachedUsers);
        } else {
            userRepository.syncAllUsersFromCloud(() -> {
                List<User> userList = userRepository.getAllUsersExcept(sessionManager.getUserId());
                displayUserSelectionDialog(userList);
            });
        }
    }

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

                    String name = user.getName() != null && !user.getName().trim().isEmpty() ? user.getName() : "Utilisateur";
                    tvName.setText(name);

                    String profileImage = user.getProfileImage();
                    ImageUtils.loadProfileImage(getContext(), profileImage, imgAvatar);
                }
                return convertView;
            }
        };

        new AlertDialog.Builder(this)
                .setTitle(R.string.select_contact)
                .setAdapter(userAdapter, (dialog, which) -> {
                    User selectedUser = userList.get(which);
                    int conversationId = conversationRepository.createConversationIfNotExists(
                            sessionManager.getUserId(),
                            selectedUser.getId()
                    );

                    Intent intent = new Intent(MessageActivity.this, ChatActivity.class);
                    intent.putExtra("conversation_id", conversationId);
                    intent.putExtra("receiver_id", selectedUser.getId());
                    intent.putExtra("receiver_name", selectedUser.getName());
                    intent.putExtra("receiver_profile_image", selectedUser.getProfileImage());
                    startActivity(intent);
                })
                .setNegativeButton(android.R.string.cancel, null)
                .show();
    }



    @Override
    public boolean onCreateOptionsMenu(Menu menu) {
        getMenuInflater().inflate(R.menu.activity_main_menu, menu);

        MenuItem searchItem = menu.findItem(R.id.action_search);
        if (searchItem != null) {
            SearchView searchView = (SearchView) searchItem.getActionView();
            if (searchView != null) {
                searchView.setQueryHint(getString(R.string.action_search));
                searchView.setOnQueryTextListener(new SearchView.OnQueryTextListener() {
                    @Override
                    public boolean onQueryTextSubmit(String query) {
                        filterConversations(query);
                        return true;
                    }

                    @Override
                    public boolean onQueryTextChange(String newText) {
                        filterConversations(newText);
                        return true;
                    }
                });
            }
        }

        return true;
    }

    @Override
    public boolean onPrepareOptionsMenu(Menu menu) {
        MenuItem privateChatsItem = menu.findItem(R.id.action_private_chats);
        if (privateChatsItem != null) {
            privateChatsItem.setVisible(!fullConversationList.isEmpty());
        }
        return super.onPrepareOptionsMenu(menu);
    }

    @Override
    public boolean onOptionsItemSelected(@NonNull MenuItem item) {
        int id = item.getItemId();
        if (id == android.R.id.home) {
            Intent intent = new Intent(MessageActivity.this, AcceuilActivity.class);
            intent.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP);
            startActivity(intent);
            finish();
            return true;
        } else if (id == R.id.action_private_chats) {
            if (!sessionManager.hasPrivatePin()) {
                showSetPinDialog(null);
            } else {
                verifyBiometricOrPin(() -> Toasty.success(MessageActivity.this, "Mode privé déverrouillé 🔒", Toast.LENGTH_SHORT).show());
            }
            return true;
        } else if (id == R.id.action_settings) {
            startActivity(new Intent(MessageActivity.this, ParametreActivity.class));
            return true;
        }
        return super.onOptionsItemSelected(item);
    }

    @Override
    public boolean onSupportNavigateUp() {
        Intent intent = new Intent(MessageActivity.this, AcceuilActivity.class);
        intent.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP);
        startActivity(intent);
        finish();
        return true;
    }

    @Override
    protected void onResume() {
        super.onResume();
        loadConversations();
    }

    @Override
    protected void onDestroy() {
        clearTypingListeners();
        ConversationRepository.clearConversationListeners();
        super.onDestroy();
    }
}
