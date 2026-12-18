package td.teladoum.baobab.activities;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.MenuItem;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.Toolbar;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsControllerCompat;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import es.dmoral.toasty.Toasty;
import td.teladoum.baobab.R;
import td.teladoum.baobab.models.User;
import td.teladoum.baobab.repositories.FriendRepository;
import td.teladoum.baobab.repositories.GroupRepository;
import td.teladoum.baobab.utils.ImageUtils;
import td.teladoum.baobab.utils.SessionManager;

/**
 * Écran de création de groupe.
 * Limite la sélection de membres exclusivement aux utilisateurs de la liste d'amis.
 */
public class CreateGroupActivity extends AppCompatActivity {

    private EditText etGroupName;
    private RecyclerView rvFriendsToSelect;
    private Button btnConfirmCreateGroup;

    private GroupRepository groupRepository;
    private FriendRepository friendRepository;
    private SessionManager sessionManager;
    private int currentUserId;

    private final List<User> friendsList = new ArrayList<>();
    private final Set<Integer> selectedFriendIds = new HashSet<>();
    private FriendSelectAdapter adapter;

    /**
     * Point d'entrée de l'activité de création de groupe : initialisation des vues
     * et récupération de la liste des amis.
     */
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        //   androidx.activity.EdgeToEdge.enable(this);
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_create_group);

        td.teladoum.baobab.utils.WindowUtils.setupEdgeToEdge(this);

        WindowInsetsControllerCompat controller = WindowCompat.getInsetsController(getWindow(), getWindow().getDecorView());
        if (controller != null) {
            // true = icônes sombres (pour fond clair), false = icônes blanches (pour fond sombre)
            controller.setAppearanceLightStatusBars(true);
            controller.setAppearanceLightNavigationBars(true);
        }

        Toolbar toolbar = findViewById(R.id.toolbarCreateGroup);
        setSupportActionBar(toolbar);
        if (getSupportActionBar() != null) {
            getSupportActionBar().setDisplayHomeAsUpEnabled(true);
        }

        groupRepository = new GroupRepository(this);
        friendRepository = new FriendRepository(this);
        sessionManager = new SessionManager(this);
        currentUserId = sessionManager.getUserId();

        initViews();
        setupRecyclerView();
        loadFriendsOnly();

        btnConfirmCreateGroup.setOnClickListener(v -> createGroup());
    }

    /**
     * Initialise et lie les vues graphiques (champ du nom du groupe, liste des amis sélectionnables, bouton de confirmation).
     */
    private void initViews() {
        etGroupName = findViewById(R.id.etGroupName);
        rvFriendsToSelect = findViewById(R.id.rvFriendsToSelect);
        btnConfirmCreateGroup = findViewById(R.id.btnConfirmCreateGroup);
    }

    /**
     * Configure le RecyclerView pour afficher la liste des amis sélectionnables pour le groupe.
     */
    private void setupRecyclerView() {
        rvFriendsToSelect.setLayoutManager(new LinearLayoutManager(this));
        adapter = new FriendSelectAdapter(friendsList, selectedFriendIds);
        rvFriendsToSelect.setAdapter(adapter);
    }

    /**
     * Charge la liste des amis de l'utilisateur pour permettre la sélection des membres du groupe.
     */
    private void loadFriendsOnly() {
        List<User> friends = friendRepository.getFriendsList(currentUserId, "");
        friendsList.clear();
        friendsList.addAll(friends);
        adapter.notifyDataSetChanged();

        if (friendsList.size() < 2) {
            Toasty.warning(this, getString(R.string.toast_min_friends_group), Toasty.LENGTH_LONG).show();
            finish();
        }
    }

    /**
     * Valide le nom du groupe et les membres sélectionnés, puis crée le groupe.
     */
    private void createGroup() {
        String groupName = etGroupName.getText().toString().trim();
        if (groupName.isEmpty()) {
            etGroupName.setError(getString(R.string.error_group_name_required));
            etGroupName.requestFocus();
            return;
        }

        if (selectedFriendIds.size() < 1) {
            Toasty.warning(this, getString(R.string.toast_select_friend_group), Toasty.LENGTH_SHORT).show();
            return;
        }

        List<Integer> memberIds = new ArrayList<>(selectedFriendIds);
        long groupId = groupRepository.createGroup(groupName, null, currentUserId, memberIds);

        if (groupId != -1) {
            Toasty.success(this, getString(R.string.toast_group_created), Toasty.LENGTH_SHORT).show();
            finish();
        } else {
            Toasty.error(this, getString(R.string.toast_group_create_error), Toasty.LENGTH_SHORT).show();
        }
    }

    @Override
    public boolean onOptionsItemSelected(@NonNull MenuItem item) {
        if (item.getItemId() == android.R.id.home) {
            finish();
            return true;
        }
        return super.onOptionsItemSelected(item);
    }

    private static class FriendSelectAdapter extends RecyclerView.Adapter<FriendSelectAdapter.ViewHolder> {

        private final List<User> list;
        private final Set<Integer> selectedIds;

        public FriendSelectAdapter(List<User> list, Set<Integer> selectedIds) {
            this.list = list;
            this.selectedIds = selectedIds;
        }

        @NonNull
        @Override
        public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            View view = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_friend_select, parent, false);
            return new ViewHolder(view);
        }

        @Override
        public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
            User user = list.get(position);
            holder.tvFriendName.setText(user.getName());
            ImageUtils.loadProfileImage(holder.itemView.getContext(), user.getProfileImage(), holder.imgFriendAvatar);

            holder.cbSelectFriend.setOnCheckedChangeListener(null);
            holder.cbSelectFriend.setChecked(selectedIds.contains(user.getId()));

            holder.cbSelectFriend.setOnCheckedChangeListener((buttonView, isChecked) -> {
                if (isChecked) {
                    selectedIds.add(user.getId());
                } else {
                    selectedIds.remove(user.getId());
                }
            });

            holder.itemView.setOnClickListener(v -> holder.cbSelectFriend.setChecked(!holder.cbSelectFriend.isChecked()));
        }

        @Override
        public int getItemCount() {
            return list.size();
        }

        static class ViewHolder extends RecyclerView.ViewHolder {
            ImageView imgFriendAvatar;
            TextView tvFriendName;
            CheckBox cbSelectFriend;

            public ViewHolder(@NonNull View itemView) {
                super(itemView);
                imgFriendAvatar = itemView.findViewById(R.id.imgFriendAvatar);
                tvFriendName = itemView.findViewById(R.id.tvFriendName);
                cbSelectFriend = itemView.findViewById(R.id.cbSelectFriend);
            }
        }
    }
}

