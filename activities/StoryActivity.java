package td.teladoum.baobab.activities;

import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import com.google.android.material.imageview.ShapeableImageView;

import java.util.ArrayList;
import java.util.List;

import es.dmoral.toasty.Toasty;
import td.teladoum.baobab.R;
import td.teladoum.baobab.models.Story;
import td.teladoum.baobab.models.User;
import td.teladoum.baobab.repositories.StoryRepository;
import td.teladoum.baobab.repositories.UserRepository;
import td.teladoum.baobab.utils.ImageUtils;
import td.teladoum.baobab.utils.TimeUtils;

/**
 * StoryActivity
 *
 * Activité dédiée à la gestion et au visionnage immersif des stories.
 */
public class StoryActivity extends AppCompatActivity {

    private ImageView imgStoryViewerPhoto;
    private ShapeableImageView imgStoryViewerAvatar;
    private TextView tvStoryViewerAuthorName, tvStoryViewerTime, tvStoryViewerCaption;
    private ProgressBar progressStoryTimer;
    private ImageButton ibCloseStoryViewer;
    private EditText etStoryReply;
    private Button btnSendStoryReply;

    private StoryRepository storyRepository;
    private UserRepository userRepository;

    private final List<Story> storyList = new ArrayList<>();
    private int currentIndex = 0;
    private int targetUserId = -1;

    private final Handler timerHandler = new Handler(Looper.getMainLooper());
    private int progressStatus = 100;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_story);

        td.teladoum.baobab.utils.WindowUtils.prepareWindow(this);

        storyRepository = new StoryRepository(this);
        userRepository = new UserRepository(this);

        targetUserId = getIntent().getIntExtra("user_id", -1);

        initViews();
        loadStories();
    }

    private void initViews() {
        imgStoryViewerPhoto = findViewById(R.id.imgStoryViewerPhoto);
        imgStoryViewerAvatar = findViewById(R.id.imgStoryViewerAvatar);
        tvStoryViewerAuthorName = findViewById(R.id.tvStoryViewerAuthorName);
        tvStoryViewerTime = findViewById(R.id.tvStoryViewerTime);
        tvStoryViewerCaption = findViewById(R.id.tvStoryViewerCaption);
        progressStoryTimer = findViewById(R.id.progressStoryTimer);
        ibCloseStoryViewer = findViewById(R.id.ibCloseStoryViewer);
        etStoryReply = findViewById(R.id.etStoryReply);
        btnSendStoryReply = findViewById(R.id.btnSendStoryReply);

        ibCloseStoryViewer.setOnClickListener(v -> finish());

        btnSendStoryReply.setOnClickListener(v -> {
            String reply = etStoryReply.getText().toString().trim();
            if (!reply.isEmpty()) {
                Toasty.success(this, "Réponse envoyée", Toast.LENGTH_SHORT).show();
                etStoryReply.setText("");
            }
        });
    }

    private void loadStories() {
        storyList.clear();
        List<Story> allStories = storyRepository.getAllStories();
        if (allStories != null) {
            for (Story s : allStories) {
                if (targetUserId == -1 || s.getUserId() == targetUserId) {
                    storyList.add(s);
                }
            }
        }

        if (storyList.isEmpty()) {
            Toasty.info(this, "Aucune story disponible", Toast.LENGTH_SHORT).show();
            finish();
            return;
        }

        displayStory(currentIndex);
    }

    private void displayStory(int index) {
        if (index < 0 || index >= storyList.size()) {
            finish();
            return;
        }

        Story story = storyList.get(index);
        User author = userRepository.getUserById(story.getUserId());

        if (tvStoryViewerAuthorName != null) {
            tvStoryViewerAuthorName.setText(author != null && author.getName() != null ? author.getName() : "Utilisateur");
        }

        if (tvStoryViewerTime != null) {
            tvStoryViewerTime.setText(TimeUtils.getRelativeTimeText(story.getCreatedAt()));
        }

        if (imgStoryViewerAvatar != null && author != null && author.getProfileImage() != null) {
            ImageUtils.loadProfileImage(this, author.getProfileImage(), imgStoryViewerAvatar);
        }

        if (imgStoryViewerPhoto != null && story.getImagePath() != null) {
            ImageUtils.loadStoryImage(this, story.getImagePath(), imgStoryViewerPhoto);
        }

        if (tvStoryViewerCaption != null) {
            if (story.getCaption() != null && !story.getCaption().trim().isEmpty()) {
                tvStoryViewerCaption.setVisibility(View.VISIBLE);
                tvStoryViewerCaption.setText(story.getCaption());
            } else {
                tvStoryViewerCaption.setVisibility(View.GONE);
            }
        }

        startTimer();
    }

    private void startTimer() {
        timerHandler.removeCallbacksAndMessages(null);
        progressStatus = 100;
        if (progressStoryTimer != null) progressStoryTimer.setProgress(100);

        Runnable timerRunnable = new Runnable() {
            @Override
            public void run() {
                progressStatus -= 2;
                if (progressStoryTimer != null) {
                    progressStoryTimer.setProgress(Math.max(0, progressStatus));
                }
                if (progressStatus <= 0) {
                    currentIndex++;
                    displayStory(currentIndex);
                } else {
                    timerHandler.postDelayed(this, 100);
                }
            }
        };
        timerHandler.postDelayed(timerRunnable, 100);
    }

    @Override
    protected void onDestroy() {
        timerHandler.removeCallbacksAndMessages(null);
        super.onDestroy();
    }
}
