package td.teladoum.baobab.activities;

import android.content.Context;
import android.content.Intent;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.Toolbar;
import androidx.core.content.ContextCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsControllerCompat;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.switchmaterial.SwitchMaterial;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.List;
import java.util.Locale;

import es.dmoral.toasty.Toasty;
import td.teladoum.baobab.R;
import td.teladoum.baobab.models.User;
import td.teladoum.baobab.repositories.NotificationRepository;
import td.teladoum.baobab.repositories.PostRepository;
import td.teladoum.baobab.repositories.UserRepository;
import td.teladoum.baobab.utils.ImageUtils;
import td.teladoum.baobab.utils.SessionManager;

/**
 * Panneau d'administration pour examiner et modérer les signalements et gérer les utilisateurs.
 */
public class AdminActivity extends AppCompatActivity {

    private RecyclerView rvReports, adminEtSuperAdmin;
    private Button btnTabReports, btnTabUsers;
    private ReportsAdapter reportsAdapter;
    private UsersAdapter usersAdapter;
    private final List<PostRepository.ReportItem> reportsList = new ArrayList<>();
    private final List<User> usersList = new ArrayList<>();
    private PostRepository postRepository;
    private UserRepository userRepository;
    private NotificationRepository notificationRepository;



    @Override
    protected void onCreate(Bundle savedInstanceState) {
        //   androidx.activity.EdgeToEdge.enable(this);
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_admin);

        td.teladoum.baobab.utils.WindowUtils.setupEdgeToEdge(this);

        WindowInsetsControllerCompat controller = WindowCompat.getInsetsController(getWindow(), getWindow().getDecorView());
        if (controller != null) {
            // true = icônes sombres (pour fond clair), false = icônes blanches (pour fond sombre)
            controller.setAppearanceLightStatusBars(true);
            controller.setAppearanceLightNavigationBars(true);
        }

        Toolbar toolbar = findViewById(R.id.toolbarAdmin);
        setSupportActionBar(toolbar);
        if (getSupportActionBar() != null) {
            getSupportActionBar().setDisplayHomeAsUpEnabled(true);
        }

        userRepository = new UserRepository(this);
        userRepository.syncSuperAdminIdFromCloud(null);
        userRepository.syncFounderIdFromCloud(null);
        adminViewModel = new androidx.lifecycle.ViewModelProvider(this).get(td.teladoum.baobab.viewmodels.AdminViewModel.class);
        setupViewModelObservers();
        notificationRepository = new NotificationRepository(this);
        SessionManager sessionManager = new SessionManager(this);
        User currentUser = userRepository.getUserById(sessionManager.getUserId());
        if (currentUser == null || !currentUser.isAdmin()) {
            Toasty.error(this, getString(R.string.toast_access_denied), Toasty.LENGTH_SHORT).show();
            finish();
            return;
        }

        postRepository = new PostRepository(this);

        SwitchMaterial switchSuperAdminControls = findViewById(R.id.switchSuperAdminControls);
        if (currentUser != null && (userRepository.isSuperAdmin(currentUser.getId()) || currentUser.getId() == 1)) {
            switchSuperAdminControls.setVisibility(View.VISIBLE);
            switchSuperAdminControls.setOnCheckedChangeListener((buttonView, isChecked) -> {
                if (usersAdapter != null) {
                    usersAdapter.setShowAdminAndLimit(isChecked);
                }
            });
        }

        Button btnNominateSuperAdmin = findViewById(R.id.btnNominateSuperAdmin);
        if (btnNominateSuperAdmin != null) {
            if (currentUser != null && userRepository.isSuperAdmin(currentUser.getId())) {
                btnNominateSuperAdmin.setVisibility(View.VISIBLE);
                btnNominateSuperAdmin.setOnClickListener(v -> showNominateSuperAdminDialog());
            } else {
                btnNominateSuperAdmin.setVisibility(View.GONE);
            }
        }

        btnTabReports = findViewById(R.id.btnTabReports);
        btnTabUsers = findViewById(R.id.btnTabUsers);
        Button btnPublishUpdate = findViewById(R.id.btnPublishUpdate);
        if (btnPublishUpdate != null) {
            btnPublishUpdate.setOnClickListener(v -> showPublishUpdateDialog());
        }
        Button publierAnnonce = findViewById(R.id.publierAnnonce);
        if (publierAnnonce != null) {
            publierAnnonce.setOnClickListener(v -> showPublishSimpleAnnouncementDialog());
        }
        Button btnManageBlueBadges = findViewById(R.id.btnManageBlueBadges);
        if (btnManageBlueBadges != null) {
            if (currentUser != null && (userRepository.isSuperAdmin(currentUser.getId()) || currentUser.isFondateur() || currentUser.getId() == 1)) {
                btnManageBlueBadges.setVisibility(View.VISIBLE);
                btnManageBlueBadges.setOnClickListener(v -> showManageBlueBadgesDialog());
            } else {
                btnManageBlueBadges.setVisibility(View.GONE);
            }
        }

        View layoutVerificationConfig = findViewById(R.id.layoutVerificationConfig);
        SwitchMaterial switchVerifyChoice = findViewById(R.id.switchVerifyChoice);
        SwitchMaterial switchVerifyWhatsapp = findViewById(R.id.switchVerifyWhatsapp);
        SwitchMaterial switchVerifySms = findViewById(R.id.switchVerifySms);

        boolean isFounderOrSuperAdmin = currentUser != null && (userRepository.isSuperAdmin(currentUser.getId()) || currentUser.isFondateur() || currentUser.getId() == 1);
        if (layoutVerificationConfig != null) {
            if (isFounderOrSuperAdmin) {
                layoutVerificationConfig.setVisibility(View.VISIBLE);

                String currentMode = td.teladoum.baobab.utils.VerificationConfigHelper.getVerificationMode(this);
                switchVerifyChoice.setChecked("choice".equals(currentMode));
                switchVerifyWhatsapp.setChecked("whatsapp".equals(currentMode));
                switchVerifySms.setChecked("sms".equals(currentMode));

                switchVerifyChoice.setOnCheckedChangeListener((buttonView, isChecked) -> {
                    if (isChecked) {
                        switchVerifyWhatsapp.setChecked(false);
                        switchVerifySms.setChecked(false);
                        td.teladoum.baobab.utils.VerificationConfigHelper.setVerificationMode(this, "choice");
                        Toasty.success(this, "Mode: Laisser l'utilisateur choisir activé", Toast.LENGTH_SHORT).show();
                    } else if (!switchVerifyWhatsapp.isChecked() && !switchVerifySms.isChecked()) {
                        switchVerifyChoice.setChecked(true);
                    }
                });

                switchVerifyWhatsapp.setOnCheckedChangeListener((buttonView, isChecked) -> {
                    if (isChecked) {
                        switchVerifyChoice.setChecked(false);
                        switchVerifySms.setChecked(false);
                        td.teladoum.baobab.utils.VerificationConfigHelper.setVerificationMode(this, "whatsapp");
                        Toasty.success(this, "Mode: Forcer uniquement WhatsApp activé", Toast.LENGTH_SHORT).show();
                    } else if (!switchVerifyChoice.isChecked() && !switchVerifySms.isChecked()) {
                        switchVerifyChoice.setChecked(true);
                    }
                });

                switchVerifySms.setOnCheckedChangeListener((buttonView, isChecked) -> {
                    if (isChecked) {
                        switchVerifyChoice.setChecked(false);
                        switchVerifyWhatsapp.setChecked(false);
                        td.teladoum.baobab.utils.VerificationConfigHelper.setVerificationMode(this, "sms");
                        Toasty.success(this, "Mode: Forcer uniquement SMS OTP activé", Toast.LENGTH_SHORT).show();
                    } else if (!switchVerifyChoice.isChecked() && !switchVerifyWhatsapp.isChecked()) {
                        switchVerifyChoice.setChecked(true);
                    }
                });
            } else {
                layoutVerificationConfig.setVisibility(View.GONE);
            }
        }
        listenToAnnouncementState();
        listenToRealtimeStatistics();
        listenToCertificationRequests();

