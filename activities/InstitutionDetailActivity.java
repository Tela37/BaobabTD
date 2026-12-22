package td.teladoum.baobab.activities;

import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.MotionEvent;
import android.view.ViewConfiguration;
import android.content.SharedPreferences;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import com.google.android.material.appbar.AppBarLayout;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.Toolbar;
import androidx.core.content.ContextCompat;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.bumptech.glide.Glide;
import com.google.android.material.floatingactionbutton.FloatingActionButton;
import com.google.android.material.tabs.TabLayout;
import com.google.firebase.database.DataSnapshot;
import com.google.firebase.database.DatabaseError;
import com.google.firebase.database.DatabaseReference;
import com.google.firebase.database.FirebaseDatabase;
import com.google.firebase.database.ValueEventListener;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;

import dagger.hilt.android.AndroidEntryPoint;
import td.teladoum.baobab.R;
import td.teladoum.baobab.models.Institution;
import td.teladoum.baobab.models.InstitutionEvent;
import td.teladoum.baobab.models.InstitutionNews;
import td.teladoum.baobab.models.InstitutionResult;
import td.teladoum.baobab.models.User;
import td.teladoum.baobab.repositories.InstitutionRepository;
import td.teladoum.baobab.repositories.UserRepository;
import td.teladoum.baobab.utils.SessionManager;
import td.teladoum.baobab.utils.WindowUtils;
import td.teladoum.baobab.viewmodels.InstitutionViewModel;

@AndroidEntryPoint
public class InstitutionDetailActivity extends AppCompatActivity {

    private InstitutionViewModel viewModel;

    private Institution institution;
    private int currentTab = 0; // 0: Actualités, 1: Résultats, 2: Événements

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        // androidx.activity.EdgeToEdge.enable(this);
        super.onCreate(savedInstanceState);
        WindowUtils.setupEdgeToEdge(this);
        setContentView(R.layout.activity_institution_detail);

        viewModel = new androidx.lifecycle.ViewModelProvider(this).get(InstitutionViewModel.class);

        institution = (Institution) getIntent().getSerializableExtra("institution");
        if (institution == null) {
            finish();
            return;
        }

        configureSystemInsets();
        Toolbar toolbar = findViewById(R.id.toolbar);
        setSupportActionBar(toolbar);
        if (getSupportActionBar() != null) getSupportActionBar().setDisplayHomeAsUpEnabled(true);
        toolbar.setNavigationOnClickListener(v -> finish());
        toolbar.setTitle(institution.getName());

        ImageView imgLogo = findViewById(R.id.imgDetailLogo);
        TextView tvName = findViewById(R.id.tvDetailName);
        TextView tvTypeCity = findViewById(R.id.tvDetailTypeCity);
        TextView tvDesc = findViewById(R.id.tvDetailDescription);
        TextView tvContact = findViewById(R.id.tvDetailContact);
        TabLayout tabLayout = findViewById(R.id.tabLayout);
        RecyclerView rvContent = findViewById(R.id.rvDetailContent);
        FloatingActionButton fabAdd = findViewById(R.id.fabAddContent);
        configureDraggableFab(fabAdd);

        tvName.setText(institution.getName());
        tvTypeCity.setText((institution.getType() != null ? institution.getType() : getString(R.string.institution_type_default)) + " • " + (institution.getCity() != null ? institution.getCity() : ""));
        tvDesc.setText(institution.getDescription());
        tvContact.setText(getString(R.string.institution_contact_info_format, (institution.getPhone() != null ? institution.getPhone() : "N/A"), (institution.getEmail() != null ? institution.getEmail() : "N/A")));

        if (institution.getLogoUrl() != null && !institution.getLogoUrl().isEmpty()) {
            Glide.with(this).load(institution.getLogoUrl()).placeholder(R.drawable.ic_baobab_logo).into(imgLogo);
        }

        tabLayout.addTab(tabLayout.newTab().setText(R.string.news));
        tabLayout.addTab(tabLayout.newTab().setText(R.string.results));
        tabLayout.addTab(tabLayout.newTab().setText(R.string.events));

        rvContent.setLayoutManager(new LinearLayoutManager(this));
        loadContentForTab(0, rvContent);

        tabLayout.addOnTabSelectedListener(new TabLayout.OnTabSelectedListener() {
            @Override
            public void onTabSelected(TabLayout.Tab tab) {
                currentTab = tab.getPosition();
                loadContentForTab(currentTab, rvContent);
            }
            @Override public void onTabUnselected(TabLayout.Tab tab) {}
            @Override public void onTabReselected(TabLayout.Tab tab) {}
        });

        fabAdd.setOnClickListener(v -> {
            Intent intent = new Intent(this, CreateInstitutionContentActivity.class);
            intent.putExtra("institutionId", institution.getId());
            intent.putExtra("defaultTab", currentTab);
            startActivity(intent);
        });

        Button btnEditInstitution = findViewById(R.id.btnEditInstitution);
        if (btnEditInstitution != null) {
            btnEditInstitution.setOnClickListener(v -> {
                Intent intent = new Intent(this, CreateInstitutionActivity.class);
                intent.putExtra("institution", institution);
                startActivity(intent);
            });
        }

        Button btnCall = findViewById(R.id.btnCallInstitution);
        Button btnMap = findViewById(R.id.btnMapInstitution);
        Button btnFollow = findViewById(R.id.btnFollowInstitution);

