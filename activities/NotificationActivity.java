package td.teladoum.baobab.activities;

import android.content.Intent;
import android.os.Bundle;
import android.view.Menu;
import android.view.MenuItem;
import android.view.View;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.Toolbar;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsControllerCompat;
import androidx.lifecycle.ViewModelProvider;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import androidx.swiperefreshlayout.widget.SwipeRefreshLayout;

import java.util.ArrayList;
import java.util.List;

import es.dmoral.toasty.Toasty;
import td.teladoum.baobab.R;
import td.teladoum.baobab.adapters.NotificationAdapter;
import td.teladoum.baobab.data.repository.RepositoryCallback;
import td.teladoum.baobab.models.AppNotification;
import td.teladoum.baobab.repositories.NotificationRepository;
import td.teladoum.baobab.ui.notifications.NotificationViewModel;
import td.teladoum.baobab.utils.SessionManager;

/** Ecran des notifications, alimente par un unique NotificationViewModel. */
public class NotificationActivity extends AppCompatActivity {

    private RecyclerView rvNotifications;
    private View layoutEmptyNotifications;
    private SwipeRefreshLayout swipeRefreshNotifications;
    private NotificationViewModel viewModel;
    private NotificationRepository notificationRepository;
    private SessionManager sessionManager;
    private NotificationAdapter adapter;
    private final List<AppNotification> notificationList = new ArrayList<>();
    private boolean firstResume = true;
    private boolean loading = true;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_notification);
        td.teladoum.baobab.utils.WindowUtils.setupEdgeToEdge(this);

        WindowInsetsControllerCompat controller = WindowCompat.getInsetsController(
                getWindow(), getWindow().getDecorView());
        if (controller != null) {
            controller.setAppearanceLightStatusBars(true);
            controller.setAppearanceLightNavigationBars(true);
        }

        Toolbar toolbar = findViewById(R.id.toolbarNotifications);
        setSupportActionBar(toolbar);
        if (getSupportActionBar() != null) {
            getSupportActionBar().setDisplayHomeAsUpEnabled(true);
            getSupportActionBar().setTitle(getString(R.string.title_notifications));
        }

        sessionManager = new SessionManager(this);
        notificationRepository = new NotificationRepository(this);
        rvNotifications = findViewById(R.id.rvNotifications);
        layoutEmptyNotifications = findViewById(R.id.layoutEmptyNotifications);
        swipeRefreshNotifications = findViewById(R.id.swipeRefreshNotifications);

        rvNotifications.setLayoutManager(new LinearLayoutManager(this));
        rvNotifications.setHasFixedSize(true);

        adapter = new NotificationAdapter(
                this,
                notificationList,
                notification -> {
                    if (notification == null) return;
                    markNotificationRead(notification);
                    openNotificationTarget(notification);
                },
                () -> Toasty.info(this,
                        getString(R.string.toast_loading_previous_notifications),
                        Toasty.LENGTH_SHORT).show()
        );
        rvNotifications.setAdapter(adapter);

        viewModel = new ViewModelProvider(this).get(NotificationViewModel.class);
        viewModel.getNotificationsLiveData().observe(this, this::refreshNotifications);
        viewModel.getLoadingLiveData().observe(this, isLoading -> {
            loading = Boolean.TRUE.equals(isLoading);
            if (!loading && swipeRefreshNotifications != null) {
                swipeRefreshNotifications.setRefreshing(false);
            }
            updateEmptyState();
        });

        if (swipeRefreshNotifications != null) {
            swipeRefreshNotifications.setOnRefreshListener(this::loadNotifications);
        }

        td.teladoum.baobab.helpers.BottomNavigationHelper.setupBottomNavigation(
                this, td.teladoum.baobab.helpers.BottomNavigationHelper.TAB_NOTIFICATIONS);
        loadNotifications();
    }

    private void loadNotifications() {
        int userId = sessionManager.getUserId();
        if (userId <= 0) {
            refreshNotifications(new ArrayList<>());
            if (swipeRefreshNotifications != null) {
                swipeRefreshNotifications.setRefreshing(false);
            }
            return;
        }
        viewModel.loadNotifications(userId);
    }

    private void refreshNotifications(List<AppNotification> notifications) {
        notificationList.clear();
        if (notifications != null) {
            notificationList.addAll(notifications);
        }
        if (adapter != null) adapter.updateData(notificationList);
        updateEmptyState();
    }

    private void updateEmptyState() {
        boolean empty = notificationList.isEmpty();
        if (layoutEmptyNotifications != null) {
            layoutEmptyNotifications.setVisibility(empty && !loading ? View.VISIBLE : View.GONE);
        }
        if (rvNotifications != null) {
            rvNotifications.setVisibility(empty ? View.GONE : View.VISIBLE);
        }
    }

    private void markNotificationRead(AppNotification notification) {
        if (notification.isRead()) return;
        notificationRepository.markAsRead(notification.getId(), new RepositoryCallback<Boolean>() {
            @Override
            public void onSuccess(Boolean result) {
                if (isFinishing() || isDestroyed()) return;
                notification.setRead(true);
                // La position brute de notificationList n'est pas la position dans
                // l'adapter (il contient egalement des en-tetes et un pied de page).
                adapter.updateData(new ArrayList<>(notificationList));
            }

            @Override
            public void onError(String message, Exception error) {
                if (isFinishing() || isDestroyed()) return;
                Toasty.error(NotificationActivity.this,
                        message != null ? message : "Marquage impossible",
                        Toasty.LENGTH_SHORT).show();
            }
        });
    }

    private void openNotificationTarget(AppNotification notification) {
        String targetType = notification.getTargetType();
        String type = notification.getType();
        Intent intent;

        if ("POST".equalsIgnoreCase(targetType)
                || "POST_LIKE".equals(type)
                || "POST_REACTION".equals(type)
                || "POST_COMMENT".equals(type)
                || "COMMENT_MENTION".equals(type)
                || (AppNotification.TYPE_MENTION.equals(type)
                && "POST".equalsIgnoreCase(targetType))) {
            intent = new Intent(this, CommenterActivity.class);
            intent.putExtra("post_id", notification.getTargetId());
        } else if ("COMMENT".equalsIgnoreCase(targetType)) {
            intent = new Intent(this, CommenterActivity.class);
            intent.putExtra("comment_id", notification.getTargetId());
        } else if ("QUESTION".equalsIgnoreCase(targetType)
                || (AppNotification.TYPE_MENTION.equals(type)
                && "QUESTION".equalsIgnoreCase(targetType))) {
            intent = new Intent(this,
                    td.teladoum.baobab.ui.learning.StudyQuestionDetailActivity.class);
            intent.putExtra("question_id", notification.getTargetId());
        } else if ("USER".equalsIgnoreCase(targetType)
                || "FRIEND_REQUEST".equals(type)
                || "FRIEND_ACCEPT".equals(type)) {
            intent = new Intent(this, AmiActivity.class);
        } else if ("MESSAGE".equalsIgnoreCase(targetType)
                || "CHAT".equalsIgnoreCase(targetType)
                || "MESSAGE".equalsIgnoreCase(type)
                || "CHAT".equalsIgnoreCase(type)) {
            intent = new Intent(this, ChatActivity.class);
            int otherUserId = notification.getSenderId();
            int conversationId = notification.getTargetId();
            if (conversationId <= 0 && otherUserId > 0) {
                td.teladoum.baobab.repositories.ConversationRepository convRepo =
                        new td.teladoum.baobab.repositories.ConversationRepository(this);
                conversationId = convRepo.createConversationIfNotExists(
                        sessionManager.getUserId(), otherUserId);
            }
            intent.putExtra("conversation_id", conversationId);
            intent.putExtra("receiver_id", otherUserId);
            intent.putExtra("receiver_name", notification.getSenderName());
            intent.putExtra("receiver_profile_image", notification.getSenderAvatar());
        } else {
            intent = new Intent(this, AcceuilActivity.class);
        }
        startActivity(intent);
    }

    @Override
    protected void onResume() {
        super.onResume();
        td.teladoum.baobab.helpers.BottomNavigationHelper.setupBottomNavigation(
                this, td.teladoum.baobab.helpers.BottomNavigationHelper.TAB_NOTIFICATIONS);
        if (firstResume) {
            firstResume = false;
        } else if (viewModel != null) {
            loadNotifications();
        }
    }

    @Override
    public boolean onCreateOptionsMenu(Menu menu) {
        menu.add(0, 1001, 0, getString(R.string.action_search))
                .setIcon(R.drawable.ic_search)
                .setShowAsAction(MenuItem.SHOW_AS_ACTION_ALWAYS);
        menu.add(0, 2001, 0, getString(R.string.menu_mark_all_read));
        return true;
    }

    @Override
    public boolean onOptionsItemSelected(@NonNull MenuItem item) {
        if (item.getItemId() == android.R.id.home) {
            finish();
            return true;
        }
        if (item.getItemId() == 1001) {
            Toasty.info(this, getString(R.string.toast_notification_search),
                    Toasty.LENGTH_SHORT).show();
            return true;
        }
        if (item.getItemId() == 2001) {
            viewModel.markAllAsRead(sessionManager.getUserId());
            Toasty.success(this, getString(R.string.toast_all_notifications_read),
                    Toasty.LENGTH_SHORT).show();
            return true;
        }
        return super.onOptionsItemSelected(item);
    }
}
