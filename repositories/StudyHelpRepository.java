package td.teladoum.baobab.repositories;

import android.content.Context;
import android.content.SharedPreferences;

import androidx.annotation.NonNull;

import com.google.firebase.database.DataSnapshot;
import com.google.firebase.database.DatabaseError;
import com.google.firebase.database.DatabaseReference;
import com.google.firebase.database.ValueEventListener;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import td.teladoum.baobab.firebase.FirebaseHelper;
import td.teladoum.baobab.models.StudyQuestion;
import td.teladoum.baobab.models.StudyReply;
import td.teladoum.baobab.utils.SessionManager;
import td.teladoum.baobab.utils.TimeUtils;

/**
 * Repository Cloud-Native pour la gestion des questions d'entraide scolaire et des réponses.
 */
public class StudyHelpRepository {

    private static final Map<Integer, StudyQuestion> questionCache = new ConcurrentHashMap<>();
    private static final Map<Integer, List<StudyReply>> replyCache = new ConcurrentHashMap<>();
    private final Context context;

    private static final String PREF_STUDY_QUESTIONS = "baobab_study_questions_pref";
    private static final String KEY_STUDY_QUESTIONS_JSON = "study_questions_json";

    public StudyHelpRepository(Context context) {
        this.context = context != null ? context.getApplicationContext() : null;
        if (this.context != null) {
            loadCachedQuestions(this.context);
        }
    }

    public static void saveCachedQuestions(Context context) {
        if (context == null) return;
        try {
            SharedPreferences prefs = context.getSharedPreferences(PREF_STUDY_QUESTIONS, Context.MODE_PRIVATE);
            JSONArray array = new JSONArray();
            for (StudyQuestion q : questionCache.values()) {
                if (q.isReported()) continue;
                JSONObject obj = new JSONObject();
                obj.put("id", q.getId());
                obj.put("userId", q.getUserId());
                obj.put("authorName", q.getAuthorName() != null ? q.getAuthorName() : "");
                obj.put("authorProfileImage", q.getAuthorProfileImage() != null ? q.getAuthorProfileImage() : "");
                obj.put("title", q.getTitle() != null ? q.getTitle() : "");
                obj.put("content", q.getContent() != null ? q.getContent() : "");
                obj.put("category", q.getCategory() != null ? q.getCategory() : "");
                obj.put("imagePath", q.getImagePath() != null ? q.getImagePath() : "");
                obj.put("createdAt", q.getCreatedAt() != null ? q.getCreatedAt() : "");
                obj.put("likesCount", q.getLikesCount());
                obj.put("likedByCurrentUser", q.isLikedByCurrentUser());
                array.put(obj);
            }
            prefs.edit().putString(KEY_STUDY_QUESTIONS_JSON, array.toString()).apply();
        } catch (Exception ignored) {}
    }

    public static void loadCachedQuestions(Context context) {
        if (context == null) return;
        if (!questionCache.isEmpty()) return;
        try {
            SharedPreferences prefs = context.getSharedPreferences(PREF_STUDY_QUESTIONS, Context.MODE_PRIVATE);
            String jsonStr = prefs.getString(KEY_STUDY_QUESTIONS_JSON, "[]");
            JSONArray array = new JSONArray(jsonStr);
            for (int i = 0; i < array.length(); i++) {
                JSONObject obj = array.getJSONObject(i);
                int id = obj.optInt("id");
                int userId = obj.optInt("userId");
                String authorName = obj.optString("authorName");
                String authorProfileImage = obj.optString("authorProfileImage");
                String title = obj.optString("title");
                String content = obj.optString("content");
                String category = obj.optString("category");
                String imagePath = obj.optString("imagePath");
                String createdAt = obj.optString("createdAt");
                int likesCount = obj.optInt("likesCount");
                boolean likedByCurrentUser = obj.optBoolean("likedByCurrentUser");

                if (id != 0) {
                    StudyQuestion q = new StudyQuestion(id, userId, authorName, authorProfileImage, title, content, category, imagePath, createdAt);
                    q.setLikesCount(likesCount);
                    q.setLikedByCurrentUser(likedByCurrentUser);
                    questionCache.put(id, q);
                }
            }
        } catch (Exception ignored) {}
    }

    public List<StudyQuestion> getAllQuestions() {
        List<StudyQuestion> list = new ArrayList<>(questionCache.values());
        for (StudyQuestion q : list) {
            List<StudyReply> reps = replyCache.get(q.getId());
            if (reps != null) {
                q.setRepliesCount(reps.size());
            }
        }
        list.sort((q1, q2) -> Integer.compare(q2.getId(), q1.getId()));
        return list;
    }

