package td.teladoum.baobab.activities;

import android.os.Bundle;
import android.view.MenuItem;
import android.view.View;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.Toolbar;
import androidx.viewpager2.widget.ViewPager2;

import java.util.List;

import td.teladoum.baobab.R;
import td.teladoum.baobab.adapters.ReelsAdapter;
import td.teladoum.baobab.models.Post;
import td.teladoum.baobab.repositories.PostRepository;
import td.teladoum.baobab.utils.SessionManager;

/**
 * Activité dédiée aux Reels (flux vidéo vertical plein écran, modèle Facebook).
 */
public class ReelsActivity extends AppCompatActivity {

    private ViewPager2 viewPagerReels;
    private TextView tvEmptyReels;
    private ReelsAdapter reelsAdapter;
    private PostRepository postRepository;
    private SessionManager sessionManager;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_reels);

        td.teladoum.baobab.utils.WindowUtils.setupEdgeToEdge(this);

        Toolbar toolbar = findViewById(R.id.toolbarReels);
        setSupportActionBar(toolbar);
        if (getSupportActionBar() != null) {
            getSupportActionBar().setDisplayHomeAsUpEnabled(true);
            getSupportActionBar().setTitle(getString(R.string.reels_title));
        }

        viewPagerReels = findViewById(R.id.viewPagerReels);
        tvEmptyReels = findViewById(R.id.tvEmptyReels);

        postRepository = new PostRepository(this);
        sessionManager = new SessionManager(this);

        loadReels();
    }

    private void loadReels() {
        List<Post> reels = PostRepository.getReelsPosts();
        if (reels.isEmpty()) {
            PostRepository.loadAllPostsFromCloud(this, () -> {
                List<Post> cloudReels = PostRepository.getReelsPosts();
                updateReelsUI(cloudReels);
            });
        } else {
            updateReelsUI(reels);
        }
    }

    private void updateReelsUI(List<Post> reels) {
        if (reels == null || reels.isEmpty()) {
            if (tvEmptyReels != null) tvEmptyReels.setVisibility(View.VISIBLE);
            if (viewPagerReels != null) viewPagerReels.setVisibility(View.GONE);
        } else {
            if (tvEmptyReels != null) tvEmptyReels.setVisibility(View.GONE);
            if (viewPagerReels != null) {
                viewPagerReels.setVisibility(View.VISIBLE);
                reelsAdapter = new ReelsAdapter(this, reels, sessionManager.getUserId());
                viewPagerReels.setAdapter(reelsAdapter);
            }
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        loadReels();
    }

    @Override
    protected void onPause() {
        super.onPause();
        if (reelsAdapter != null) {
            reelsAdapter.releaseAllPlayers();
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
}