        android.content.SharedPreferences prefs = getSharedPreferences("institution_prefs", MODE_PRIVATE);
        final String followKey = "follow_" + institution.getId();
        boolean isFollowing = prefs.getBoolean(followKey, false);

        if (btnFollow != null) {
            btnFollow.setText(isFollowing ? getString(R.string.btn_following) : getString(R.string.btn_follow));
            btnFollow.setOnClickListener(v -> {
                boolean current = prefs.getBoolean(followKey, false);
                boolean newState = !current;
                prefs.edit().putBoolean(followKey, newState).apply();
                btnFollow.setText(newState ? getString(R.string.btn_following) : getString(R.string.btn_follow));
                es.dmoral.toasty.Toasty.info(this, newState ? getString(R.string.institution_follow_format, institution.getName()) : getString(R.string.institution_unfollow), es.dmoral.toasty.Toasty.LENGTH_SHORT).show();
            });
        }

        if (btnCall != null) {
            btnCall.setOnClickListener(v -> {
                String phone = institution.getPhone();
                if (phone == null || phone.trim().isEmpty()) {
                    es.dmoral.toasty.Toasty.warning(this, getString(R.string.institution_no_phone), es.dmoral.toasty.Toasty.LENGTH_SHORT).show();
                    return;
                }
                try {
                    Intent intent = new Intent(Intent.ACTION_DIAL, Uri.parse("tel:" + phone.replaceAll("[^0-9+]", "")));
                    startActivity(intent);
                } catch (Exception e) {
                    es.dmoral.toasty.Toasty.error(this, getString(R.string.institution_call_error), es.dmoral.toasty.Toasty.LENGTH_SHORT).show();
                }
            });
        }

        if (btnMap != null) {
            btnMap.setOnClickListener(v -> {
                String address = institution.getName() + ", " + (institution.getCity() != null ? institution.getCity() : "N'Djamena") + ", Tchad";
                try {
                    Uri gmmIntentUri = Uri.parse("geo:0,0?q=" + Uri.encode(address));
                    Intent mapIntent = new Intent(Intent.ACTION_VIEW, gmmIntentUri);
                    mapIntent.setPackage("com.google.android.apps.maps");
                    startActivity(mapIntent);
                } catch (Exception e) {
                    try {
                        Intent mapIntent = new Intent(Intent.ACTION_VIEW, Uri.parse("https://www.google.com/maps/search/?api=1&query=" + Uri.encode(address)));
                        startActivity(mapIntent);
                    } catch (Exception ignored2) {
                        es.dmoral.toasty.Toasty.error(this, getString(R.string.institution_map_error), es.dmoral.toasty.Toasty.LENGTH_SHORT).show();
                    }
                }
            });
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        RecyclerView rvContent = findViewById(R.id.rvDetailContent);
        loadContentForTab(currentTab, rvContent);
    }

    private void loadContentForTab(int tab, RecyclerView rvContent) {
        if (institution == null) return;
        SessionManager sm = new SessionManager(this);
        int userId = sm.getUserId();
        if (tab == 0) {
            List<InstitutionNews> newsList = viewModel.getNews(institution.getId());
            rvContent.setAdapter(new NewsAdapter(newsList, userId, isInstitutionAdmin()));
        } else if (tab == 1) {
            List<InstitutionResult> resultsList = viewModel.getResults(institution.getId());
            rvContent.setAdapter(new ResultsAdapter(resultsList, institution.getId(), isInstitutionAdmin()));
        } else if (tab == 2) {
            List<InstitutionEvent> eventsList = viewModel.getEvents(institution.getId());
            rvContent.setAdapter(new EventsAdapter(eventsList, institution.getId(), isInstitutionAdmin()));
        }
    }



    /** Utiliser une autorisation applicative explicite pour les actions de gestion. */
    private boolean isInstitutionAdmin() {
        int uid = new SessionManager(this).getUserId();
        if (uid <= 0) return false;
        UserRepository repo = new UserRepository(this);
        User user = repo.getUserById(uid);
        return user != null && (user.isAdmin() || repo.isSuperAdmin(uid));
    }

    /** Appliquer les insets sans couper le titre sous la barre d'etat. */
    private void configureSystemInsets() {
        View root = findViewById(R.id.institutionDetailRoot);
        AppBarLayout appBar = findViewById(R.id.institutionDetailAppBar);
        if (root == null || appBar == null) return;
        final int originalTop = appBar.getPaddingTop();
        final int originalBottom = root.getPaddingBottom();
        ViewCompat.setOnApplyWindowInsetsListener(root, (view, insets) -> {
            androidx.core.graphics.Insets bars = insets.getInsets(
                    WindowInsetsCompat.Type.systemBars());
            appBar.setPadding(appBar.getPaddingLeft(), originalTop + bars.top,
                    appBar.getPaddingRight(), appBar.getPaddingBottom());
            root.setPadding(root.getPaddingLeft(), root.getPaddingTop(),
                    root.getPaddingRight(), originalBottom + bars.bottom);
            return insets;
        });
        ViewCompat.requestApplyInsets(root);
    }