    public interface QuestionPublishCallback {
        void onSuccess(int questionId);
        void onFailure(Exception error);
    }

    public void publishQuestion(int userId, String authorName, String authorAvatar,
                                String title, String content, String category, String imagePath,
                                Runnable onSuccess, Runnable onFailure) {
        publishQuestionWithId(userId, authorName, authorAvatar, title, content, category,
                imagePath, new QuestionPublishCallback() {
                    @Override public void onSuccess(int questionId) {
                        if (onSuccess != null) onSuccess.run();
                    }
                    @Override public void onFailure(Exception error) {
                        if (onFailure != null) onFailure.run();
                    }
                });
    }

    public interface QuestionIdSuccess { void onSuccess(int questionId); }

    public void publishQuestionWithId(int userId, String authorName, String authorAvatar,
                                      String title, String content, String category, String imagePath,
                                      QuestionIdSuccess onSuccess, Runnable onFailure) {
        publishQuestionWithId(userId, authorName, authorAvatar, title, content, category,
                imagePath, new QuestionPublishCallback() {
                    @Override public void onSuccess(int questionId) {
                        if (onSuccess != null) onSuccess.onSuccess(questionId);
                    }
                    @Override public void onFailure(Exception error) {
                        if (onFailure != null) onFailure.run();
                    }
                });
    }

    public void publishQuestionWithId(int userId, String authorName, String authorAvatar,
                                      String title, String content, String category, String imagePath,
                                      QuestionPublishCallback callback) {
        if (userId <= 0 || title == null || title.trim().isEmpty()
                || content == null || content.trim().isEmpty()) {
            if (callback != null) callback.onFailure(new IllegalArgumentException("Question invalide"));
            return;
        }
        int id = (java.util.UUID.randomUUID().hashCode() & 0x7fffffff);
        if (id == 0) id = 1;
        StudyQuestion question = new StudyQuestion(id, userId, authorName, authorAvatar,
                title, content, category, imagePath, TimeUtils.getCurrentLocalDateTime());
        // Le cache local n'est valide qu'apres confirmation du serveur.
        try {
            final int questionId = id;
            FirebaseHelper.getInstance().getRealtimeDb()
                    .getReference("study_help_questions").child(String.valueOf(questionId))
                    .setValue(question)
                    .addOnSuccessListener(unused -> {
                        questionCache.put(questionId, question);
                        saveCachedQuestions(context);
                        if (callback != null) callback.onSuccess(questionId);
                    })
                    .addOnFailureListener(error -> {
                        if (callback != null) callback.onFailure(error);
                    });
        } catch (Exception e) {
            if (callback != null) callback.onFailure(e);
        }
    }

    public void syncQuestionsFromCloud(Runnable onComplete) {
        int currentUserId = -1;
        try {
            if (context != null) {
                SessionManager sm = new SessionManager(context);
                currentUserId = sm.getUserId();
            }
        } catch (Exception ignored) {}

        try {
            DatabaseReference ref = FirebaseHelper.getInstance().getRealtimeDb().getReference("study_help_questions");
            final int finalUserId = currentUserId;
            ref.addListenerForSingleValueEvent(new ValueEventListener() {
                @Override
                public void onDataChange(@NonNull DataSnapshot snapshot) {
                    Map<Integer, StudyQuestion> previous = new java.util.HashMap<>(questionCache);
                    questionCache.clear();
                    List<com.google.android.gms.tasks.Task<Void>> tasks = new ArrayList<>();
                    for (DataSnapshot snap : snapshot.getChildren()) {
                        try {
                            StudyQuestion q = snap.getValue(StudyQuestion.class);
                            if (q != null && !q.isReported()) {
                                StudyQuestion cached = previous.get(q.getId());
                                if (cached != null) {
                                    q.setLikedByCurrentUser(cached.isLikedByCurrentUser());
                                    q.setLikesCount(cached.getLikesCount());
                                }

                                questionCache.put(q.getId(), q);
                                syncRepliesForCount(q.getId(), onComplete);

                                if (finalUserId != -1) {
                                    com.google.android.gms.tasks.Task<Void> task = FirebaseHelper.getInstance().getRealtimeDb()
                                            .getReference("study_question_likes")
                                            .child(String.valueOf(q.getId()))
                                            .child(String.valueOf(finalUserId))
                                            .get()
                                            .addOnSuccessListener(ds -> {
                                                Boolean liked = ds.getValue(Boolean.class);
                                                q.setLikedByCurrentUser(liked != null && liked);
                                            })
                                            .continueWith(t -> null);
                                    tasks.add(task);
                                }
                            }
                        } catch (Exception ignored) {}
                    }

                    Runnable notifyDone = () -> {
                        saveCachedQuestions(context);
                        if (onComplete != null) onComplete.run();
                    };

                    if (!tasks.isEmpty() && finalUserId != -1) {
                        com.google.android.gms.tasks.Tasks.whenAllComplete(tasks).addOnCompleteListener(t -> notifyDone.run());
                    } else {
                        notifyDone.run();
                    }
                }

                @Override
                public void onCancelled(@NonNull DatabaseError error) {
                    if (onComplete != null) onComplete.run();
                }
            });
        } catch (Exception e) {
            if (onComplete != null) onComplete.run();
        }
    }

