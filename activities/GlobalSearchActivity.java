package td.teladoum.baobab.activities;

import android.content.Intent;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.widget.EditText;

import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.Toolbar;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import java.util.ArrayList;
import java.util.List;

import td.teladoum.baobab.R;
import td.teladoum.baobab.adapters.PostAdapter;
import td.teladoum.baobab.models.Post;
import td.teladoum.baobab.repositories.PostRepository;
import td.teladoum.baobab.utils.SessionManager;

public class GlobalSearchActivity extends AppCompatActivity {

    private EditText etQuery;
    private RecyclerView rvResults;
    private PostAdapter postAdapter;
    private final List<Post> searchResults = new ArrayList<>();
    private PostRepository postRepository;
    private SessionManager sessionManager;

    /**
     * Point d'entrée de l'activité de recherche globale : initialisation des vues,
     * du RecyclerView et configuration de l'écouteur de recherche.
     */
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_global_search);

        td.teladoum.baobab.utils.WindowUtils.setupEdgeToEdge(this);

        Toolbar toolbar = findViewById(R.id.toolbarGlobalSearch);
        setSupportActionBar(toolbar);
        if (getSupportActionBar() != null) {
            getSupportActionBar().setDisplayHomeAsUpEnabled(true);
        }
        toolbar.setNavigationOnClickListener(v -> finish());

        etQuery = findViewById(R.id.etGlobalSearchQuery);
        rvResults = findViewById(R.id.rvGlobalSearchResults);

        postRepository = new PostRepository(this);
        sessionManager = new SessionManager(this);

        rvResults.setLayoutManager(new LinearLayoutManager(this));
        postAdapter = new PostAdapter(searchResults, sessionManager.getUserId(), new PostAdapter.OnPostClickListener() {
            @Override public void onLikeClick(Post post) { postRepository.toggleLikePost(post.getId(), sessionManager.getUserId()); performSearch(etQuery.getText().toString()); }
            @Override public void onReactionClick(Post post, String reactionType) { postRepository.setPostReaction(post.getId(), sessionManager.getUserId(), reactionType); performSearch(etQuery.getText().toString()); }
            @Override public void onCommentClick(Post post) {
                Intent intent = new Intent(GlobalSearchActivity.this, CommenterActivity.class);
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
        rvResults.setAdapter(postAdapter);

        etQuery.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {
                performSearch(s.toString());
            }
            @Override public void afterTextChanged(Editable s) {}
        });

        performSearch("");
    }

    /**
     * Exécute la recherche de publications dans le dépôt selon le texte saisi.
     */
    private void performSearch(String query) {
        List<Post> allPosts = postRepository.getAllPosts(sessionManager.getUserId());
        searchResults.clear();
        if (query == null || query.trim().isEmpty()) {
            searchResults.addAll(allPosts);
        } else {
            String q = query.toLowerCase().trim();
            for (Post p : allPosts) {
                if ((p.getContent() != null && p.getContent().toLowerCase().contains(q)) ||
                    (p.getAuthorName() != null && p.getAuthorName().toLowerCase().contains(q))) {
                    searchResults.add(p);
                }
            }
        }
        postAdapter.updatePosts(searchResults);
    }
}