    /** Glisser/deposer le bouton, sans perdre le clic normal. */
    private void configureDraggableFab(@NonNull FloatingActionButton fab) {
        SharedPreferences prefs = getSharedPreferences("institution_fab_position", MODE_PRIVATE);
        final String keyX = "x_" + getResources().getConfiguration().orientation;
        final String keyY = "y_" + getResources().getConfiguration().orientation;
        fab.post(() -> {
            fab.setTranslationX(prefs.getFloat(keyX, 0f));
            fab.setTranslationY(prefs.getFloat(keyY, 0f));
            clampFab(fab);
        });
        fab.setOnTouchListener(new View.OnTouchListener() {
            float startRawX, startRawY, initialX, initialY;
            boolean dragging;
            final int slop = ViewConfiguration.get(fab.getContext()).getScaledTouchSlop();
            @Override public boolean onTouch(View view, MotionEvent event) {
                switch (event.getActionMasked()) {
                    case MotionEvent.ACTION_DOWN:
                        startRawX = event.getRawX();
                        startRawY = event.getRawY();
                        initialX = view.getTranslationX();
                        initialY = view.getTranslationY();
                        dragging = false;
                        return true;
                    case MotionEvent.ACTION_MOVE:
                        float dx = event.getRawX() - startRawX;
                        float dy = event.getRawY() - startRawY;
                        if (!dragging && Math.hypot(dx, dy) > slop) dragging = true;
                        if (dragging) {
                            view.setTranslationX(initialX + dx);
                            view.setTranslationY(initialY + dy);
                            clampFab(view);
                        }
                        return true;
                    case MotionEvent.ACTION_UP:
                        if (dragging) {
                            clampFab(view);
                            prefs.edit().putFloat(keyX, view.getTranslationX())
                                    .putFloat(keyY, view.getTranslationY()).apply();
                        } else {
                            view.performClick();
                        }
                        return true;
                    case MotionEvent.ACTION_CANCEL:
                        clampFab(view);
                        return true;
                    default: return false;
                }
            }
        });
    }

    private void clampFab(@NonNull View fab) {
        if (!(fab.getParent() instanceof ViewGroup)) return;
        ViewGroup parent = (ViewGroup) fab.getParent();
        if (parent.getWidth() == 0 || parent.getHeight() == 0) return;
        float margin = 8f * getResources().getDisplayMetrics().density;
        float left = fab.getLeft();
        float top = fab.getTop();
        float minX = margin - left;
        float maxX = parent.getWidth() - margin - fab.getWidth() - left;
        float minY = margin - top;
        float maxY = parent.getHeight() - margin - fab.getHeight() - top;
        fab.setTranslationX(Math.max(minX, Math.min(fab.getTranslationX(), maxX)));
        fab.setTranslationY(Math.max(minY, Math.min(fab.getTranslationY(), maxY)));
    }

    /** Date de creation de la publication, independante de la date de l'evenement. */
    private static String formatPublicationDate(long timestamp) {
        if (timestamp <= 0L) return "Date de publication indisponible";
        return "Publié le " + new SimpleDateFormat("dd/MM/yyyy 'à' HH:mm", Locale.FRANCE)
                .format(new Date(timestamp));
    }

    // Adapters
    private static class NewsAdapter extends RecyclerView.Adapter<NewsAdapter.VH> {
        private final List<InstitutionNews> list;
        private final int currentUserId;
        private final boolean canManage;

        NewsAdapter(List<InstitutionNews> list, int currentUserId, boolean canManage) {
            this.list = list;
            this.currentUserId = currentUserId;
            this.canManage = canManage;
        }