    public boolean toggleLikeQuestion(int questionId, int currentUserId, Runnable onSuccess) {
        StudyQuestion q = questionCache.get(questionId);
        boolean nowLiked = false;
        if (q != null) {
            boolean wasLiked = q.isLikedByCurrentUser();
            nowLiked = !wasLiked;
            q.setLikedByCurrentUser(nowLiked);
            q.setLikesCount(Math.max(0, q.getLikesCount() + (nowLiked ? 1 : -1)));
            saveCachedQuestions(context);
        }

        try {
            if (q != null) {
                DatabaseReference ref = FirebaseHelper.getInstance().getRealtimeDb().getReference("study_help_questions").child(String.valueOf(questionId));
                ref.child("likesCount").setValue(q.getLikesCount());
            }

            if (currentUserId != -1) {
                FirebaseHelper.getInstance().getRealtimeDb().getReference("study_question_likes").child(String.valueOf(questionId)).child(String.valueOf(currentUserId))
                        .setValue(nowLiked ? true : null)
                        .addOnSuccessListener(aVoid -> {
                            if (onSuccess != null) onSuccess.run();
                        })
                        .addOnFailureListener(e -> {
                            if (onSuccess != null) onSuccess.run();
                        });
            } else {
                if (onSuccess != null) onSuccess.run();
            }
        } catch (Exception e) {
            if (onSuccess != null) onSuccess.run();
        }
        return nowLiked;
    }

    public void reportQuestion(int questionId, Runnable onSuccess) {
        StudyQuestion q = questionCache.get(questionId);
        if (q != null) {
            q.setReported(true);
            questionCache.remove(questionId);
            saveCachedQuestions(context);
        }
        try {
            DatabaseReference ref = FirebaseHelper.getInstance().getRealtimeDb().getReference("study_help_questions").child(String.valueOf(questionId));
            ref.child("reported").setValue(true).addOnSuccessListener(aVoid -> {
                if (onSuccess != null) onSuccess.run();
            }).addOnFailureListener(e -> {
                if (onSuccess != null) onSuccess.run();
            });
            DatabaseReference repliesRef = FirebaseHelper.getInstance().getRealtimeDb().getReference("study_help_replies").child(String.valueOf(questionId));
            repliesRef.removeValue();
        } catch (Exception e) {
            if (onSuccess != null) onSuccess.run();
        }
    }

    private void syncRepliesForCount(int questionId, Runnable onComplete) {
        try {
            DatabaseReference ref = FirebaseHelper.getInstance().getRealtimeDb().getReference("study_help_replies").child(String.valueOf(questionId));
            ref.addListenerForSingleValueEvent(new ValueEventListener() {
                @Override
                public void onDataChange(@NonNull DataSnapshot snapshot) {
                    List<StudyReply> replies = new ArrayList<>();
                    for (DataSnapshot snap : snapshot.getChildren()) {
                        try {
                            StudyReply r = snap.getValue(StudyReply.class);
                            if (r != null && !r.isReported()) {
                                replies.add(r);
                            }
                        } catch (Exception ignored) {}
                    }
                    replies.sort((r1, r2) -> {
                        String t1 = r1 != null && r1.getCreatedAt() != null ? r1.getCreatedAt() : "";
                        String t2 = r2 != null && r2.getCreatedAt() != null ? r2.getCreatedAt() : "";
                        int timeCompare = t2.compareTo(t1);
                        if (timeCompare != 0) {
                            return timeCompare;
                        }
                        return Integer.compare(r2 != null ? r2.getId() : 0, r1 != null ? r1.getId() : 0);
                    });
                    replyCache.put(questionId, replies);
                    StudyQuestion q = questionCache.get(questionId);
                    if (q != null) {
                        q.setRepliesCount(replies.size());
                    }
                    if (onComplete != null) onComplete.run();
                }

                @Override
                public void onCancelled(@NonNull DatabaseError error) {}
            });
        } catch (Exception ignored) {}
    }