        adminViewModel = new androidx.lifecycle.ViewModelProvider(this).get(td.teladoum.baobab.viewmodels.AdminViewModel.class);
        setupAdminViewModelObservers();

        rvReports = findViewById(R.id.rvReports);
        adminEtSuperAdmin = findViewById(R.id.adminEtSuperAdmin);

        rvReports.setLayoutManager(new LinearLayoutManager(this));
        adminEtSuperAdmin.setLayoutManager(new LinearLayoutManager(this));

        reportsAdapter = new ReportsAdapter(reportsList, new OnReportActionListener() {
            @Override
            public void onDeletePost(PostRepository.ReportItem item) {
                new AlertDialog.Builder(AdminActivity.this)
                        .setTitle(getString(R.string.dialog_title_delete_post))
                        .setMessage(getString(R.string.dialog_msg_delete_reported_post))
                        .setPositiveButton(getString(R.string.delete), (dialog, which) -> {
                            postRepository.deletePost(item.postId, item.reporterId);
                            postRepository.deleteReport(item.reportId);
                            Toasty.success(AdminActivity.this, getString(R.string.toast_post_deleted), Toasty.LENGTH_SHORT).show();
                            loadReports();
                        })
                        .setNegativeButton(getString(R.string.cancel), null)
                        .show();
            }

            @Override
            public void onDismiss(PostRepository.ReportItem item) {
                postRepository.deleteReport(item.reportId);
                Toasty.info(AdminActivity.this, getString(R.string.toast_report_ignored), Toasty.LENGTH_SHORT).show();
                loadReports();
            }
        });

