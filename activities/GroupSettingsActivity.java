package td.teladoum.baobab.activities;

import android.content.Intent;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.MenuItem;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.Toolbar;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsControllerCompat;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.switchmaterial.SwitchMaterial;

import java.util.ArrayList;
import java.util.List;

import es.dmoral.toasty.Toasty;
import td.teladoum.baobab.R;
import td.teladoum.baobab.models.Group;
import td.teladoum.baobab.models.GroupInfo;
import td.teladoum.baobab.models.User;
import td.teladoum.baobab.repositories.FriendRepository;
import td.teladoum.baobab.repositories.GroupRepository;
import td.teladoum.baobab.utils.ImageUtils;
import td.teladoum.baobab.utils.SessionManager;

/**
 * Écran de modification et paramétrage du groupe.
 * Gère les informations du groupe (nom, nombre total de membres, règles),
 * les droits administrateur (verrouiller, déverrouiller, bloquer les conversations),
 * et permet aux membres de quitter ou de signaler le groupe.
 */
public class GroupSettingsActivity extends AppCompatActivity {

    private TextView tvTotalMembersCount;
    private TextView tvGroupRules;
    private LinearLayout layoutRulesEditSection;
    private EditText etEditGroupRules;
    private Button btnSaveGroupRules;

    private EditText etEditGroupName;
    private Button btnSaveGroupName;

    private LinearLayout layoutLockSection;
    private SwitchMaterial switchLockGroup;

    private LinearLayout layoutBlockSection;
    private SwitchMaterial switchBlockGroup;
    private View dividerBlock;

    private LinearLayout layoutVoiceSection;
    private SwitchMaterial switchVoiceGroup;

    private RecyclerView rvGroupMembers;
    private Button btnAddMoreFriends;
    private Button btnClearGroupChat;

    private Button btnLeaveGroup;
    private Button btnReportGroup;

    private GroupRepository groupRepository;
    private FriendRepository friendRepository;
    private SessionManager sessionManager;
    private int currentUserId;
    private int groupId;

    private Group currentGroup;
    private boolean isAdmin = false;