    public List<StudyReply> getReplies(int questionId) {
        List<StudyReply> list = replyCache.get(questionId);
        if (list == null) return new ArrayList<>();
        List<StudyReply> copy = new ArrayList<>(list);
        copy.sort((r1, r2) -> {
            String t1 = r1 != null && r1.getCreatedAt() != null ? r1.getCreatedAt() : "";
            String t2 = r2 != null && r2.getCreatedAt() != null ? r2.getCreatedAt() : "";
            int timeCompare = t2.compareTo(t1);
            if (timeCompare != 0) {
                return timeCompare;
            }
            return Integer.compare(r2 != null ? r2.getId() : 0, r1 != null ? r1.getId() : 0);
        });
        return copy;
    }

    public void publishReply(int questionId, int userId, String authorName, String authorAvatar, String content, String imagePath, Runnable onSuccess) {
        int id = Math.abs((questionId + "_" + userId + "_" + System.currentTimeMillis() + "_" + Math.random()).hashCode());
        String createdAt = TimeUtils.getCurrentLocalDateTime();

        StudyReply reply = new StudyReply(id, questionId, userId, authorName, authorAvatar, content, createdAt, imagePath);
        List<StudyReply> list = replyCache.computeIfAbsent(questionId, k -> Collections.synchronizedList(new ArrayList<>()));
        synchronized (list) {
            list.add(reply);
            list.sort((r1, r2) -> {
                String t1 = r1 != null && r1.getCreatedAt() != null ? r1.getCreatedAt() : "";
                String t2 = r2 != null && r2.getCreatedAt() != null ? r2.getCreatedAt() : "";
                int timeCompare = t2.compareTo(t1);
                if (timeCompare != 0) {
                    return timeCompare;
                }
                return Integer.compare(r2 != null ? r2.getId() : 0, r1 != null ? r1.getId() : 0);
            });
        }

        try {
            DatabaseReference ref = FirebaseHelper.getInstance().getRealtimeDb().getReference("study_help_replies").child(String.valueOf(questionId)).child(String.valueOf(id));
            ref.setValue(reply).addOnSuccessListener(aVoid -> {
                if (onSuccess != null) onSuccess.run();
            }).addOnFailureListener(e -> {
                if (onSuccess != null) onSuccess.run();
            });
        } catch (Exception e) {
            if (onSuccess != null) onSuccess.run();
        }
    }

    public void editReply(int questionId, int replyId, String newContent, Runnable onSuccess) {
        List<StudyReply> list = replyCache.get(questionId);
        if (list != null) {
            synchronized (list) {
                for (StudyReply r : list) {
                    if (r.getId() == replyId) {
                        r.setContent(newContent);
                        break;
                    }
                }
            }
        }
        try {
            DatabaseReference ref = FirebaseHelper.getInstance().getRealtimeDb().getReference("study_help_replies").child(String.valueOf(questionId)).child(String.valueOf(replyId));
            ref.child("content").setValue(newContent).addOnSuccessListener(aVoid -> {
                if (onSuccess != null) onSuccess.run();
            }).addOnFailureListener(e -> {
                if (onSuccess != null) onSuccess.run();
            });
        } catch (Exception e) {
            if (onSuccess != null) onSuccess.run();
        }
    }

    public void reportReply(int questionId, int replyId, Runnable onSuccess) {
        try {
            DatabaseReference ref = FirebaseHelper.getInstance().getRealtimeDb().getReference("study_help_replies").child(String.valueOf(questionId)).child(String.valueOf(replyId));
            ref.child("reported").setValue(true).addOnSuccessListener(aVoid -> {
                if (onSuccess != null) onSuccess.run();
            }).addOnFailureListener(e -> {
                if (onSuccess != null) onSuccess.run();
            });
        } catch (Exception e) {
            if (onSuccess != null) onSuccess.run();
        }
    }