        @NonNull @Override
        public VH onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            return new VH(LayoutInflater.from(parent.getContext()).inflate(R.layout.item_institution_news, parent, false));
        }
        @Override
        public void onBindViewHolder(@NonNull VH h, int pos) {
            InstitutionNews item = list.get(pos);
            h.title.setText(item.getTitle());
            h.content.setText(item.getContent());
            h.date.setText(formatPublicationDate(item.getTimestamp()));

            DatabaseReference likesRef = FirebaseDatabase.getInstance().getReference("institution_news_likes").child(item.getId());
            DatabaseReference commentsRef = FirebaseDatabase.getInstance().getReference("institution_news_comments").child(item.getId());
            DatabaseReference sharesRef = FirebaseDatabase.getInstance().getReference("institution_news_shares").child(item.getId());

            likesRef.addValueEventListener(new ValueEventListener() {
                @Override
                public void onDataChange(@NonNull DataSnapshot snapshot) {
                    long likes = snapshot.getChildrenCount();
                    boolean likedByMe = currentUserId > 0 && snapshot.child(String.valueOf(currentUserId)).exists();
                    if (h.tvLikesCount != null) {
                        h.tvLikesCount.setText(String.valueOf(likes));
                        h.tvLikesCount.setVisibility(likes > 0 ? View.VISIBLE : View.GONE);
                    }
                    if (h.btnLike != null) {
                        h.btnLike.setTextColor(likedByMe ? ContextCompat.getColor(h.btnLike.getContext(), R.color.colorPrimary) : ContextCompat.getColor(h.btnLike.getContext(), R.color.chat_counter_text));
                    }
                }
                @Override public void onCancelled(@NonNull DatabaseError error) {}
            });

            commentsRef.addValueEventListener(new ValueEventListener() {
                @Override
                public void onDataChange(@NonNull DataSnapshot snapshot) {
                    long comments = snapshot.getChildrenCount();
                    if (h.tvCommentsCount != null) {
                        h.tvCommentsCount.setText(String.valueOf(comments));
                        h.tvCommentsCount.setVisibility(comments > 0 ? View.VISIBLE : View.GONE);
                    }
                }
                @Override public void onCancelled(@NonNull DatabaseError error) {}
            });

            sharesRef.addValueEventListener(new ValueEventListener() {
                @Override
                public void onDataChange(@NonNull DataSnapshot snapshot) {
                    long shares = snapshot.getChildrenCount();
                    if (h.tvSharesCount != null) {
                        h.tvSharesCount.setText(String.valueOf(shares));
                        h.tvSharesCount.setVisibility(shares > 0 ? View.VISIBLE : View.GONE);
                    }
                }
                @Override public void onCancelled(@NonNull DatabaseError error) {}
            });

            commentsRef.addValueEventListener(new ValueEventListener() {
                @Override
                public void onDataChange(@NonNull DataSnapshot snapshot) {
                    long comments = snapshot.getChildrenCount();
                    h.btnComment.setText(h.btnComment.getContext().getString(R.string.btn_comment_count, comments));
                }
                @Override public void onCancelled(@NonNull DatabaseError error) {}
            });

            h.btnLike.setOnClickListener(v -> {
                if (currentUserId <= 0) {
                    es.dmoral.toasty.Toasty.warning(v.getContext(), v.getContext().getString(R.string.toast_login_required), android.widget.Toast.LENGTH_SHORT).show();
                    return;
                }
                InstitutionRepository repo = new InstitutionRepository(v.getContext());
                repo.toggleNewsLike(item.getId(), currentUserId, () -> {});
            });

            h.btnComment.setOnClickListener(v -> {
                if (currentUserId <= 0) {
                    es.dmoral.toasty.Toasty.warning(v.getContext(), v.getContext().getString(R.string.toast_login_required), android.widget.Toast.LENGTH_SHORT).show();
                    return;
                }
                if (v.getContext() instanceof InstitutionDetailActivity) {
                    ((InstitutionDetailActivity) v.getContext()).showCommentsDialog(item.getId(), item.getTitle());
                }
            });

            h.itemView.setOnLongClickListener(v -> {
                android.content.Context ctx = v.getContext();
                if (!canManage) return false;

                CharSequence[] options = {ctx.getString(R.string.institution_action_edit_news), ctx.getString(R.string.institution_action_delete_news)};
                new androidx.appcompat.app.AlertDialog.Builder(ctx)
                        .setTitle(ctx.getString(R.string.institution_publication_options_title))
                        .setItems(options, (d, w) -> {
                            if (w == 0) {
                                final android.widget.EditText etTitle = new android.widget.EditText(ctx);
                                etTitle.setText(item.getTitle());
                                etTitle.setHint(ctx.getString(R.string.hint_title));
                                final android.widget.EditText etContent = new android.widget.EditText(ctx);
                                etContent.setText(item.getContent());
                                etContent.setHint(ctx.getString(R.string.hint_content));
                                android.widget.LinearLayout editLayout = new android.widget.LinearLayout(ctx);
                                editLayout.setOrientation(android.widget.LinearLayout.VERTICAL);
                                int pad = 32;
                                editLayout.setPadding(pad, pad, pad, pad);
                                editLayout.addView(etTitle);
                                editLayout.addView(etContent);

                                new androidx.appcompat.app.AlertDialog.Builder(ctx)
                                        .setTitle(ctx.getString(R.string.institution_edit_publication_title))
                                        .setView(editLayout)
                                        .setPositiveButton(R.string.btn_save, (dialog, which) -> {
                                            String newTitle = etTitle.getText().toString().trim();
                                            String newContent = etContent.getText().toString().trim();
                                            if (!newTitle.isEmpty()) {
                                                InstitutionRepository repo = new InstitutionRepository(ctx);
                                                repo.updateNews(item.getInstitutionId(), item.getId(), newTitle, newContent, () -> {
                                                    es.dmoral.toasty.Toasty.success(ctx, ctx.getString(R.string.institution_toast_news_updated), android.widget.Toast.LENGTH_SHORT).show();
                                                }, () -> {
                                                    es.dmoral.toasty.Toasty.error(ctx, ctx.getString(R.string.acceuil_edit_error), android.widget.Toast.LENGTH_SHORT).show();
                                                });
                                            }
                                        })
                                        .setNegativeButton(R.string.cancel, null)
                                        .show();
                            } else if (w == 1) {
                                new androidx.appcompat.app.AlertDialog.Builder(ctx)
                                        .setTitle(R.string.delete)
                                        .setMessage(R.string.institution_msg_delete_news)
                                        .setPositiveButton(R.string.delete, (dialog, which) -> {
                                            InstitutionRepository repo = new InstitutionRepository(ctx);
                                            repo.deleteNews(item.getInstitutionId(), item.getId(), () -> {
                                                es.dmoral.toasty.Toasty.success(ctx, ctx.getString(R.string.institution_toast_news_deleted), android.widget.Toast.LENGTH_SHORT).show();
                                            }, null);
                                        })
                                        .setNegativeButton(R.string.cancel, null)
                                        .show();
                            }
                        })
                        .show();
                return true;
            });

            h.btnShare.setOnClickListener(v -> {
                android.content.Context ctx = v.getContext();
                Intent intent = new Intent(Intent.ACTION_SEND);
                intent.setType("text/plain");
                intent.putExtra(Intent.EXTRA_SUBJECT, item.getTitle());
                intent.putExtra(Intent.EXTRA_TEXT, item.getTitle() + "\n\n" + item.getContent());
                ctx.startActivity(Intent.createChooser(intent, ctx.getString(R.string.institution_share_news)));
            });
        }
        @Override public int getItemCount() { return list.size(); }
        static class VH extends RecyclerView.ViewHolder {
            TextView title, content, date;
            TextView tvLikesCount, tvCommentsCount, tvSharesCount;
            com.google.android.material.button.MaterialButton btnLike, btnComment, btnShare;
            VH(View v) {
                super(v);
                title = v.findViewById(R.id.tvNewsTitle);
                content = v.findViewById(R.id.tvNewsContent);
                date = v.findViewById(R.id.tvNewsDate);
                tvLikesCount = v.findViewById(R.id.institution_news_jaime);
                tvCommentsCount = v.findViewById(R.id.institution_new_com);
                tvSharesCount = v.findViewById(R.id.institution_new_share);
                btnLike = v.findViewById(R.id.btnNewsLike);
                btnComment = v.findViewById(R.id.btnNewsComment);
                btnShare = v.findViewById(R.id.btnNewsShare);
            }
        }
    }

    private static class ResultsAdapter extends RecyclerView.Adapter<ResultsAdapter.VH> {
        private final List<InstitutionResult> list;
        private final String institutionId;
        private final boolean canManage;
        ResultsAdapter(List<InstitutionResult> list, String institutionId, boolean canManage) {
            this.list = list != null ? new ArrayList<>(list) : new ArrayList<>();
            this.institutionId = institutionId;
            this.canManage = canManage;
        }
        @NonNull @Override
        public VH onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            return new VH(LayoutInflater.from(parent.getContext()).inflate(R.layout.item_institution_result, parent, false));
        }
        @Override
        public void onBindViewHolder(@NonNull VH h, int pos) {
            InstitutionResult item = list.get(pos);
            h.title.setText(item.getTitle());
            h.itemView.setOnLongClickListener(v -> {
                if (!canManage || !(v.getContext() instanceof InstitutionDetailActivity)) return false;
                ((InstitutionDetailActivity) v.getContext())
                        .showResultActions(institutionId, item, this);
                return true;
            });
            h.details.setText(item.getDetails());
            h.date.setText(formatPublicationDate(item.getTimestamp()));

            h.btnView.setOnClickListener(v -> {
                android.content.Context ctx = v.getContext();
                if (item.getDocumentUrl() != null && !item.getDocumentUrl().trim().isEmpty()) {
                    try {
                        ctx.startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(item.getDocumentUrl())));
                    } catch (Exception e) {
                        es.dmoral.toasty.Toasty.info(ctx, ctx.getString(R.string.institution_opening_document), android.widget.Toast.LENGTH_SHORT).show();
                    }
                } else {
                    es.dmoral.toasty.Toasty.info(ctx, ctx.getString(R.string.institution_no_document_attached), android.widget.Toast.LENGTH_SHORT).show();
                }
            });
            h.btnShare.setOnClickListener(v -> {
                android.content.Context ctx = v.getContext();
                Intent intent = new Intent(Intent.ACTION_SEND);
                intent.setType("text/plain");
                intent.putExtra(Intent.EXTRA_SUBJECT, item.getTitle());
                intent.putExtra(Intent.EXTRA_TEXT, item.getTitle() + "\n\n" + item.getDetails());
                ctx.startActivity(Intent.createChooser(intent, ctx.getString(R.string.institution_share_result)));
            });
        }

        void replaceItem(InstitutionResult replacement) {
            for (int i = 0; i < list.size(); i++) {
                if (java.util.Objects.equals(list.get(i).getId(), replacement.getId())) {
                    list.set(i, replacement);
                    notifyItemChanged(i);
                    return;
                }
            }
        }
        void removeItem(String id) {
            for (int i = 0; i < list.size(); i++) {
                if (java.util.Objects.equals(list.get(i).getId(), id)) {
                    list.remove(i);
                    notifyItemRemoved(i);
                    return;
                }
            }
        }
        @Override public int getItemCount() { return list.size(); }
        static class VH extends RecyclerView.ViewHolder {
            TextView title, details, date;
            TextView btnView, btnShare;
            VH(View v) {
                super(v);
                title = v.findViewById(R.id.tvResultTitle);
                details = v.findViewById(R.id.tvResultDetails);
                date = v.findViewById(R.id.tvResultDate);
                btnView = v.findViewById(R.id.btnResultView);
                btnShare = v.findViewById(R.id.btnResultShare);
            }
        }
    }

    private static class EventsAdapter extends RecyclerView.Adapter<EventsAdapter.VH> {
        private final List<InstitutionEvent> list;
        private final String institutionId;
        private final boolean canManage;
        EventsAdapter(List<InstitutionEvent> list, String institutionId, boolean canManage) {
            this.list = list != null ? new ArrayList<>(list) : new ArrayList<>();
            this.institutionId = institutionId;
            this.canManage = canManage;
        }
        @NonNull @Override
        public VH onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            return new VH(LayoutInflater.from(parent.getContext()).inflate(R.layout.item_institution_event, parent, false));
        }
        @Override
        public void onBindViewHolder(@NonNull VH h, int pos) {
            InstitutionEvent item = list.get(pos);
            h.title.setText(item.getTitle());
            h.itemView.setOnLongClickListener(v -> {
                if (!canManage || !(v.getContext() instanceof InstitutionDetailActivity)) return false;
                ((InstitutionDetailActivity) v.getContext())
                        .showEventActions(institutionId, item, this);
                return true;
            });
            h.desc.setText(item.getDescription());
            h.dateLoc.setText((item.getDate() != null ? item.getDate() : "") + (item.getLocation() != null ? " • " + item.getLocation() : ""));
            if (h.publicationDate != null) {
                h.publicationDate.setText(formatPublicationDate(item.getTimestamp()));
            }

            h.btnRSVP.setOnClickListener(v -> es.dmoral.toasty.Toasty.success(v.getContext(), v.getContext().getString(R.string.institution_rsvp_recorded), android.widget.Toast.LENGTH_SHORT).show());
            h.btnCalendar.setOnClickListener(v -> es.dmoral.toasty.Toasty.info(v.getContext(), v.getContext().getString(R.string.institution_calendar_scheduled), android.widget.Toast.LENGTH_SHORT).show());
            h.btnShare.setOnClickListener(v -> {
                android.content.Context ctx = v.getContext();
                Intent intent = new Intent(Intent.ACTION_SEND);
                intent.setType("text/plain");
                intent.putExtra(Intent.EXTRA_SUBJECT, item.getTitle());
                intent.putExtra(Intent.EXTRA_TEXT, item.getTitle() + "\n" + item.getDescription() + "\n" + ctx.getString(R.string.institution_date_prefix) + item.getDate() + ctx.getString(R.string.institution_location_prefix) + item.getLocation());
                ctx.startActivity(Intent.createChooser(intent, ctx.getString(R.string.institution_share_event)));
            });
        }

        void replaceItem(InstitutionEvent replacement) {
            for (int i = 0; i < list.size(); i++) {
                if (java.util.Objects.equals(list.get(i).getId(), replacement.getId())) {
                    list.set(i, replacement);
                    notifyItemChanged(i);
                    return;
                }
            }
        }
        void removeItem(String id) {
            for (int i = 0; i < list.size(); i++) {
                if (java.util.Objects.equals(list.get(i).getId(), id)) {
                    list.remove(i);
                    notifyItemRemoved(i);
                    return;
                }
            }
        }
        @Override public int getItemCount() { return list.size(); }
        static class VH extends RecyclerView.ViewHolder {
            TextView title, desc, dateLoc, publicationDate, btnRSVP, btnCalendar;
            com.google.android.material.button.MaterialButton btnShare;
            VH(View v) {
                super(v);
                title = v.findViewById(R.id.tvEventTitle);
                desc = v.findViewById(R.id.tvEventDescription);
                dateLoc = v.findViewById(R.id.tvEventDateLocation);
                // Ajouter un champ separe sans modifier le fichier item_institution_event.xml.
                if (dateLoc != null && dateLoc.getParent() instanceof ViewGroup) {
                    ViewGroup parent = (ViewGroup) dateLoc.getParent();
                    publicationDate = new TextView(v.getContext());
                    publicationDate.setTextSize(12f);
                    publicationDate.setTextColor(android.graphics.Color.GRAY);
                    int insertionIndex = parent.indexOfChild(dateLoc) + 1;
                    parent.addView(publicationDate, insertionIndex);
                }
                btnRSVP = v.findViewById(R.id.btnEventRSVP);
                btnCalendar = v.findViewById(R.id.btnEventCalendar);
                btnShare = v.findViewById(R.id.btnEventShare);
            }
        }
    }

    // Les actions administrateur sont disponibles par appui long sur une fiche.
    private android.widget.EditText editField(String value, String hint) {
        android.widget.EditText field = new android.widget.EditText(this);
        field.setSingleLine(false);
        field.setHint(hint);
        field.setText(value != null ? value : "");
        return field;
    }

    private android.widget.LinearLayout editFields(android.widget.EditText... fields) {
        android.widget.LinearLayout column = new android.widget.LinearLayout(this);
        column.setOrientation(android.widget.LinearLayout.VERTICAL);
        int pad = (int) (20 * getResources().getDisplayMetrics().density);
        column.setPadding(pad, pad / 2, pad, pad / 2);
        for (android.widget.EditText field : fields) column.addView(field);
        return column;
    }

    private void showResultActions(String institutionId, InstitutionResult item, ResultsAdapter adapter) {
        if (!isInstitutionAdmin()) return;
        new androidx.appcompat.app.AlertDialog.Builder(this)
                .setTitle(item.getTitle())
                .setItems(new String[]{getString(R.string.btn_edit), getString(R.string.delete)}, (d, choice) -> {
                    if (choice == 0) {
                        android.widget.EditText title = editField(item.getTitle(), getString(R.string.inst_label_title));
                        android.widget.EditText details = editField(item.getDetails(), getString(R.string.inst_label_details));
                        new androidx.appcompat.app.AlertDialog.Builder(this)
                                .setTitle(getString(R.string.inst_result_edit_title))
                                .setView(editFields(title, details))
                                .setPositiveButton(getString(R.string.btn_save), (dlg, which) -> {
                                    String t = title.getText().toString().trim();
                                    String desc = details.getText().toString().trim();
                                    if (t.isEmpty()) {
                                        android.widget.Toast.makeText(this, getString(R.string.inst_title_required), android.widget.Toast.LENGTH_SHORT).show();
                                        return;
                                    }
                                    new InstitutionRepository(this).updateResult(institutionId, item.getId(), t, desc,
                                            () -> {
                                                adapter.replaceItem(new InstitutionResult(item.getId(), institutionId,
                                                        t, desc, item.getDocumentUrl(), item.getTimestamp()));
                                                android.widget.Toast.makeText(this, getString(R.string.inst_result_modified), android.widget.Toast.LENGTH_SHORT).show();
                                            }, () -> reportInstitutionError());
                                }).setNegativeButton(getString(R.string.cancel), null).show();
                    } else {
                        new androidx.appcompat.app.AlertDialog.Builder(this)
                                .setTitle(getString(R.string.inst_result_delete_title))
                                .setMessage(getString(R.string.inst_operation_irreversible))
                                .setPositiveButton(getString(R.string.delete), (dlg, which) ->
                                        new InstitutionRepository(this).deleteResult(institutionId, item.getId(),
                                                () -> adapter.removeItem(item.getId()), () -> reportInstitutionError()))
                                .setNegativeButton(getString(R.string.cancel), null).show();
                    }
                }).show();
    }

    private void showEventActions(String institutionId, InstitutionEvent item, EventsAdapter adapter) {
        if (!isInstitutionAdmin()) return;
        new androidx.appcompat.app.AlertDialog.Builder(this)
                .setTitle(item.getTitle())
                .setItems(new String[]{getString(R.string.btn_edit), getString(R.string.delete)}, (d, choice) -> {
                    if (choice == 0) {
                        android.widget.EditText title = editField(item.getTitle(), getString(R.string.inst_label_title));
                        android.widget.EditText description = editField(item.getDescription(), getString(R.string.inst_label_description));
                        android.widget.EditText date = editField(item.getDate(), getString(R.string.inst_label_date));
                        android.widget.EditText location = editField(item.getLocation(), getString(R.string.inst_label_location));
                        new androidx.appcompat.app.AlertDialog.Builder(this)
                                .setTitle(getString(R.string.inst_event_edit_title))
                                .setView(editFields(title, description, date, location))
                                .setPositiveButton(getString(R.string.btn_save), (dlg, which) -> {
                                    String t = title.getText().toString().trim();
                                    String desc = description.getText().toString().trim();
                                    String dt = date.getText().toString().trim();
                                    String loc = location.getText().toString().trim();
                                    if (t.isEmpty()) {
                                        android.widget.Toast.makeText(this, getString(R.string.inst_title_required), android.widget.Toast.LENGTH_SHORT).show();
                                        return;
                                    }
                                    new InstitutionRepository(this).updateEvent(institutionId, item.getId(),
                                            t, desc, dt, loc, () -> {
                                                adapter.replaceItem(new InstitutionEvent(item.getId(), institutionId,
                                                        t, desc, dt, loc, item.getImageUrl(), item.getTimestamp()));
                                                android.widget.Toast.makeText(this, getString(R.string.inst_event_modified), android.widget.Toast.LENGTH_SHORT).show();
                                            }, () -> reportInstitutionError());
                                }).setNegativeButton(getString(R.string.cancel), null).show();
                    } else {
                        new androidx.appcompat.app.AlertDialog.Builder(this)
                                .setTitle(getString(R.string.inst_event_delete_title))
                                .setMessage(getString(R.string.inst_operation_irreversible))
                                .setPositiveButton(getString(R.string.delete), (dlg, which) ->
                                        new InstitutionRepository(this).deleteEvent(institutionId, item.getId(),
                                                () -> adapter.removeItem(item.getId()), () -> reportInstitutionError()))
                                .setNegativeButton(getString(R.string.cancel), null).show();
                    }
                }).show();
    }

    private void reportInstitutionError() {
        android.widget.Toast.makeText(this, getString(R.string.inst_operation_impossible), android.widget.Toast.LENGTH_SHORT).show();
    }

    public void showCommentsDialog(String newsId, String newsTitle) {
        android.content.Context ctx = this;
        View dialogView = LayoutInflater.from(ctx).inflate(R.layout.dialog_institution_comments, null);
        TextView tvTitle = dialogView.findViewById(R.id.tvCommentsTitle);
        tvTitle.setText(getString(R.string.comments_title_format, newsTitle));

        RecyclerView rvComments = dialogView.findViewById(R.id.rvCommentsList);
        android.widget.EditText etInput = dialogView.findViewById(R.id.etCommentInput);
        Button btnSend = dialogView.findViewById(R.id.btnSendComment);

        rvComments.setLayoutManager(new LinearLayoutManager(ctx));
        List<CommentItem> commentsList = new ArrayList<>();
        CommentsAdapter adapter = new CommentsAdapter(commentsList, new SessionManager(ctx).getUserId(), newsId);
        rvComments.setAdapter(adapter);

        DatabaseReference ref = FirebaseDatabase.getInstance().getReference("institution_news_comments").child(newsId);
        ValueEventListener listener = new ValueEventListener() {
            @Override
            public void onDataChange(@NonNull DataSnapshot snapshot) {
                commentsList.clear();
                for (DataSnapshot ds : snapshot.getChildren()) {
                    CommentItem item = ds.getValue(CommentItem.class);
                    if (item != null) {
                        if (item.getId() == null) item.setId(ds.getKey());
                        commentsList.add(item);
                    }
                }
                commentsList.sort((a, b) -> Long.compare(b.getTimestamp(), a.getTimestamp()));
                adapter.notifyDataSetChanged();
            }
            @Override public void onCancelled(@NonNull DatabaseError error) {}
        };
        ref.addValueEventListener(listener);

        androidx.appcompat.app.AlertDialog dialog = new androidx.appcompat.app.AlertDialog.Builder(ctx)
                .setView(dialogView)
                .setPositiveButton(R.string.close, null)
                .create();

        btnSend.setOnClickListener(v -> {
            String text = etInput.getText().toString().trim();
            if (!text.isEmpty()) {
                UserRepository uRepo = new UserRepository(ctx);
                User u = uRepo.getUserById(new SessionManager(ctx).getUserId());
                String uName = u != null ? u.getName() : getString(R.string.default_user_name);
                String uAvatar = u != null ? u.getProfileImage() : null;
                InstitutionRepository repo = new InstitutionRepository(ctx);
                repo.addNewsComment(newsId, new SessionManager(ctx).getUserId(), uName, uAvatar, text, () -> {
                    etInput.setText("");
                    if (rvComments != null) {
                        rvComments.scrollToPosition(0);
                    }
                    es.dmoral.toasty.Toasty.success(ctx, ctx.getString(R.string.toast_comment_added), android.widget.Toast.LENGTH_SHORT).show();
                });
            }
        });

        dialog.setOnDismissListener(d -> ref.removeEventListener(listener));
        dialog.show();
    }

    public static class CommentItem {
        private String id;
        private int userId;
        private String userName;
        private String userAvatar;
        private String comment;
        private long timestamp;

        public CommentItem() {}

        public String getId() { return id; }
        public void setId(String id) { this.id = id; }
        public int getUserId() { return userId; }
        public String getUserName() { return userName; }
        public String getUserAvatar() { return userAvatar; }
        public String getComment() { return comment; }
        public long getTimestamp() { return timestamp; }
    }

    private static class CommentsAdapter extends RecyclerView.Adapter<CommentsAdapter.VH> {
        private final List<CommentItem> list;
        private final int currentUserId;
        private final String newsId;

        CommentsAdapter(List<CommentItem> list, int currentUserId, String newsId) {
            this.list = list;
            this.currentUserId = currentUserId;
            this.newsId = newsId;
        }

        @NonNull @Override
        public VH onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            return new VH(LayoutInflater.from(parent.getContext()).inflate(R.layout.item_institution_comment, parent, false));
        }

        @Override
        public void onBindViewHolder(@NonNull VH h, int pos) {
            CommentItem item = list.get(pos);
            h.name.setText(item.getUserName());
            h.body.setText(item.getComment());
            h.time.setText(item.getTimestamp() > 0 ? new SimpleDateFormat("dd/MM HH:mm", Locale.getDefault()).format(new Date(item.getTimestamp())) : "");

            if (item.getUserAvatar() != null && !item.getUserAvatar().trim().isEmpty()) {
                Glide.with(h.itemView.getContext()).load(item.getUserAvatar()).placeholder(R.drawable.ic_profile).into(h.avatar);
            } else {
                h.avatar.setImageResource(R.drawable.ic_profile);
            }

            if (item.getUserId() == currentUserId) {
                h.action.setText(R.string.delete);
                h.action.setTextColor(ContextCompat.getColor(h.action.getContext(), R.color.color_red_c62828));
                h.action.setOnClickListener(v -> {
                    InstitutionRepository repo = new InstitutionRepository(v.getContext());
                    repo.deleteNewsComment(newsId, item.getId(), () -> {
                        es.dmoral.toasty.Toasty.success(v.getContext(), v.getContext().getString(R.string.institution_comment_deleted), android.widget.Toast.LENGTH_SHORT).show();
                    });
                });
            } else {
                h.action.setText(R.string.report_flag);
                h.action.setTextColor(ContextCompat.getColor(h.action.getContext(), R.color.color_red_c62828));
                h.action.setOnClickListener(v -> {
                    es.dmoral.toasty.Toasty.success(v.getContext(), v.getContext().getString(R.string.institution_comment_reported), android.widget.Toast.LENGTH_SHORT).show();
                });
            }
        }

        @Override public int getItemCount() { return list.size(); }

        static class VH extends RecyclerView.ViewHolder {
            ImageView avatar;
            TextView name, time, body, action;
            VH(View v) {
                super(v);
                avatar = v.findViewById(R.id.imgCommentUserAvatar);
                name = v.findViewById(R.id.tvCommentUserName);
                time = v.findViewById(R.id.tvCommentTime);
                body = v.findViewById(R.id.tvCommentBody);
                action = v.findViewById(R.id.tvCommentAction);
            }
        }
    }
}
