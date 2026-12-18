package td.teladoum.baobab.activities;

import android.content.Intent;
import android.os.Bundle;

import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.Toolbar;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

import td.teladoum.baobab.R;
import td.teladoum.baobab.adapters.PostAdapter;
import td.teladoum.baobab.models.Post;
import td.teladoum.baobab.repositories.PostRepository;
import td.teladoum.baobab.utils.SessionManager;

public class SavedPostsActivity extends AppCompatActivity {

    private PostAdapter postAdapter;
    private final List<Post> savedList = new ArrayList<>();
    private PostRepository postRepository;
    private SessionManager sessionManager;

    /**
     * Point d'entrée de l'activité des publications enregistrées (favoris) :
     * initialisation des vues et configuration du RecyclerView.
     */
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_saved_posts);

        td.teladoum.baobab.utils.WindowUtils.setupEdgeToEdge(this);

        Toolbar toolbar = findViewById(R.id.toolbarSavedPosts);
        setSupportActionBar(toolbar);
        if (getSupportActionBar() != null) {
            getSupportActionBar().setDisplayHomeAsUpEnabled(true);
        }
        toolbar.setNavigationOnClickListener(v -> finish());

        RecyclerView rvSavedPosts = findViewById(R.id.rvSavedPosts);
        postRepository = new PostRepository(this);
        sessionManager = new SessionManager(this);

        rvSavedPosts.setLayoutManager(new LinearLayoutManager(this));
        postAdapter = new PostAdapter(savedList, sessionManager.getUserId(), new PostAdapter.OnPostClickListener() {
            @Override public void onLikeClick(Post post) { postRepository.toggleLikePost(post.getId(), sessionManager.getUserId()); loadSavedPosts(); }
            @Override public void onReactionClick(Post post, String reactionType) { postRepository.setPostReaction(post.getId(), sessionManager.getUserId(), reactionType); loadSavedPosts(); }
            @Override public void onCommentClick(Post post) {
                Intent intent = new Intent(SavedPostsActivity.this, CommenterActivity.class);
                intent.putExtra("post_id", post.getId());
                startActivity(intent);
            }
            @Override public void onShareClick(Post post) {}
            @Override public void onReportClick(Post post) {}
            @Override public void onEditClick(Post post) {}
            @Override public void onDeleteClick(Post post) {}
            @Override public void onImageClick(String imagePath) {}
            @Override public void onImageClick(Post post) {}
            @Override public void onVideoClick(String videoPath) {}
        });
        rvSavedPosts.setAdapter(postAdapter);

        loadSavedPosts();
    }

    /**
     * Charge et affiche la liste des publications enregistrées par l'utilisateur connecté.
     */
    private void loadSavedPosts() {
        List<Post> all = postRepository.getAllPosts(sessionManager.getUserId());
        Set<String> savedIds = sessionManager.getSavedPostIds(sessionManager.getUserId());
        savedList.clear();
        for (Post p : all) {
            if (savedIds.contains(String.valueOf(p.getId()))) {
                savedList.add(p);
            }
        }
        postAdapter.updatePosts(savedList);
    }
}