    public void syncRepliesFromCloud(int questionId, Runnable onComplete) {
        int currentUserId = -1;
        try {
            if (context != null) {
                SessionManager sm = new SessionManager(context);
                currentUserId = sm.getUserId();
            }
        } catch (Exception ignored) {}

        try {
            DatabaseReference ref = FirebaseHelper.getInstance().getRealtimeDb().getReference("study_help_replies").child(String.valueOf(questionId));
            final int finalUserId = currentUserId;
            ref.addValueEventListener(new ValueEventListener() {
                @Override
                public void onDataChange(@NonNull DataSnapshot snapshot) {
                    List<StudyReply> replies = Collections.synchronizedList(new ArrayList<>());
                    List<com.google.android.gms.tasks.Task<Void>> likeTasks = new ArrayList<>();
                    List<StudyReply> cachedReplies = replyCache.get(questionId);

                    for (DataSnapshot snap : snapshot.getChildren()) {
                        try {
                            StudyReply r = snap.getValue(StudyReply.class);
                            if (r != null && !r.isReported()) {
                                // First check cache to preserve local like state immediately
                                if (cachedReplies != null) {
                                    for (StudyReply cached : cachedReplies) {
                                        if (cached.getId() == r.getId()) {
                                            r.setLikedByCurrentUser(cached.isLikedByCurrentUser());
                                            break;
                                        }
                                    }
                                }

                                if (finalUserId != -1) {
                                    com.google.android.gms.tasks.Task<Void> task = FirebaseHelper.getInstance().getRealtimeDb().getReference("study_reply_likes").child(String.valueOf(r.getId())).child(String.valueOf(finalUserId))
                                            .get().addOnSuccessListener(ds -> {
                                                Boolean liked = ds.getValue(Boolean.class);
                                                r.setLikedByCurrentUser(liked != null && liked);
                                            }).continueWith(t -> null);
                                    likeTasks.add(task);

                                    com.google.android.gms.tasks.Task<Void> reactionTask = FirebaseHelper.getInstance().getRealtimeDb().getReference("study_reply_reactions").child(String.valueOf(r.getId())).child(String.valueOf(finalUserId))
                                            .get().addOnSuccessListener(ds -> {
                                                String reaction = ds.getValue(String.class);
                                                if (reaction != null && !reaction.isEmpty()) {
                                                    r.setUserReactionType(reaction);
                                                    r.setLikedByCurrentUser(true);
                                                }
                                            }).continueWith(t -> null);
                                    likeTasks.add(reactionTask);
                                }
                                replies.add(r);
                            }
                        } catch (Exception ignored) {}
                    }

                    Runnable updateUiAndCache = () -> {
                        // Sort stably: reverse chronologically by createdAt, then by id descending
                        replies.sort((r1, r2) -> {
                            String t1 = r1 != null && r1.getCreatedAt() != null ? r1.getCreatedAt() : "";
                            String t2 = r2 != null && r2.getCreatedAt() != null ? r2.getCreatedAt() : "";
                            int timeCompare = t2.compareTo(t1);
                            if (timeCompare != 0) {
                                return timeCompare;
                            }
                            return Integer.compare(r2 != null ? r2.getId() : 0, r1 != null ? r1.getId() : 0);
                        });

                        replyCache.put(questionId, replies);
                        StudyQuestion q = questionCache.get(questionId);
                        if (q != null) {
                            q.setRepliesCount(replies.size());
                        }
                        if (onComplete != null) onComplete.run();
                    };

                    if (!likeTasks.isEmpty() && finalUserId != -1) {
                        com.google.android.gms.tasks.Tasks.whenAllComplete(likeTasks).addOnCompleteListener(task -> updateUiAndCache.run());
                    } else {
                        updateUiAndCache.run();
                    }
                }

                @Override
                public void onCancelled(@NonNull DatabaseError error) {
                    if (onComplete != null) onComplete.run();
                }
            });
        } catch (Exception e) {
            if (onComplete != null) onComplete.run();
        }
    }

    public void deleteQuestion(int questionId, Runnable onSuccess) {
        questionCache.remove(questionId);
        replyCache.remove(questionId);
        saveCachedQuestions(context);
        try {
            DatabaseReference ref = FirebaseHelper.getInstance().getRealtimeDb().getReference("study_help_questions").child(String.valueOf(questionId));
            ref.removeValue().addOnSuccessListener(aVoid -> {
                if (onSuccess != null) onSuccess.run();
            }).addOnFailureListener(e -> {
                if (onSuccess != null) onSuccess.run();
            });
            DatabaseReference repliesRef = FirebaseHelper.getInstance().getRealtimeDb().getReference("study_help_replies").child(String.valueOf(questionId));
            repliesRef.removeValue();
        } catch (Exception e) {
            if (onSuccess != null) onSuccess.run();
        }
    }