        usersAdapter = new UsersAdapter(usersList, userRepository, sessionManager.getUserId(), new OnUserActionListener() {
            @Override
            public void onSuspendUser(User user) {
                int primarySuperAdminId = userRepository.getPrimarySuperAdminId();
                if (userRepository.isPrimarySuperAdmin(user.getId())) {
                    if (sessionManager.getUserId() != primarySuperAdminId) {
                        notificationRepository.addNotification(primarySuperAdminId, sessionManager.getUserId(), "ADMIN_SECURITY_ALERT", "USER", primarySuperAdminId, "⚠️ L'administrateur " + currentUser.getName() + " a tenté de suspendre le Fondateur.");
                    }
                    Toasty.error(AdminActivity.this, getString(R.string.toast_cannot_suspend_primary_admin), Toasty.LENGTH_SHORT).show();
                    return;
                }
                boolean isOperatorSuperAdmin = userRepository.isSuperAdmin(sessionManager.getUserId());
                if (!isOperatorSuperAdmin) {
                    Toasty.error(AdminActivity.this, getString(R.string.toast_super_admin_only), Toasty.LENGTH_SHORT).show();
                    return;
                }
                boolean currentlySuspended = user.isSuspended();
                if (currentlySuspended) {
                    userRepository.suspendUser(user.getId(), false, null);
                    Toasty.success(AdminActivity.this, getString(R.string.toast_user_reactivated), Toasty.LENGTH_SHORT).show();
                    loadUsers();
                } else {
                    final EditText inputReason = new EditText(AdminActivity.this);
                    inputReason.setHint(R.string.hint_suspension_reason);
                    new AlertDialog.Builder(AdminActivity.this)
                            .setTitle(getString(R.string.dialog_title_suspend_user))
                            .setView(inputReason)
                            .setPositiveButton(getString(R.string.btn_suspend), (dialog, which) -> {
                                String reason = inputReason.getText().toString().trim();
                                userRepository.suspendUser(user.getId(), true, reason.isEmpty() ? getString(R.string.default_violation_reason) : reason);
                                Toasty.warning(AdminActivity.this, getString(R.string.toast_user_suspended), Toasty.LENGTH_SHORT).show();
                                loadUsers();
                            })
                            .setNegativeButton(getString(R.string.cancel), null)
                            .show();
                }
            }

            @Override
            public void onLimitShare(User user) {
                int primarySuperAdminId = userRepository.getPrimarySuperAdminId();
                if (userRepository.isPrimarySuperAdmin(user.getId())) {
                    if (sessionManager.getUserId() != primarySuperAdminId) {
                        notificationRepository.addNotification(primarySuperAdminId, sessionManager.getUserId(), "ADMIN_SECURITY_ALERT", "USER", primarySuperAdminId, "L'administrateur " + currentUser.getName() + " a tenté de limiter le partage du Fondateur.");
                    }
                    Toasty.error(AdminActivity.this, "Impossible de restreindre le Fondateur", Toasty.LENGTH_SHORT).show();
                    return;
                }
                if (userRepository.isSuperAdmin(user.getId()) && !userRepository.isPrimarySuperAdmin(sessionManager.getUserId())) {
                    Toasty.error(AdminActivity.this, getString(R.string.toast_only_primary_can_restrict), Toasty.LENGTH_SHORT).show();
                    return;
                }
                String[] options = {"1 Heure", "24 Heures", "7 Jours", "30 Jours", "Permanent", "Retirer la limitation"};
                new AlertDialog.Builder(AdminActivity.this)
                        .setTitle(getString(R.string.dialog_title_limit_sharing, user.getName()))
                        .setItems(options, (dialog, which) -> {
                            Calendar calendar = Calendar.getInstance();
                            String untilDateStr = null;
                            String msg = "Limitation retirée";
                            switch (which) {
                                case 0:
                                    calendar.add(Calendar.HOUR_OF_DAY, 1);
                                    msg = "Partage limité pour 1 heure";
                                    break;
                                case 1:
                                    calendar.add(Calendar.DAY_OF_YEAR, 1);
                                    msg = "Partage limité pour 24 heures";
                                    break;
                                case 2:
                                    calendar.add(Calendar.DAY_OF_YEAR, 7);
                                    msg = "Partage limité pour 7 jours";
                                    break;
                                case 3:
                                    calendar.add(Calendar.DAY_OF_YEAR, 30);
                                    msg = "Partage limité pour 30 jours";
                                    break;
                                case 4:
                                    calendar.add(Calendar.YEAR, 100);
                                    msg = "Partage limité de façon permanente";
                                    break;
                                case 5:
                                    untilDateStr = null;
                                    msg = "Limitation de partage retirée";
                                    break;
                            }
                            if (which < 5) {
                                SimpleDateFormat sdf = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.getDefault());
                                untilDateStr = sdf.format(calendar.getTime());
                            }
                            userRepository.limitUserSharing(user.getId(), untilDateStr);
                            Toasty.info(AdminActivity.this, msg, Toasty.LENGTH_SHORT).show();
                            loadUsers();
                        })
                        .show();
            }

            @Override
            public void onToggleAdmin(User user) {
                int primarySuperAdminId = userRepository.getPrimarySuperAdminId();
                if (userRepository.isPrimarySuperAdmin(user.getId())) {
                    if (sessionManager.getUserId() != primarySuperAdminId) {
                        notificationRepository.addNotification(primarySuperAdminId, sessionManager.getUserId(), "ADMIN_SECURITY_ALERT", "USER", primarySuperAdminId, "⚠️ L'administrateur " + currentUser.getName() + " a tenté de retirer les privilèges du Fondateur.");
                    }
                    Toasty.error(AdminActivity.this, "Impossible de rétrograder le Fondateur", Toasty.LENGTH_SHORT).show();
                    return;
                }

                if (userRepository.isSuperAdmin(user.getId()) && !userRepository.isPrimarySuperAdmin(sessionManager.getUserId())) {
                    Toasty.error(AdminActivity.this, "Seul le Fondateur peut modifier le rôle d'un autre Super Admin", Toasty.LENGTH_SHORT).show();
                    return;
                }

                if (userRepository.isSuperAdmin(user.getId()) && userRepository.isPrimarySuperAdmin(sessionManager.getUserId())) {
                    userRepository.removeSuperAdmin(user.getId(), sessionManager.getUserId());
                    Toasty.success(AdminActivity.this, user.getName() + " n'est plus Super Admin", Toasty.LENGTH_SHORT).show();
                    loadUsers();
                    return;
                }

                if (user.isAdmin() && !userRepository.isSuperAdmin(user.getId())) {
                    userRepository.setSimpleAdmin(user.getId(), false);
                    Toasty.success(AdminActivity.this, user.getName() + " n'est plus Administrateur", Toasty.LENGTH_SHORT).show();
                    loadUsers();
                    return;
                }

                String[] promoteOptions = {"Super Admin 👑", "Administrateur Simple 🛡️"};
                new AlertDialog.Builder(AdminActivity.this)
                        .setTitle(getString(R.string.dialog_title_promote, user.getName()))
                        .setItems(promoteOptions, (dialog, which) -> {
                            if (which == 0) {
                                userRepository.setSimpleAdmin(user.getId(), true);
                                Toasty.success(AdminActivity.this, user.getName() + " est désormais Administrateur Simple 🛡️", Toasty.LENGTH_SHORT).show();
                            } else {
                                userRepository.appointSuperAdmin(user.getId());
                                Toasty.success(AdminActivity.this, user.getName() + " est désormais Super Admin 👑", Toasty.LENGTH_SHORT).show();
                            }
                            loadUsers();
                        })
                        .show();
            }

            @Override
            public void onDemoteUser(User user) {
                if (userRepository.isPrimarySuperAdmin(user.getId())) {
                    Toasty.error(AdminActivity.this, "Impossible de rétrograder le Fondateur", Toasty.LENGTH_SHORT).show();
                    return;
                }

                boolean isOperatorSuperAdmin = userRepository.isSuperAdmin(sessionManager.getUserId());
                if (!isOperatorSuperAdmin) {
                    Toasty.error(AdminActivity.this, "Action réservée aux Super Admins", Toasty.LENGTH_SHORT).show();
                    return;
                }

                if (userRepository.isSuperAdmin(user.getId())) {
                    userRepository.removeSuperAdmin(user.getId(), sessionManager.getUserId());
                    userRepository.setSimpleAdmin(user.getId(), true);
                    Toasty.success(AdminActivity.this, getString(R.string.toast_demoted_simple_admin, user.getName()), Toasty.LENGTH_SHORT).show();
                    loadUsers();
                } else if (user.isAdmin()) {
                    userRepository.setSimpleAdmin(user.getId(), false);
                    Toasty.success(AdminActivity.this, getString(R.string.toast_demoted_simple_user, user.getName()), Toasty.LENGTH_SHORT).show();
                    loadUsers();
                }
            }
        });

        rvReports.setAdapter(reportsAdapter);
        adminEtSuperAdmin.setAdapter(usersAdapter);

        btnTabUsers.setOnClickListener(v -> {
            btnTabUsers.setBackgroundTintList(ColorStateList.valueOf(ContextCompat.getColor(this, R.color.color_dark_red)));
            btnTabUsers.setTextColor(Color.WHITE);
            btnTabReports.setBackgroundTintList(ColorStateList.valueOf(ContextCompat.getColor(this, R.color.color_light_grey)));
            btnTabReports.setTextColor(ContextCompat.getColor(this, R.color.color_dark_grey));
            adminEtSuperAdmin.setVisibility(View.VISIBLE);
            rvReports.setVisibility(View.GONE);
            loadUsers();
        });

        btnTabReports.setOnClickListener(v -> {
            btnTabReports.setBackgroundTintList(ColorStateList.valueOf(ContextCompat.getColor(this, R.color.color_dark_red)));
            btnTabReports.setTextColor(Color.WHITE);
            btnTabUsers.setBackgroundTintList(ColorStateList.valueOf(ContextCompat.getColor(this, R.color.color_light_grey)));
            btnTabUsers.setTextColor(ContextCompat.getColor(this, R.color.color_dark_grey));
            rvReports.setVisibility(View.VISIBLE);
            adminEtSuperAdmin.setVisibility(View.GONE);
            loadReports();
        });


        userRepository.syncAllUsersFromCloud(() -> {
            loadReports();
            loadUsers();
        });
    }

    private void loadReports() {
        if (adminViewModel != null) {
            adminViewModel.loadReports();
        } else {
            List<PostRepository.ReportItem> list = postRepository.getReports();
            reportsList.clear();
            reportsList.addAll(list);
            reportsAdapter.notifyDataSetChanged();
        }
    }

    private td.teladoum.baobab.viewmodels.AdminViewModel adminViewModel;

    private void setupAdminViewModelObservers() {
        if (adminViewModel == null) return;

        adminViewModel.getUsersLiveData().observe(this, users -> {
            if (users != null) {
                usersList.clear();
                usersList.addAll(users);
                if (usersAdapter != null) usersAdapter.notifyDataSetChanged();
                updateUserStatistics();
            }
        });

        adminViewModel.getReportsLiveData().observe(this, reports -> {
            if (reports != null) {
                reportsList.clear();
                reportsList.addAll(reports);
                if (reportsAdapter != null) reportsAdapter.notifyDataSetChanged();
            }
        });
    }

    private void loadUsers() {
        if (adminViewModel != null) {
            adminViewModel.loadUsers();
        } else {
            List<User> list = userRepository.getAllUsers();
            List<User> adminList = new ArrayList<>();
            for (User u : list) {
                if (userRepository.isPrimarySuperAdmin(u.getId()) || userRepository.isSuperAdmin(u.getId()) || u.isAdmin() || u.isFondateur()) {
                    adminList.add(u);
                }
            }
            usersList.clear();
            usersList.addAll(adminList);
            usersAdapter.notifyDataSetChanged();
            updateUserStatistics();
        }
    }

    private com.google.firebase.database.DataSnapshot dailyLoginsSnapshot = null;
    private final java.util.Map<Integer, User> realtimeUsersMap = new java.util.concurrent.ConcurrentHashMap<>();

    private com.google.firebase.database.DatabaseReference usersRef;
    private com.google.firebase.database.ValueEventListener usersListener;
    private com.google.firebase.database.DatabaseReference dailyLoginsRef;
    private com.google.firebase.database.ValueEventListener dailyLoginsListener;
    private com.google.firebase.database.DatabaseReference certificationRef;
    private com.google.firebase.database.ValueEventListener certificationListener;

    private void listenToRealtimeStatistics() {
        usersRef = com.google.firebase.database.FirebaseDatabase.getInstance().getReference("users");
        usersListener = new com.google.firebase.database.ValueEventListener() {
            @Override
            public void onDataChange(@NonNull com.google.firebase.database.DataSnapshot snapshot) {
                for (com.google.firebase.database.DataSnapshot snap : snapshot.getChildren()) {
                    try {
                        User u = snap.getValue(User.class);
                        if (u != null && u.getId() > 0) {
                            Boolean isOnlineObj = snap.child("isOnline").getValue(Boolean.class);
                            if (isOnlineObj == null) {
                                isOnlineObj = snap.child("online").getValue(Boolean.class);
                            }
                            if (isOnlineObj != null) {
                                u.setOnline(isOnlineObj);
                            }
                            realtimeUsersMap.put(u.getId(), u);
                            userRepository.cacheUser(u);
                        }
                    } catch (Exception ignored) {}
                }
                updateUserStatistics();
            }

            @Override
            public void onCancelled(@NonNull com.google.firebase.database.DatabaseError error) {}
        };
        usersRef.addValueEventListener(usersListener);

        dailyLoginsRef = com.google.firebase.database.FirebaseDatabase.getInstance().getReference("daily_logins");
        dailyLoginsListener = new com.google.firebase.database.ValueEventListener() {
            @Override
            public void onDataChange(@NonNull com.google.firebase.database.DataSnapshot snapshot) {
                dailyLoginsSnapshot = snapshot;
                updateUserStatistics();
            }

            @Override
            public void onCancelled(@NonNull com.google.firebase.database.DatabaseError error) {}
        };
        dailyLoginsRef.addValueEventListener(dailyLoginsListener);
    }

    private void updateUserStatistics() {
        TextView tvAdminStats = findViewById(R.id.tvAdminStats);
        if (tvAdminStats == null) return;

        List<User> list = userRepository.getAllUsers();
        for (User u : realtimeUsersMap.values()) {
            boolean exists = false;
            for (int i = 0; i < list.size(); i++) {
                if (list.get(i).getId() == u.getId()) {
                    list.set(i, u);
                    exists = true;
                    break;
                }
            }
            if (!exists) {
                list.add(u);
            }
        }

        int total = list.size();
        int male = 0;
        int female = 0;

        List<String> onlineUserNames = new ArrayList<>();

        for (User u : list) {
            String g = u.getGender();
            if (g != null) {
                String gl = g.toLowerCase().trim();
                if (gl.contains("masculin") || gl.equals("m") || gl.equals("homme")) {
                    male++;
                } else if (gl.contains("féminin") || gl.contains("feminin") || gl.equals("f") || gl.equals("femme")) {
                    female++;
                }
            }

            if (u.isOnline()) {
                String name = (u.getName() != null && !u.getName().trim().isEmpty()) ? u.getName() : u.getEmail();
                if (name != null && !onlineUserNames.contains(name)) {
                    onlineUserNames.add(name);
                }
            }
        }

        String todayStr = new SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).format(new java.util.Date());
        String currentMonthStr = new SimpleDateFormat("yyyy-MM", Locale.getDefault()).format(new java.util.Date());
        String currentYearStr = new SimpleDateFormat("yyyy", Locale.getDefault()).format(new java.util.Date());

        int dailyActive = 0;
        int monthlyActive = 0;
        int yearlyActive = 0;

        if (dailyLoginsSnapshot != null && dailyLoginsSnapshot.exists()) {
            for (com.google.firebase.database.DataSnapshot dateSnap : dailyLoginsSnapshot.getChildren()) {
                String dateKey = dateSnap.getKey();
                if (dateKey != null) {
                    int countOnDate = (int) dateSnap.getChildrenCount();

                    if (dateKey.equals(todayStr)) {
                        dailyActive += countOnDate;
                    }

                    if (dateKey.startsWith(currentMonthStr)) {
                        monthlyActive += countOnDate;
                    }

                    if (dateKey.startsWith(currentYearStr)) {
                        yearlyActive += countOnDate;
                    }
                }
            }
        }

        if (dailyActive < onlineUserNames.size()) {
            dailyActive = onlineUserNames.size();
        }
        if (monthlyActive < dailyActive) {
            monthlyActive = dailyActive;
        }
        if (yearlyActive < monthlyActive) {
            yearlyActive = total > monthlyActive ? total : monthlyActive;
        }

        java.util.Collections.sort(onlineUserNames, String.CASE_INSENSITIVE_ORDER);

        String statsText = getString(R.string.admin_stats_format, total, male, female, onlineUserNames.size(), dailyActive, monthlyActive, yearlyActive);

        tvAdminStats.setText(statsText);
        final List<String> currentOnlineNames = new ArrayList<>(onlineUserNames);
        tvAdminStats.setOnClickListener(v -> showOnlineUsersListDialog(currentOnlineNames));
    }

    private void setupViewModelObservers() {
        if (adminViewModel == null) return;

        adminViewModel.getUsersLiveData().observe(this, users -> {
            if (users != null) {
                usersList.clear();
                usersList.addAll(users);
                if (usersAdapter != null) usersAdapter.notifyDataSetChanged();
            }
        });

        adminViewModel.getReportsLiveData().observe(this, reports -> {
            if (reports != null) {
                reportsList.clear();
                reportsList.addAll(reports);
                if (reportsAdapter != null) reportsAdapter.notifyDataSetChanged();
            }
        });
    }

    private void showOnlineUsersListDialog(List<String> names) {
        if (names == null || names.isEmpty()) {
            new AlertDialog.Builder(this)
                    .setTitle(getString(R.string.dialog_title_online_users, 0))
                    .setMessage(getString(R.string.dialog_msg_no_users_online))
                    .setPositiveButton(getString(R.string.btn_close), null)
                    .show();
            return;
        }

        java.util.Collections.sort(names, String.CASE_INSENSITIVE_ORDER);

        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < names.size(); i++) {
            if (i > 0) sb.append("\n\n");
            sb.append((i + 1)).append(". ").append(names.get(i));
        }

        android.widget.ScrollView scrollView = new android.widget.ScrollView(this);
        int padding = (int) (16 * getResources().getDisplayMetrics().density);
        scrollView.setPadding(padding, padding, padding, padding);

        TextView tvContent = new TextView(this);
        tvContent.setText(sb.toString());
        tvContent.setTextSize(15f);
        tvContent.setTextColor(ContextCompat.getColor(this, R.color.colorPrimary));
        tvContent.setTypeface(null, android.graphics.Typeface.BOLD);

        scrollView.addView(tvContent);

        new AlertDialog.Builder(this)
                .setTitle(getString(R.string.dialog_title_online_users, names.size()))
                .setView(scrollView)
                .setPositiveButton(getString(R.string.btn_close), null)
                .show();
    }

    private void listenToCertificationRequests() {
        certificationRef = com.google.firebase.database.FirebaseDatabase.getInstance().getReference("certification_requests");
        certificationListener = new com.google.firebase.database.ValueEventListener() {
            @Override
            public void onDataChange(@NonNull com.google.firebase.database.DataSnapshot snapshot) {
                // Background listener
            }

            @Override
            public void onCancelled(@NonNull com.google.firebase.database.DatabaseError error) {}
        };
        certificationRef.addValueEventListener(certificationListener);
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        if (usersRef != null && usersListener != null) {
            usersRef.removeEventListener(usersListener);
        }
        if (dailyLoginsRef != null && dailyLoginsListener != null) {
            dailyLoginsRef.removeEventListener(dailyLoginsListener);
        }
        if (certificationRef != null && certificationListener != null) {
            certificationRef.removeEventListener(certificationListener);
        }
    }

    private void showCertificationReviewDialog(List<java.util.Map<String, Object>> requests) {
        if (requests == null || requests.isEmpty()) return;

        String[] items = new String[requests.size()];
        for (int i = 0; i < requests.size(); i++) {
            java.util.Map<String, Object> req = requests.get(i);
            String userName = (String) req.get("userName");
            if (userName == null || userName.isEmpty()) userName = "Utilisateur";
            String docType = (String) req.get("docType");
            if (docType == null || docType.isEmpty()) docType = "Document";
            String fullName = (String) req.get("fullNameOnDoc");

            items[i] = "🌟 " + userName + " (" + docType + (fullName != null && !fullName.isEmpty() ? " - " + fullName : "") + ")";
        }

        SessionManager sm = new SessionManager(this);
        new AlertDialog.Builder(this)
                .setTitle(getString(R.string.dialog_title_certification_requests, requests.size()))
                .setItems(items, (dialog, which) -> {
                    java.util.Map<String, Object> req = requests.get(which);
                    Object userIdObj = req.get("userId");
                    int targetUserId = 0;
                    if (userIdObj instanceof Number) {
                        targetUserId = ((Number) userIdObj).intValue();
                    }
                    final int finalTargetUserId = targetUserId;
                    String targetUserName = (String) req.get("userName");
                    if (targetUserName == null || targetUserName.isEmpty()) targetUserName = "Utilisateur";
                    final String finalTargetUserName = targetUserName;

                    if (finalTargetUserId <= 0) {
                        Toasty.error(AdminActivity.this, getString(R.string.toast_invalid_user_id), Toast.LENGTH_SHORT).show();
                        return;
                    }

                    String[] actions = {"Approuver", "Refuser"};
                    new AlertDialog.Builder(this)
                            .setTitle(getString(R.string.dialog_title_request_from, finalTargetUserName))
                            .setItems(actions, (dialog2, whichAction) -> {
                                if (whichAction == 0) {
                                    userRepository.setUserVerified(finalTargetUserId, true);
                                    com.google.firebase.database.FirebaseDatabase.getInstance().getReference("certification_requests").child(String.valueOf(finalTargetUserId)).removeValue();
                                    notificationRepository.addNotification(finalTargetUserId, sm.getUserId(), "CERTIFICATION_APPROVED", "USER", finalTargetUserId, "🎉 Félicitations ! Votre compte a été certifié et a obtenu le Badge Bleu 🌟 !");
                                    Toasty.success(AdminActivity.this, "Certification approuvée pour " + finalTargetUserName + " 🌟", Toast.LENGTH_SHORT).show();
                                    loadUsers();
                                } else {
                                    com.google.firebase.database.FirebaseDatabase.getInstance().getReference("certification_requests").child(String.valueOf(finalTargetUserId)).removeValue();
                                    notificationRepository.addNotification(finalTargetUserId, sm.getUserId(), "CERTIFICATION_REJECTED", "USER", finalTargetUserId, "Votre demande de certification bleue n'a pas été retenue.");
                                    Toasty.info(AdminActivity.this, getString(R.string.toast_request_declined), Toast.LENGTH_SHORT).show();
                                }
                            })
                            .show();
                })
                .setNegativeButton(getString(R.string.cancel), null)
                .show();
    }

    private void showNominateSuperAdminDialog() {
        SessionManager sm = new SessionManager(this);
        td.teladoum.baobab.repositories.FriendRepository friendRepository = new td.teladoum.baobab.repositories.FriendRepository(this);
        List<User> friends = friendRepository.getFriendsList(sm.getUserId(), null);
        List<User> candidates = new ArrayList<>();
        for (User u : friends) {
            if (u.getId() != sm.getUserId() && !u.isAdmin() && !userRepository.isSuperAdmin(u.getId()) && !userRepository.isPrimarySuperAdmin(u.getId())) {
                candidates.add(u);
            }
        }

        if (candidates.isEmpty()) {
            Toasty.info(this, getString(R.string.toast_no_other_users_available), Toast.LENGTH_SHORT).show();
            return;
        }

        String[] candidateNames = new String[candidates.size()];
        for (int i = 0; i < candidates.size(); i++) {
            User c = candidates.get(i);
            candidateNames[i] = (c.getName() != null ? c.getName() : c.getEmail()) + " (" + (userRepository.isPrimarySuperAdmin(c.getId()) ? "Fondateur" : (userRepository.isSuperAdmin(c.getId()) ? "Super Admin" : (c.isAdmin() ? "Admin" : "Membre"))) + ")";
        }

        new AlertDialog.Builder(this)
                .setTitle(getString(R.string.dialog_title_nominate_user))
                .setItems(candidateNames, (dialog, which) -> {
                    User chosen = candidates.get(which);
                    boolean isPrimary = userRepository.isPrimarySuperAdmin(sm.getUserId());
                    if (isPrimary) {
                        String[] options = {"Nommer Super Admin", "Nommer Admin"};
                        new AlertDialog.Builder(this)
                                .setTitle(getString(R.string.dialog_title_role_for, chosen.getName()))
                                .setItems(options, (dialog2, whichOption) -> {
                                    if (whichOption == 0) {
                                        String[] roles = {"Nommer Super Admin (Intérim)", "Transférer Fondateur"};
                                        new AlertDialog.Builder(this)
                                                .setTitle(getString(R.string.dialog_title_select_super_admin_role))
                                                .setItems(roles, (dialog3, whichRole) -> {
                                                    if (whichRole == 0) {
                                                        userRepository.appointSuperAdmin(chosen.getId());
                                                        Toasty.success(AdminActivity.this, chosen.getName() + " est désormais Super Admin (Intérim) 👑", Toasty.LENGTH_SHORT).show();
                                                    } else {
                                                        userRepository.transferPrimarySuperAdmin(chosen.getId());
                                                        Toasty.success(AdminActivity.this, chosen.getName() + " est désormais le Fondateur 👑", Toast.LENGTH_LONG).show();
                                                    }
                                                    loadUsers();
                                                })
                                                .show();
                                    } else {
                                        userRepository.setSimpleAdmin(chosen.getId(), true);
                                        Toasty.success(AdminActivity.this, chosen.getName() + " est désormais Administrateur 🛡️", Toasty.LENGTH_SHORT).show();
                                        loadUsers();
                                    }
                                })
                                .show();
                    } else {
                        userRepository.setSimpleAdmin(chosen.getId(), true);
                        Toasty.success(AdminActivity.this, chosen.getName() + " est désormais Administrateur 🛡️", Toasty.LENGTH_SHORT).show();
                        loadUsers();
                    }
                })
                .setNegativeButton(getString(R.string.cancel), null)
                .show();
    }



    @Override
    public boolean onSupportNavigateUp() {
        finish();
        return true;
    }

    private String currentAnnouncementText = null;

    private void listenToAnnouncementState() {
        Button publierAnnonce = findViewById(R.id.publierAnnonce);
        View layoutExistingAnnouncement = findViewById(R.id.layoutExistingAnnouncement);
        TextView tvAnnouncementContent = findViewById(R.id.tvAnnouncementContent);
        Button btnEditAnnouncement = findViewById(R.id.btnEditAnnouncement);
        Button btnDeleteAnnouncement = findViewById(R.id.btnDeleteAnnouncement);

        com.google.firebase.database.FirebaseDatabase.getInstance().getReference("app_announcement")
                .addValueEventListener(new com.google.firebase.database.ValueEventListener() {
                    @Override
                    public void onDataChange(@NonNull com.google.firebase.database.DataSnapshot snapshot) {
                        String note = null;
                        long timestamp = 0;
                        if (snapshot.hasChild("text")) {
                            note = snapshot.child("text").getValue(String.class);
                            Long ts = snapshot.child("timestamp").getValue(Long.class);
                            if (ts != null) timestamp = ts;
                        } else {
                            note = snapshot.getValue(String.class);
                        }

                        long THREE_DAYS_MS = 3 * 24 * 60 * 60 * 1000L;
                        if (timestamp > 0 && (System.currentTimeMillis() - timestamp) > THREE_DAYS_MS) {
                            snapshot.getRef().removeValue();
                            note = null;
                        }

                        currentAnnouncementText = note;

                        if (note != null && !note.trim().isEmpty()) {
                            if (publierAnnonce != null) publierAnnonce.setVisibility(View.GONE);
                            if (layoutExistingAnnouncement != null) layoutExistingAnnouncement.setVisibility(View.VISIBLE);
                            if (tvAnnouncementContent != null) tvAnnouncementContent.setText(note);
                        } else {
                            if (publierAnnonce != null) publierAnnonce.setVisibility(View.VISIBLE);
                            if (layoutExistingAnnouncement != null) layoutExistingAnnouncement.setVisibility(View.GONE);
                        }
                    }

                    @Override
                    public void onCancelled(@NonNull com.google.firebase.database.DatabaseError error) {}
                });

        if (btnEditAnnouncement != null) {
            btnEditAnnouncement.setOnClickListener(v -> showEditAnnouncementDialog());
        }

        if (btnDeleteAnnouncement != null) {
            btnDeleteAnnouncement.setOnClickListener(v -> showDeleteAnnouncementConfirmDialog());
        }
    }

    private void showEditAnnouncementDialog() {
        android.widget.LinearLayout container = new android.widget.LinearLayout(this);
        container.setOrientation(android.widget.LinearLayout.VERTICAL);
        int padding = (int) (16 * getResources().getDisplayMetrics().density);
        container.setPadding(padding, padding, padding, padding);

        final EditText input = new EditText(this);
        input.setHint(getString(R.string.admin_announcement_hint));
        if (currentAnnouncementText != null) {
            input.setText(currentAnnouncementText);
        }
        container.addView(input);

        new AlertDialog.Builder(this)
                .setTitle(getString(R.string.dialog_title_edit_announcement))
                .setView(container)
                .setPositiveButton(getString(R.string.btn_save), (dialog, which) -> {
                    String note = input.getText().toString().trim();
                    if (!note.isEmpty()) {
                        java.util.Map<String, Object> map = new java.util.HashMap<>();
                        map.put("text", note);
                        map.put("timestamp", System.currentTimeMillis());

                        com.google.firebase.database.FirebaseDatabase.getInstance().getReference("app_announcement")
                                .setValue(map)
                                .addOnCompleteListener(task -> {
                                    if (task.isSuccessful()) {
                                        Toasty.success(this, getString(R.string.toast_announcement_updated), Toasty.LENGTH_SHORT).show();
                                    } else {
                                        Toasty.error(this, getString(R.string.toast_profile_update_error), Toasty.LENGTH_SHORT).show();
                                    }
                                });
                    }
                })
                .setNegativeButton(getString(R.string.cancel), null)
                .show();
    }

    private void showDeleteAnnouncementConfirmDialog() {
        new AlertDialog.Builder(this)
                .setTitle(getString(R.string.dialog_title_delete_announcement))
                .setMessage(getString(R.string.dialog_msg_delete_announcement))
                .setPositiveButton(getString(R.string.delete), (dialog, which) -> {
                    com.google.firebase.database.FirebaseDatabase.getInstance().getReference("app_announcement")
                            .removeValue()
                            .addOnCompleteListener(task -> {
                                if (task.isSuccessful()) {
                                    Toasty.success(this, getString(R.string.toast_announcement_deleted), Toasty.LENGTH_SHORT).show();
                                } else {
                                    Toasty.error(this, getString(R.string.toast_publish_error), Toasty.LENGTH_SHORT).show();
                                }
                            });
                })
                .setNegativeButton(getString(R.string.cancel), null)
                .show();
    }

    private void showPublishSimpleAnnouncementDialog() {
        android.widget.LinearLayout container = new android.widget.LinearLayout(this);
        container.setOrientation(android.widget.LinearLayout.VERTICAL);
        int padding = (int) (16 * getResources().getDisplayMetrics().density);
        container.setPadding(padding, padding, padding, padding);

        final EditText input = new EditText(this);
        input.setHint(getString(R.string.admin_announcement_hint));
        container.addView(input);

        new AlertDialog.Builder(this)
                .setTitle(getString(R.string.publier_une_annonce))
                .setView(container)
                .setPositiveButton(getString(R.string.publish_action), (dialog, which) -> {
                    String note = input.getText().toString().trim();
                    if (!note.isEmpty()) {
                        java.util.Map<String, Object> map = new java.util.HashMap<>();
                        map.put("text", note);
                        map.put("timestamp", System.currentTimeMillis());

                        com.google.firebase.database.FirebaseDatabase.getInstance().getReference("app_announcement")
                                .setValue(map)
                                .addOnCompleteListener(task -> {
                                    if (task.isSuccessful()) {
                                        Toasty.success(this, getString(R.string.toast_announcement_published), Toasty.LENGTH_SHORT).show();
                                    } else {
                                        Toasty.error(this, getString(R.string.toast_publish_error), Toasty.LENGTH_SHORT).show();
                                    }
                                });
                    }
                })
                .setNegativeButton(getString(R.string.cancel), null)
                .show();
    }

    private void showPublishUpdateDialog() {
        android.widget.LinearLayout container = new android.widget.LinearLayout(this);
        container.setOrientation(android.widget.LinearLayout.VERTICAL);
        int padding = (int) (16 * getResources().getDisplayMetrics().density);
        container.setPadding(padding, padding, padding, padding);

        final EditText input = new EditText(this);
        input.setHint(getString(R.string.admin_announcement_hint));
        input.setText(R.string.new_version_available);
        container.addView(input);

        new AlertDialog.Builder(this)
                .setTitle(getString(R.string.admin_publierUpdate))
                .setView(container)
                .setPositiveButton(getString(R.string.publish_action), (dialog, which) -> {
                    String note = input.getText().toString().trim();
                    if (!note.isEmpty()) {
                        java.util.Map<String, Object> map = new java.util.HashMap<>();
                        map.put("text", note);
                        map.put("timestamp", System.currentTimeMillis());

                        com.google.firebase.database.FirebaseDatabase.getInstance().getReference("app_announcement")
                                .setValue(map)
                                .addOnCompleteListener(task -> {
                                    if (task.isSuccessful()) {
                                        Toasty.success(this, getString(R.string.toast_update_announcement_published), Toasty.LENGTH_SHORT).show();
                                    } else {
                                        Toasty.error(this, getString(R.string.toast_publish_error), Toasty.LENGTH_SHORT).show();
                                    }
                                });
                    }
                })
                .setNegativeButton(getString(R.string.cancel), null)
                .show();
    }



    private interface OnReportActionListener {
        void onDeletePost(PostRepository.ReportItem item);
        void onDismiss(PostRepository.ReportItem item);
    }

    private interface OnUserActionListener {
        void onSuspendUser(User user);
        void onLimitShare(User user);
        void onToggleAdmin(User user);
        void onDemoteUser(User user);
    }

    private static class ReportsAdapter extends RecyclerView.Adapter<ReportsAdapter.ViewHolder> {
        private final List<PostRepository.ReportItem> list;
        private final OnReportActionListener listener;

        public ReportsAdapter(List<PostRepository.ReportItem> list, OnReportActionListener listener) {
            this.list = list;
            this.listener = listener;
        }

        @NonNull
        @Override
        public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            View v = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_report, parent, false);
            return new ViewHolder(v);
        }

        @Override
        public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
            PostRepository.ReportItem item = list.get(position);
            Context ctx = holder.itemView.getContext();
            holder.tvReportReporter.setText(ctx.getString(R.string.reported_by_format, (item.reporterName != null ? item.reporterName : "Utilisateur")));
            holder.tvReportReason.setText(ctx.getString(R.string.report_reason_format, (item.reason != null && !item.reason.isEmpty() ? item.reason : "Contenu inapproprié")));
            holder.tvReportContent.setText(item.postContent != null ? item.postContent : "(Média ou contenu vide)");

            if (item.imagePath != null && !item.imagePath.trim().isEmpty()) {
                holder.imgReportImage.setVisibility(View.VISIBLE);
                ImageUtils.loadFullImage(holder.itemView.getContext(), item.imagePath, holder.imgReportImage);
            } else if (item.videoPath != null && !item.videoPath.trim().isEmpty()) {
                holder.imgReportImage.setVisibility(View.VISIBLE);
                ImageUtils.loadVideoThumbnail(holder.itemView.getContext(), item.videoPath, holder.imgReportImage);
            } else {
                holder.imgReportImage.setVisibility(View.GONE);
            }

            holder.btnDeletePost.setOnClickListener(v -> {
                if (listener != null) listener.onDeletePost(item);
            });

            holder.btnDismissReport.setOnClickListener(v -> {
                if (listener != null) listener.onDismiss(item);
            });
        }

        @Override
        public int getItemCount() {
            return list.size();
        }

        static class ViewHolder extends RecyclerView.ViewHolder {
            TextView tvReportReporter, tvReportReason, tvReportContent;
            ImageView imgReportImage;
            Button btnDeletePost, btnDismissReport;

            public ViewHolder(@NonNull View itemView) {
                super(itemView);
                tvReportReporter = itemView.findViewById(R.id.tvReportReporter);
                tvReportReason = itemView.findViewById(R.id.tvReportReason);
                tvReportContent = itemView.findViewById(R.id.tvReportContent);
                imgReportImage = itemView.findViewById(R.id.imgReportImage);
                btnDeletePost = itemView.findViewById(R.id.btnDeletePost);
                btnDismissReport = itemView.findViewById(R.id.btnDismissReport);
            }
        }
    }

    private static class UsersAdapter extends RecyclerView.Adapter<UsersAdapter.ViewHolder> {
        private final List<User> list;
        private final UserRepository userRepository;
        private final int currentUserId;
        private final OnUserActionListener listener;
        private boolean showAdminAndLimit = false;

        public UsersAdapter(List<User> list, UserRepository userRepository, int currentUserId, OnUserActionListener listener) {
            this.list = list;
            this.userRepository = userRepository;
            this.currentUserId = currentUserId;
            this.listener = listener;
        }

        public void setShowAdminAndLimit(boolean show) {
            this.showAdminAndLimit = show;
            notifyDataSetChanged();
        }

        @NonNull
        @Override
        public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            View v = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_admin_user, parent, false);
            return new ViewHolder(v);
        }

        @Override
        public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
            User user = list.get(position);
            holder.tvUserName.setText(user.getName() != null ? user.getName() : "Utilisateur #" + user.getId());
            holder.tvUserEmail.setText(user.getEmail() != null ? user.getEmail() : "");

            if (user.getId() == 1) {
                holder.tvUserStatus.setText(R.string.super_admin);
                holder.tvUserStatus.setBackgroundColor(ContextCompat.getColor(holder.itemView.getContext(), R.color.color_status_yellow_bg));
                holder.tvUserStatus.setTextColor(ContextCompat.getColor(holder.itemView.getContext(), R.color.color_status_yellow_text));
                holder.layoutActionRow1.setVisibility(View.GONE);
                holder.layoutActionRow2.setVisibility(View.GONE);
            } else {
                holder.layoutActionRow1.setVisibility(showAdminAndLimit ? View.VISIBLE : View.GONE);
                holder.layoutActionRow2.setVisibility(View.VISIBLE);
                holder.btnToggleAdmin.setVisibility(showAdminAndLimit ? View.VISIBLE : View.GONE);
                holder.btnLimitShare.setVisibility(showAdminAndLimit ? View.VISIBLE : View.GONE);
                holder.btnSuspendUser.setVisibility(View.VISIBLE);

                boolean isOperatorSuperAdmin = userRepository != null && userRepository.isSuperAdmin(currentUserId);
                if (isOperatorSuperAdmin && (userRepository.isSuperAdmin(user.getId()) || user.isAdmin())) {
                    holder.btnDemoteUser.setVisibility(View.VISIBLE);
                } else {
                    holder.btnDemoteUser.setVisibility(View.GONE);
                }

                if (userRepository != null && userRepository.isSuperAdmin(user.getId())) {
                    holder.tvUserStatus.setText(R.string.super_admin);
                    holder.tvUserStatus.setBackgroundColor(ContextCompat.getColor(holder.itemView.getContext(), R.color.color_status_yellow_bg));
                    holder.tvUserStatus.setTextColor(ContextCompat.getColor(holder.itemView.getContext(), R.color.color_status_yellow_text));
                    holder.btnToggleAdmin.setText(R.string.demote);
                } else if (user.isAdmin()) {
                    holder.tvUserStatus.setText(R.string.simple_admin);
                    holder.tvUserStatus.setBackgroundColor(ContextCompat.getColor(holder.itemView.getContext(), R.color.color_status_blue_bg));
                    holder.tvUserStatus.setTextColor(ContextCompat.getColor(holder.itemView.getContext(), R.color.color_status_blue_text));
                    holder.btnToggleAdmin.setText(R.string.demote);
                } else if (user.isSuspended()) {
                    holder.tvUserStatus.setText(R.string.suspended);
                    holder.tvUserStatus.setBackgroundColor(ContextCompat.getColor(holder.itemView.getContext(), R.color.color_status_red_bg));
                    holder.tvUserStatus.setTextColor(ContextCompat.getColor(holder.itemView.getContext(), R.color.color_dark_red));
                    holder.btnSuspendUser.setText(R.string.reactivate);
                    holder.btnToggleAdmin.setText(R.string.promote);
                } else {
                    holder.tvUserStatus.setText(R.string.active);
                    holder.tvUserStatus.setBackgroundColor(ContextCompat.getColor(holder.itemView.getContext(), R.color.color_status_green_bg));
                    holder.tvUserStatus.setTextColor(ContextCompat.getColor(holder.itemView.getContext(), R.color.colorPrimary));
                    holder.btnSuspendUser.setText(R.string.suspend);
                    holder.btnToggleAdmin.setText(R.string.promote);
                }
            }

            StringBuilder restrictionText = new StringBuilder();
            if (user.isSuspended() && user.getSuspensionReason() != null) {
                restrictionText.append("Raison suspension: ").append(user.getSuspensionReason());
            }
            if (user.getShareLimitedUntil() != null) {
                if (restrictionText.length() > 0) restrictionText.append(" | ");
                restrictionText.append("Partage limité jusqu'au: ").append(user.getShareLimitedUntil());
            }

            if (restrictionText.length() > 0) {
                holder.tvUserRestriction.setText(restrictionText.toString());
                holder.tvUserRestriction.setVisibility(View.VISIBLE);
            } else {
                holder.tvUserRestriction.setVisibility(View.GONE);
            }

            holder.btnSuspendUser.setOnClickListener(v -> {
                if (listener != null) listener.onSuspendUser(user);
            });

            holder.btnLimitShare.setOnClickListener(v -> {
                if (listener != null) listener.onLimitShare(user);
            });

            holder.btnToggleAdmin.setOnClickListener(v -> {
                if (listener != null) listener.onToggleAdmin(user);
            });

            holder.btnDemoteUser.setOnClickListener(v -> {
                if (listener != null) listener.onDemoteUser(user);
            });

            holder.btnDemoteUser.setOnClickListener(v -> {
                if (listener != null) listener.onDemoteUser(user);
            });
        }

        @Override
        public int getItemCount() {
            return list.size();
        }

        static class ViewHolder extends RecyclerView.ViewHolder {
            TextView tvUserName, tvUserEmail, tvUserStatus, tvUserRestriction;
            Button btnSuspendUser, btnLimitShare, btnToggleAdmin, btnDemoteUser;
            View layoutActionRow1, layoutActionRow2;

            public ViewHolder(@NonNull View itemView) {
                super(itemView);
                tvUserName = itemView.findViewById(R.id.tvUserNameAdmin);
                tvUserEmail = itemView.findViewById(R.id.tvUserEmail);
                tvUserStatus = itemView.findViewById(R.id.tvUserStatus);
                tvUserRestriction = itemView.findViewById(R.id.tvUserRestriction);
                btnSuspendUser = itemView.findViewById(R.id.btnSuspendUser);
                btnLimitShare = itemView.findViewById(R.id.btnLimitShare);
                btnToggleAdmin = itemView.findViewById(R.id.btnToggleAdmin);
                btnDemoteUser = itemView.findViewById(R.id.btnDemoteUser);
                layoutActionRow1 = itemView.findViewById(R.id.layoutActionRow1);
                layoutActionRow2 = itemView.findViewById(R.id.layoutActionRow2);
            }
        }
    }

    private void showManageBlueBadgesDialog() {
        String[] choices = {
            getString(R.string.admin_cert_request_option_1),
            getString(R.string.admin_cert_request_option_2)
        };
        new AlertDialog.Builder(this)
                .setTitle(getString(R.string.admin_cert_management_title))
                .setItems(choices, (dialog, which) -> {
                    if (which == 0) {
                        Intent intent = new Intent(AdminActivity.this, CertificationActivity.class);
                        startActivity(intent);
                    } else if (which == 1) {
                        showVerifiedUsersDialog();
                    }
                })
                .show();
    }

    private void loadCertificationRequestsAndShow() {
        com.google.firebase.database.FirebaseDatabase.getInstance().getReference("certification_requests")
                .addListenerForSingleValueEvent(new com.google.firebase.database.ValueEventListener() {
                    @Override
                    public void onDataChange(@NonNull com.google.firebase.database.DataSnapshot snapshot) {
                        List<java.util.Map<String, Object>> requests = new ArrayList<>();
                        for (com.google.firebase.database.DataSnapshot snap : snapshot.getChildren()) {
                            try {
                                Object val = snap.getValue();
                                java.util.Map<String, Object> map = new java.util.HashMap<>();
                                if (val instanceof java.util.Map) {
                                    map.putAll((java.util.Map<String, Object>) val);
                                } else {
                                    Long uIdLong = snap.child("userId").getValue(Long.class);
                                    Integer uIdInt = snap.child("userId").getValue(Integer.class);
                                    long uId = uIdLong != null ? uIdLong : (uIdInt != null ? uIdInt : 0L);
                                    map.put("userId", uId);
                                    map.put("userName", snap.child("userName").getValue(String.class));
                                    map.put("userEmail", snap.child("userEmail").getValue(String.class));
                                    map.put("fullNameOnDoc", snap.child("fullNameOnDoc").getValue(String.class));
                                    map.put("docType", snap.child("docType").getValue(String.class));
                                    map.put("docNumber", snap.child("docNumber").getValue(String.class));
                                }

                                Object uIdObj = map.get("userId");
                                int uId = 0;
                                if (uIdObj instanceof Number) {
                                    uId = ((Number) uIdObj).intValue();
                                }
                                if (uId > 0) {
                                    requests.add(map);
                                }
                            } catch (Exception e) {
                                android.util.Log.e("AdminActivity", "Error parsing request snapshot: " + e.getMessage());
                            }
                        }
                        if (requests.isEmpty()) {
                            Toasty.info(AdminActivity.this, getString(R.string.empty_certification_requests), Toast.LENGTH_SHORT).show();
                        } else {
                            showCertificationReviewDialog(requests);
                        }
                    }

                    @Override
                    public void onCancelled(@NonNull com.google.firebase.database.DatabaseError error) {
                        Toasty.error(AdminActivity.this, getString(R.string.admin_cert_loading_error_format, error.getMessage()), Toast.LENGTH_SHORT).show();
                    }
                });
    }

    private void showVerifiedUsersDialog() {
        List<User> allUsers = userRepository.getAllUsers();
        List<User> verifiedUsers = new ArrayList<>();
        for (User u : allUsers) {
            if (u.isVerified()) {
                if (!userRepository.isSuperAdmin(u.getId()) && u.getId() != 1 && !userRepository.isPrimarySuperAdmin(u.getId()) && !u.isFondateur()) {
                    verifiedUsers.add(u);
                }
            }
        }

        if (verifiedUsers.isEmpty()) {
            Toasty.info(this, getString(R.string.admin_toast_no_verified_users), Toast.LENGTH_SHORT).show();
            return;
        }

        String[] names = new String[verifiedUsers.size()];
        for (int i = 0; i < verifiedUsers.size(); i++) {
            User u = verifiedUsers.get(i);
            names[i] = "🌟 " + (u.getName() != null ? u.getName() : "Utilisateur") + " (" + u.getEmail() + ")";
        }

        SessionManager sm = new SessionManager(this);
        new AlertDialog.Builder(this)
                .setTitle(getString(R.string.admin_verified_users_title_format, verifiedUsers.size()))
                .setItems(names, (dialog, which) -> {
                    User target = verifiedUsers.get(which);
                    new AlertDialog.Builder(this)
                            .setTitle(getString(R.string.admin_revoke_blue_badge_title))
                            .setMessage(getString(R.string.admin_cert_revoke_message_format, target.getName()))
                            .setPositiveButton(getString(R.string.admin_btn_revoke_badge), (d, w) -> {
                                if (userRepository.isPrimarySuperAdmin(target.getId()) || target.isFondateur() || target.getId() == 1) {
                                    Toasty.error(AdminActivity.this, getString(R.string.toast_cannot_revoke_primary_certification), Toast.LENGTH_SHORT).show();
                                    return;
                                }
                                userRepository.setUserVerified(target.getId(), false);
                                notificationRepository.addNotification(target.getId(), sm.getUserId(), "CERTIFICATION_REVOKED", "USER", target.getId(), "Votre badge bleu de certification a été retiré par un administrateur.");
                                Toasty.success(AdminActivity.this, getString(R.string.admin_toast_badge_revoked_format, target.getName()), Toast.LENGTH_SHORT).show();
                            })
                            .setNegativeButton(getString(R.string.cancel), null)
                            .show();
                })
                .show();
    }
}