    private final List<User> memberList = new ArrayList<>();
    private MemberAdapter memberAdapter;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        //   androidx.activity.EdgeToEdge.enable(this);
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_group_settings);

        td.teladoum.baobab.utils.WindowUtils.setupEdgeToEdge(this);

        WindowInsetsControllerCompat controller = WindowCompat.getInsetsController(getWindow(), getWindow().getDecorView());
        if (controller != null) {
            controller.setAppearanceLightStatusBars(true);
            controller.setAppearanceLightNavigationBars(true);
        }

        groupId = getIntent().getIntExtra("group_id", -1);

        Toolbar toolbar = findViewById(R.id.toolbarGroupSettings);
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
        loadGroupData();

        btnSaveGroupName.setOnClickListener(v -> saveGroupName());
        btnSaveGroupRules.setOnClickListener(v -> saveGroupRules());
        btnAddMoreFriends.setOnClickListener(v -> showAddFriendsDialog());
        btnLeaveGroup.setOnClickListener(v -> leaveGroupAction());
        btnReportGroup.setOnClickListener(v -> reportGroupAction());
    }

    /**
     * Initialise et lie les vues graphiques des paramètres et configurations du groupe.
     */
    private void initViews() {
        tvTotalMembersCount = findViewById(R.id.tvTotalMembersCount);
        tvGroupRules = findViewById(R.id.tvGroupRules);
        layoutRulesEditSection = findViewById(R.id.layoutRulesEditSection);
        etEditGroupRules = findViewById(R.id.etEditGroupRules);
        btnSaveGroupRules = findViewById(R.id.btnSaveGroupRules);

        etEditGroupName = findViewById(R.id.etEditGroupName);
        btnSaveGroupName = findViewById(R.id.btnSaveGroupName);

        layoutLockSection = findViewById(R.id.layoutLockSection);
        switchLockGroup = findViewById(R.id.switchLockGroup);

        layoutBlockSection = findViewById(R.id.layoutBlockSection);
        switchBlockGroup = findViewById(R.id.switchBlockGroup);
        dividerBlock = findViewById(R.id.dividerBlock);

        layoutVoiceSection = findViewById(R.id.layoutVoiceSection);
        switchVoiceGroup = findViewById(R.id.switchVoiceGroup);

        rvGroupMembers = findViewById(R.id.rvGroupMembers);
        btnAddMoreFriends = findViewById(R.id.btnAddMoreFriends);
        btnClearGroupChat = findViewById(R.id.btnClearGroupChat);

        btnLeaveGroup = findViewById(R.id.btnLeaveGroup);
        btnReportGroup = findViewById(R.id.btnReportGroup);

        btnClearGroupChat.setOnClickListener(v -> clearGroupHistory());
    }

    /**
     * Efface l'historique complet des messages de ce groupe.
     */
    private void clearGroupHistory() {
        new AlertDialog.Builder(this)
                .setTitle(R.string.group_settings_clear_history_title)
                .setMessage(R.string.group_settings_clear_history_msg)
                .setPositiveButton(R.string.group_settings_btn_clear, (dialog, which) -> {
                    boolean cleared = groupRepository.clearGroupMessages(groupId);
                    if (cleared) {
                        Toasty.success(this, getString(R.string.group_settings_history_cleared_toast), Toasty.LENGTH_SHORT).show();
                    } else {
                        Toasty.error(this, getString(R.string.group_settings_clear_error_toast), Toasty.LENGTH_SHORT).show();
                    }
                })
                .setNegativeButton(R.string.cancel, null)
                .show();
    }

    /**
     * Configure le RecyclerView pour afficher la liste des membres du groupe.
     */
    private void setupRecyclerView() {
        rvGroupMembers.setLayoutManager(new LinearLayoutManager(this));
        memberAdapter = new MemberAdapter(memberList, isAdmin, currentGroup != null ? currentGroup.getCreatorId() : -1, new MemberAdapter.OnMemberClickListener() {
            @Override
            public void onMemberClick(User user) {
                showWhatsAppMemberOptions(user);
            }

            @Override
            public void onRemoveClick(User user) {
                removeMember(user);
            }
        });
        rvGroupMembers.setAdapter(memberAdapter);
    }

    /**
     * Affiche les options de contact WhatsApp pour un membre du groupe sélectionné.
     */
    private void showWhatsAppMemberOptions(User user) {
        if (!isAdmin) return;
        boolean isCreator = currentGroup != null && user.getId() == currentGroup.getCreatorId();

        CharSequence[] options;
        if (isCreator) {
            options = new CharSequence[]{getString(R.string.group_settings_view_profile)};
        } else {
            options = new CharSequence[]{getString(R.string.group_settings_view_profile), getString(R.string.group_settings_remove_from_group)};
        }

        new AlertDialog.Builder(this)
                .setTitle(user.getName())
                .setItems(options, (dialog, which) -> {
                    if (which == 0) {
                        Intent intent = new Intent(this, UserPageActivity.class);
                        intent.putExtra("user_id", user.getId());
                        startActivity(intent);
                    } else if (which == 1 && !isCreator) {
                        removeMember(user);
                    }
                })
                .show();
    }

    /**
     * Charge les données et configurations du groupe (nom, règles, verrouillage, blocage, audio).
     */
    private void loadGroupData() {
        currentGroup = groupRepository.getGroupById(groupId);
        if (currentGroup == null) {
            finish();
            return;
        }

        GroupInfo groupInfo = groupRepository.getGroupInfo(groupId, currentUserId);
        if (groupInfo == null) {
            finish();
            return;
        }

        isAdmin = groupInfo.isAdmin();

        etEditGroupName.setText(currentGroup.getName());
        tvTotalMembersCount.setText(getString(R.string.total_members_format, groupInfo.getTotalMembers()));
        tvGroupRules.setText(groupInfo.getGroupRules());

        if (isAdmin) {
            layoutLockSection.setVisibility(View.VISIBLE);
            layoutBlockSection.setVisibility(View.VISIBLE);
            dividerBlock.setVisibility(View.VISIBLE);
            layoutVoiceSection.setVisibility(View.VISIBLE);
            btnSaveGroupName.setVisibility(View.VISIBLE);
            btnAddMoreFriends.setVisibility(View.VISIBLE);
            layoutRulesEditSection.setVisibility(View.VISIBLE);
            btnClearGroupChat.setVisibility(View.VISIBLE);
            etEditGroupName.setEnabled(true);
            etEditGroupRules.setText(groupInfo.getGroupRules());

            switchLockGroup.setOnCheckedChangeListener(null);
            switchLockGroup.setChecked(groupInfo.isLocked());
            switchLockGroup.setOnCheckedChangeListener((buttonView, isChecked) -> {
                boolean success = groupRepository.setGroupLocked(groupId, isChecked);
                if (success) {
                    Toasty.info(this, isChecked ? getString(R.string.group_settings_locked_toast) : getString(R.string.group_settings_unlocked_toast), Toasty.LENGTH_SHORT).show();
                } else {
                    Toasty.error(this, getString(R.string.group_settings_state_error_toast), Toasty.LENGTH_SHORT).show();
                }
            });

            switchBlockGroup.setOnCheckedChangeListener(null);
            switchBlockGroup.setChecked(groupInfo.isBlocked());
            switchBlockGroup.setOnCheckedChangeListener((buttonView, isChecked) -> {
                boolean success = groupRepository.setGroupBlocked(groupId, isChecked);
                if (success) {
                    Toasty.info(this, isChecked ? getString(R.string.group_settings_conv_blocked_toast) : getString(R.string.group_settings_conv_unlocked_toast), Toasty.LENGTH_SHORT).show();
                } else {
                    Toasty.error(this, getString(R.string.group_settings_conv_block_error_toast), Toasty.LENGTH_SHORT).show();
                }
            });

            switchVoiceGroup.setOnCheckedChangeListener(null);
            switchVoiceGroup.setChecked(groupInfo.isVoiceEnabled());
            switchVoiceGroup.setOnCheckedChangeListener((buttonView, isChecked) -> {
                boolean success = groupRepository.setGroupVoiceEnabled(groupId, isChecked);
                if (success) {
                    Toasty.info(this, isChecked ? getString(R.string.group_settings_voice_enabled_toast) : getString(R.string.group_settings_voice_disabled_toast), Toasty.LENGTH_SHORT).show();
                }
            });
        } else {
            layoutLockSection.setVisibility(View.GONE);
            layoutBlockSection.setVisibility(View.GONE);
            dividerBlock.setVisibility(View.GONE);
            layoutVoiceSection.setVisibility(View.GONE);
            btnSaveGroupName.setVisibility(View.GONE);
            btnAddMoreFriends.setVisibility(View.GONE);
            layoutRulesEditSection.setVisibility(View.GONE);
            btnClearGroupChat.setVisibility(View.GONE);
            etEditGroupName.setEnabled(false);
        }

        loadMembers();
    }

    /**
     * Charge et met à jour la liste des membres du groupe.
     */
    private void loadMembers() {
        List<User> list = groupRepository.getGroupMembers(groupId);
        memberList.clear();
        memberList.addAll(list);
        memberAdapter.setIsAdmin(isAdmin);
        memberAdapter.setCreatorId(currentGroup != null ? currentGroup.getCreatorId() : -1);
        memberAdapter.notifyDataSetChanged();
    }

    /**
     * Enregistre le nouveau nom du groupe modifié par l'administrateur.
     */
    private void saveGroupName() {
        if (!isAdmin) return;
        String newName = etEditGroupName.getText().toString().trim();
        if (newName.isEmpty()) {
            etEditGroupName.setError(getString(R.string.error_name_required));
            return;
        }

        boolean updated = groupRepository.updateGroupName(groupId, newName);
        if (updated) {
            Toasty.success(this, getString(R.string.group_settings_name_updated_toast), Toasty.LENGTH_SHORT).show();
        } else {
            Toasty.error(this, getString(R.string.group_settings_update_error_toast), Toasty.LENGTH_SHORT).show();
        }
    }

    /**
     * Enregistre les nouvelles règles du groupe modifiées par l'administrateur.
     */
    private void saveGroupRules() {
        if (!isAdmin) return;
        String rules = etEditGroupRules.getText().toString().trim();
        boolean success = groupRepository.setGroupRules(groupId, rules);
        if (success) {
            Toasty.success(this, getString(R.string.group_settings_rules_updated_toast), Toasty.LENGTH_SHORT).show();
            tvGroupRules.setText(rules.isEmpty() ? getString(R.string.group_settings_no_rules) : rules);
        } else {
            Toasty.error(this, getString(R.string.group_settings_rules_error_toast), Toasty.LENGTH_SHORT).show();
        }
    }

    /**
     * Permet à l'utilisateur de quitter le groupe.
     */
    private void leaveGroupAction() {
        new AlertDialog.Builder(this)
                .setTitle(R.string.dialog_title_leave_group)
                .setMessage(R.string.dialog_msg_leave_group)
                .setPositiveButton(R.string.group_settings_btn_leave, (dialog, which) -> {
                    boolean left = groupRepository.leaveGroup(groupId, currentUserId);
                    if (left) {
                        Toasty.success(this, getString(R.string.group_settings_left_toast), Toasty.LENGTH_SHORT).show();
                        finish();
                    } else {
                        Toasty.error(this, getString(R.string.group_settings_action_error_toast), Toasty.LENGTH_SHORT).show();
                    }
                })
                .setNegativeButton(R.string.cancel, null)
                .show();
    }

    /**
     * Permet de signaler le groupe pour non-respect des règles.
     */
    private void reportGroupAction() {
        final EditText input = new EditText(this);
        input.setHint(R.string.group_settings_report_hint);
        new AlertDialog.Builder(this)
                .setTitle(R.string.dialog_title_report_group)
                .setView(input)
                .setPositiveButton(R.string.group_settings_btn_report, (dialog, which) -> {
                    String reason = input.getText().toString().trim();
                    boolean reported = groupRepository.reportGroup(groupId, currentUserId, reason.isEmpty() ? getString(R.string.group_settings_default_report_reason) : reason);
                    if (reported) {
                        Toasty.success(this, getString(R.string.group_settings_reported_toast), Toasty.LENGTH_SHORT).show();
                    } else {
                        Toasty.error(this, getString(R.string.group_settings_report_error_toast), Toasty.LENGTH_SHORT).show();
                    }
                })
                .setNegativeButton(R.string.cancel, null)
                .show();
    }

    private void removeMember(User user) {
        if (!isAdmin) return;
        if (user.getId() == currentUserId) {
            Toasty.warning(this, getString(R.string.group_settings_you_are_admin_toast), Toasty.LENGTH_SHORT).show();
            return;
        }

        new AlertDialog.Builder(this)
                .setTitle(R.string.dialog_title_remove_from_group)
                .setMessage(getString(R.string.dialog_msg_remove_from_group, user.getName()))
                .setPositiveButton(R.string.group_settings_btn_remove, (dialog, which) -> {
                    boolean removed = groupRepository.removeMemberFromGroup(groupId, user.getId());
                    if (removed) {
                        Toasty.success(this, getString(R.string.group_settings_member_removed_toast, user.getName()), Toasty.LENGTH_SHORT).show();
                        loadMembers();
                    }
                })
                .setNegativeButton(R.string.cancel, null)
                .show();
    }

    /**
     * Affiche la boîte de dialogue pour ajouter de nouveaux amis au groupe.
     */
    private void showAddFriendsDialog() {
        if (!isAdmin) return;
        List<User> myFriends = friendRepository.getFriendsList(currentUserId, "");
        List<User> friendsToAdd = new ArrayList<>();

        for (User friend : myFriends) {
            boolean alreadyInGroup = false;
            for (User member : memberList) {
                if (member.getId() == friend.getId()) {
                    alreadyInGroup = true;
                    break;
                }
            }
            if (!alreadyInGroup) {
                friendsToAdd.add(friend);
            }
        }

        if (friendsToAdd.isEmpty()) {
            Toasty.info(this, getString(R.string.group_settings_all_friends_in_group_toast), Toasty.LENGTH_SHORT).show();
            return;
        }

        String[] friendNames = new String[friendsToAdd.size()];
        boolean[] checkedItems = new boolean[friendsToAdd.size()];

        for (int i = 0; i < friendsToAdd.size(); i++) {
            friendNames[i] = friendsToAdd.get(i).getName();
        }

        new AlertDialog.Builder(this)
                .setTitle(R.string.dialog_title_add_friends_group)
                .setMultiChoiceItems(friendNames, checkedItems, (dialog, which, isChecked) -> checkedItems[which] = isChecked)
                .setPositiveButton(R.string.group_settings_btn_add, (dialog, which) -> {
                    int addedCount = 0;
                    for (int i = 0; i < friendsToAdd.size(); i++) {
                        if (checkedItems[i]) {
                            boolean added = groupRepository.addMemberToGroup(groupId, friendsToAdd.get(i).getId());
                            if (added) addedCount++;
                        }
                    }
                    if (addedCount > 0) {
                        Toasty.success(this, getString(R.string.group_settings_friends_added_toast, addedCount), Toasty.LENGTH_SHORT).show();
                        loadMembers();
                    }
                })
                .setNegativeButton(R.string.cancel, null)
                .show();
    }

    @Override
    public boolean onOptionsItemSelected(@NonNull MenuItem item) {
        if (item.getItemId() == android.R.id.home) {
            finish();
            return true;
        }
        return super.onOptionsItemSelected(item);
    }

    private static class MemberAdapter extends RecyclerView.Adapter<MemberAdapter.ViewHolder> {

        private final List<User> list;
        private boolean isAdmin;
        private int creatorId;
        private final OnMemberClickListener listener;

        interface OnMemberClickListener {
            void onMemberClick(User user);
            void onRemoveClick(User user);
        }

        public MemberAdapter(List<User> list, boolean isAdmin, int creatorId, OnMemberClickListener listener) {
            this.list = list;
            this.isAdmin = isAdmin;
            this.creatorId = creatorId;
            this.listener = listener;
        }

        public void setIsAdmin(boolean isAdmin) {
            this.isAdmin = isAdmin;
        }

        public void setCreatorId(int creatorId) {
            this.creatorId = creatorId;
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
            boolean isCreator = (user.getId() == creatorId);
            String displayName = user.getName() + (isCreator ? holder.itemView.getContext().getString(R.string.group_member_admin_creator_suffix) : "");
            holder.tvFriendName.setText(displayName);
            ImageUtils.loadProfileImage(holder.itemView.getContext(), user.getProfileImage(), holder.imgFriendAvatar);

            holder.cbSelectFriend.setVisibility(View.GONE);

            if (isAdmin && !isCreator) {
                holder.ibRemoveMember.setVisibility(View.VISIBLE);
                holder.ibRemoveMember.setOnClickListener(v -> listener.onRemoveClick(user));
            } else {
                holder.ibRemoveMember.setVisibility(View.GONE);
            }

            holder.itemView.setOnClickListener(v -> listener.onMemberClick(user));
        }

        @Override
        public int getItemCount() {
            return list.size();
        }

        static class ViewHolder extends RecyclerView.ViewHolder {
            ImageView imgFriendAvatar;
            TextView tvFriendName;
            View cbSelectFriend;
            ImageButton ibRemoveMember;

            public ViewHolder(@NonNull View itemView) {
                super(itemView);
                imgFriendAvatar = itemView.findViewById(R.id.imgFriendAvatar);
                tvFriendName = itemView.findViewById(R.id.tvFriendName);
                cbSelectFriend = itemView.findViewById(R.id.cbSelectFriend);
                ibRemoveMember = itemView.findViewById(R.id.ibRemoveMember);
            }
        }
    }
}