    public void setReplyReaction(int questionId, int replyId, int userId, String reactionType, Runnable onSuccess) {
        List<StudyReply> list = replyCache.get(questionId);
        if (list != null) {
            synchronized (list) {
                for (StudyReply r : list) {
                    if (r.getId() == replyId) {
                        boolean hadReaction = r.isLikedByCurrentUser() || (r.getUserReactionType() != null && !r.getUserReactionType().isEmpty());
                        r.setUserReactionType(reactionType);

                        if (reactionType != null && !reactionType.trim().isEmpty() && !"UNLIKE".equalsIgnoreCase(reactionType)) {
                            r.setLikedByCurrentUser(true);
                            if (!hadReaction) {
                                r.setLikesCount(r.getLikesCount() + 1);
                            }
                        } else {
                            r.setLikedByCurrentUser(false);
                            r.setUserReactionType(null);
                            if (hadReaction) {
                                r.setLikesCount(Math.max(0, r.getLikesCount() - 1));
                            }
                        }
                        break;
                    }
                }
            }
        }
        try {
            FirebaseHelper.getInstance().getRealtimeDb().getReference("study_reply_reactions")
                    .child(String.valueOf(replyId))
                    .child(String.valueOf(userId))
                    .setValue(reactionType);

            FirebaseHelper.getInstance().getRealtimeDb().getReference("study_reply_likes")
                    .child(String.valueOf(replyId))
                    .child(String.valueOf(userId))
                    .setValue(reactionType != null && !reactionType.trim().isEmpty() && !"UNLIKE".equalsIgnoreCase(reactionType) ? true : null);

            StudyReply targetReply = null;
            if (list != null) {
                for (StudyReply r : list) {
                    if (r.getId() == replyId) {
                        targetReply = r;
                        break;
                    }
                }
            }
            if (targetReply != null) {
                FirebaseHelper.getInstance().getRealtimeDb().getReference("study_help_replies").child(String.valueOf(questionId)).child(String.valueOf(replyId))
                        .child("likesCount").setValue(targetReply.getLikesCount());
            }

            if (onSuccess != null) onSuccess.run();
        } catch (Exception e) {
            if (onSuccess != null) onSuccess.run();
        }
    }

    public boolean toggleLikeReply(int questionId, int replyId, int currentUserId, Runnable onSuccess) {
        List<StudyReply> list = replyCache.get(questionId);
        boolean nowLiked = false;
        if (list != null) {
            synchronized (list) {
                for (StudyReply r : list) {
                    if (r.getId() == replyId) {
                        boolean wasLiked = r.isLikedByCurrentUser();
                        nowLiked = !wasLiked;
                        r.setLikedByCurrentUser(nowLiked);
                        r.setLikesCount(Math.max(0, r.getLikesCount() + (nowLiked ? 1 : -1)));
                        break;
                    }
                }
            }
        }

        try {
            StudyReply targetReply = null;
            if (list != null) {
                for (StudyReply r : list) {
                    if (r.getId() == replyId) {
                        targetReply = r;
                        break;
                    }
                }
            }
            if (targetReply != null) {
                DatabaseReference ref = FirebaseHelper.getInstance().getRealtimeDb().getReference("study_help_replies").child(String.valueOf(questionId)).child(String.valueOf(replyId));
                ref.child("likesCount").setValue(targetReply.getLikesCount());
            }

            if (currentUserId != -1) {
                FirebaseHelper.getInstance().getRealtimeDb().getReference("study_reply_likes").child(String.valueOf(replyId)).child(String.valueOf(currentUserId))
                        .setValue(nowLiked ? true : null)
                        .addOnSuccessListener(aVoid -> {
                            if (onSuccess != null) onSuccess.run();
                        })
                        .addOnFailureListener(e -> {
                            if (onSuccess != null) onSuccess.run();
                        });
            } else {
                if (onSuccess != null) onSuccess.run();
            }
        } catch (Exception e) {
            if (onSuccess != null) onSuccess.run();
        }
        return nowLiked;
    }

    public static void clearCaches() {
        questionCache.clear();
        replyCache.clear();
    }
}
