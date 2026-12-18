package td.teladoum.baobab.activities;

import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.MotionEvent;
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
        td.teladoum.baobab.utils.WindowUtils.makeViewMovable(fabAdd);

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

        fabAdd.setOnTouchListener(new View.OnTouchListener() {
            private float startX, startY;
            private float initialTranslationX, initialTranslationY;
            private boolean isDragging = false;
            private long downTime;

            @Override
            public boolean onTouch(View view, MotionEvent event) {
                switch (event.getAction()) {
                    case MotionEvent.ACTION_DOWN:
                        startX = event.getRawX();
                        startY = event.getRawY();
                        initialTranslationX = view.getTranslationX();
                        initialTranslationY = view.getTranslationY();
                        isDragging = false;
                        downTime = System.currentTimeMillis();
                        return true;

                    case MotionEvent.ACTION_MOVE:
                        float dx = event.getRawX() - startX;
                        float dy = event.getRawY() - startY;

                        if (Math.abs(dx) > 10 || Math.abs(dy) > 10) {
                            isDragging = true;
                        }

                        view.setTranslationX(initialTranslationX + dx);
                        view.setTranslationY(initialTranslationY + dy);
                        return true;

                    case MotionEvent.ACTION_UP:
                        if (!isDragging && (System.currentTimeMillis() - downTime < 200)) {
                            view.performClick();
                        }
                        return true;
                }
                return false;
            }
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
            rvContent.setAdapter(new NewsAdapter(newsList, userId));
        } else if (tab == 1) {
            List<InstitutionResult> resultsList = viewModel.getResults(institution.getId());
            rvContent.setAdapter(new ResultsAdapter(resultsList));
        } else if (tab == 2) {
            List<InstitutionEvent> eventsList = viewModel.getEvents(institution.getId());
            rvContent.setAdapter(new EventsAdapter(eventsList));
        }
    }



    // Adapters
    private static class NewsAdapter extends RecyclerView.Adapter<NewsAdapter.VH> {
        private final List<InstitutionNews> list;
        private final int currentUserId;

        NewsAdapter(List<InstitutionNews> list, int currentUserId) {
            this.list = list;
            this.currentUserId = currentUserId;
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
            h.date.setText(item.getTimestamp() > 0 ? new SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.getDefault()).format(new Date(item.getTimestamp())) : "");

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
                if (currentUserId <= 0) return false;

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
            TextView btnLike, btnComment, btnShare;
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
        ResultsAdapter(List<InstitutionResult> list) { this.list = list; }
        @NonNull @Override
        public VH onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            return new VH(LayoutInflater.from(parent.getContext()).inflate(R.layout.item_institution_result, parent, false));
        }
        @Override
        public void onBindViewHolder(@NonNull VH h, int pos) {
            InstitutionResult item = list.get(pos);
            h.title.setText(item.getTitle());
            h.details.setText(item.getDetails());
            h.date.setText(item.getTimestamp() > 0 ? new SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.getDefault()).format(new Date(item.getTimestamp())) : "");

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
        EventsAdapter(List<InstitutionEvent> list) { this.list = list; }
        @NonNull @Override
        public VH onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            return new VH(LayoutInflater.from(parent.getContext()).inflate(R.layout.item_institution_event, parent, false));
        }
        @Override
        public void onBindViewHolder(@NonNull VH h, int pos) {
            InstitutionEvent item = list.get(pos);
            h.title.setText(item.getTitle());
            h.desc.setText(item.getDescription());
            h.dateLoc.setText((item.getDate() != null ? item.getDate() : "") + (item.getLocation() != null ? " • " + item.getLocation() : ""));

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
        @Override public int getItemCount() { return list.size(); }
        static class VH extends RecyclerView.ViewHolder {
            TextView title, desc, dateLoc, btnRSVP, btnCalendar, btnShare;
            VH(View v) {
                super(v);
                title = v.findViewById(R.id.tvEventTitle);
                desc = v.findViewById(R.id.tvEventDescription);
                dateLoc = v.findViewById(R.id.tvEventDateLocation);
                btnRSVP = v.findViewById(R.id.btnEventRSVP);
                btnCalendar = v.findViewById(R.id.btnEventCalendar);
                btnShare = v.findViewById(R.id.btnEventShare);
            }
        }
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
