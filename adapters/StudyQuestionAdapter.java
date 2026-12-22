package td.teladoum.baobab.adapters;

import android.graphics.Color;
import android.net.Uri;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.DiffUtil;
import androidx.recyclerview.widget.ListAdapter;
import androidx.recyclerview.widget.RecyclerView;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

import td.teladoum.baobab.R;
import td.teladoum.baobab.models.StudyQuestion;
import td.teladoum.baobab.repositories.StudyHelpRepository;
import td.teladoum.baobab.utils.DateUtils;
import td.teladoum.baobab.utils.ImageUtils;
import td.teladoum.baobab.utils.SessionManager;
import td.teladoum.baobab.utils.ToastUtils;

public class StudyQuestionAdapter extends ListAdapter<StudyQuestion, StudyQuestionAdapter.ViewHolder> {

    private final StudyHelpRepository repository;
    private final OnQuestionClickListener listener;

    public interface OnQuestionClickListener {
        void onQuestionClick(StudyQuestion question);
    }

    public static final DiffUtil.ItemCallback<StudyQuestion> DIFF_CALLBACK = new DiffUtil.ItemCallback<StudyQuestion>() {
        @Override
        public boolean areItemsTheSame(@NonNull StudyQuestion oldItem, @NonNull StudyQuestion newItem) {
            return oldItem.getId() == newItem.getId();
        }

        @Override
        public boolean areContentsTheSame(@NonNull StudyQuestion oldItem, @NonNull StudyQuestion newItem) {
            return Objects.equals(oldItem.getTitle(), newItem.getTitle())
                    && Objects.equals(oldItem.getContent(), newItem.getContent())
                    && Objects.equals(oldItem.getCategory(), newItem.getCategory())
                    && Objects.equals(oldItem.getImagePath(), newItem.getImagePath())
                    && Objects.equals(oldItem.getAuthorName(), newItem.getAuthorName())
                    && Objects.equals(oldItem.getCreatedAt(), newItem.getCreatedAt())
                    && oldItem.getLikesCount() == newItem.getLikesCount()
                    && oldItem.getRepliesCount() == newItem.getRepliesCount()
                    && oldItem.isLikedByCurrentUser() == newItem.isLikedByCurrentUser();
        }

        @Override
        public Object getChangePayload(@NonNull StudyQuestion oldItem, @NonNull StudyQuestion newItem) {
            Bundle bundle = new Bundle();
            if (oldItem.getLikesCount() != newItem.getLikesCount()) {
                bundle.putInt("likes", newItem.getLikesCount());
            }
            if (oldItem.getRepliesCount() != newItem.getRepliesCount()) {
                bundle.putInt("replies", newItem.getRepliesCount());
            }
            if (oldItem.isLikedByCurrentUser() != newItem.isLikedByCurrentUser()) {
                bundle.putBoolean("liked", newItem.isLikedByCurrentUser());
            }
            return bundle.size() == 0 ? null : bundle;
        }
    };

    public StudyQuestionAdapter(StudyHelpRepository repository, OnQuestionClickListener listener) {
        super(DIFF_CALLBACK);
        this.repository = repository;
        this.listener = listener;
    }

    public StudyQuestionAdapter(List<StudyQuestion> initialList, OnQuestionClickListener listener) {
        super(DIFF_CALLBACK);
        this.repository = null;
        this.listener = listener;
        submitList(initialList != null ? new ArrayList<>(initialList) : null);
    }

    public StudyQuestionAdapter(List<StudyQuestion> initialList, StudyHelpRepository repository, OnQuestionClickListener listener) {
        super(DIFF_CALLBACK);
        this.repository = repository;
        this.listener = listener;
        submitList(initialList != null ? new ArrayList<>(initialList) : null);
    }

    public void updateData(List<StudyQuestion> newList) {
        submitList(newList != null ? new ArrayList<>(newList) : null);
    }

    @Override
    public void onBindViewHolder(@NonNull ViewHolder holder, int position, @NonNull List<Object> payloads) {
        if (payloads.isEmpty()) {
            onBindViewHolder(holder, position);
            return;
        }

        Object payload = payloads.get(0);
        if (!(payload instanceof Bundle)) {
            onBindViewHolder(holder, position);
            return;
        }

        Bundle bundle = (Bundle) payload;
        StudyQuestion q = getItem(position);

        if (bundle.containsKey("likesCount") || bundle.containsKey("likes")) {
            holder.btnLikeQuestion.setText(
                    holder.itemView.getContext()
                            .getString(
                                    R.string.adapter_study_likes_count_format,
                                    q.getLikesCount()
                            ));
            if (holder.sQuestionNewJaime != null) {
                holder.sQuestionNewJaime.setText(String.valueOf(q.getLikesCount()));
                holder.sQuestionNewJaime.setVisibility(q.getLikesCount() > 0 ? View.VISIBLE : View.GONE);
            }
        }

        if (bundle.containsKey("repliesCount") || bundle.containsKey("replies")) {
            holder.tvRepliesCount.setText(
                    holder.itemView.getContext()
                            .getString(
                                    R.string.adapter_study_replies_count_format,
                                    q.getRepliesCount()
                            ));
            if (holder.sQuestionNewComment != null) {
                holder.sQuestionNewComment.setText(String.valueOf(q.getRepliesCount()));
                holder.sQuestionNewComment.setVisibility(q.getRepliesCount() > 0 ? View.VISIBLE : View.GONE);
            }
        }

        if (bundle.containsKey("liked")) {
            boolean liked = q.isLikedByCurrentUser();
            holder.btnLikeQuestion.setTextColor(liked ? Color.RED : androidx.core.content.ContextCompat.getColor(holder.itemView.getContext(), R.color.grey_777777));
        }
    }

    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_study_question, parent, false);
        return new ViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
        StudyQuestion q = getItem(position);

        holder.tvAuthorName.setText(q.getAuthorName() != null ? q.getAuthorName() : holder.itemView.getContext().getString(R.string.adapter_study_default_student));
        holder.tvQuestionTime.setText(DateUtils.formatRelativeDate(q.getCreatedAt(), holder.itemView.getContext()));
        holder.tvQuestionCategory.setText(q.getCategory() != null ? q.getCategory() : holder.itemView.getContext().getString(R.string.adapter_book_default_level));
        holder.tvQuestionTitle.setText(q.getTitle());
        PostAdapter.setupClickableSpans(holder.tvQuestionContent, q.getContent(), holder.itemView.getContext());

        boolean isVideo = isVideoPath(q.getImagePath());
        boolean isPdf = isPdfPath(q.getImagePath());

        if (q.getImagePath() != null && !q.getImagePath().trim().isEmpty()) {
            if (isVideo) {
                holder.imgQuestionImage.setVisibility(View.GONE);
                if (holder.layoutQuestionPdf != null) holder.layoutQuestionPdf.setVisibility(View.GONE);
                if (holder.layoutQuestionVideo != null) {
                    holder.layoutQuestionVideo.setVisibility(View.VISIBLE);
                    ImageUtils.loadVideoThumbnail(holder.itemView.getContext(), q.getImagePath(), holder.imgQuestionVideoThumbnail);
                    View.OnClickListener videoClick = v -> {
                        android.content.Intent intent = new android.content.Intent(v.getContext(), td.teladoum.baobab.activities.VideoPlayerActivity.class);
                        intent.putExtra("video_url", q.getImagePath());
                        intent.putExtra("video_title", q.getTitle());
                        v.getContext().startActivity(intent);
                    };
                    holder.layoutQuestionVideo.setOnClickListener(videoClick);
                    if (holder.ibPlayQuestionVideo != null) holder.ibPlayQuestionVideo.setOnClickListener(videoClick);
                }
            } else if (isPdf) {
                holder.imgQuestionImage.setVisibility(View.GONE);
                if (holder.layoutQuestionVideo != null) holder.layoutQuestionVideo.setVisibility(View.GONE);
                if (holder.layoutQuestionPdf != null) {
                    holder.layoutQuestionPdf.setVisibility(View.VISIBLE);
                    if (holder.tvPdfFileName != null) {
                        String path = q.getImagePath();
                        String displayName = holder.itemView.getContext().getString(R.string.adapter_study_pdf_attached);
                        if (path != null) {
                            try {
                                Uri uri = Uri.parse(path);
                                String lastSegment = uri.getLastPathSegment();
                                if (lastSegment != null && !lastSegment.isEmpty()) {
                                    displayName = Uri.decode(lastSegment);
                                    int underscoreIdx = displayName.indexOf('_');
                                    if (underscoreIdx != -1 && underscoreIdx < 15) {
                                        boolean allDigits = true;
                                        for (int i = 0; i < underscoreIdx; i++) {
                                            if (!Character.isDigit(displayName.charAt(i))) {
                                                allDigits = false;
                                                break;
                                            }
                                        }
                                        if (allDigits) {
                                            displayName = displayName.substring(underscoreIdx + 1);
                                        }
                                    }
                                }
                            } catch (Exception ignored) {}
                        }
                        holder.tvPdfFileName.setText(displayName);
                    }
                    View.OnClickListener pdfClick = v -> {
                        android.content.Intent intent = new android.content.Intent(v.getContext(), td.teladoum.baobab.ui.learning.PdfViewerActivity.class);
                        intent.putExtra("pdf_path", q.getImagePath());
                        intent.putExtra("pdf_title", q.getTitle());
                        intent.addFlags(android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION);
                        v.getContext().startActivity(intent);
                    };
                    holder.layoutQuestionPdf.setOnClickListener(pdfClick);
                    if (holder.btnOpenPdfPreview != null) holder.btnOpenPdfPreview.setOnClickListener(pdfClick);
                }
            } else {
                if (holder.layoutQuestionVideo != null) holder.layoutQuestionVideo.setVisibility(View.GONE);
                if (holder.layoutQuestionPdf != null) holder.layoutQuestionPdf.setVisibility(View.GONE);
                holder.imgQuestionImage.setVisibility(View.VISIBLE);
                ImageUtils.loadFullImage(holder.itemView.getContext(), q.getImagePath(), holder.imgQuestionImage);
            }
        } else {
            holder.imgQuestionImage.setVisibility(View.GONE);
            if (holder.layoutQuestionVideo != null) holder.layoutQuestionVideo.setVisibility(View.GONE);
            if (holder.layoutQuestionPdf != null) holder.layoutQuestionPdf.setVisibility(View.GONE);
        }

        ImageUtils.loadProfileImage(holder.itemView.getContext(), q.getAuthorProfileImage(), holder.imgAuthorAvatar);

        holder.tvRepliesCount.setText(holder.itemView.getContext().getString(R.string.adapter_study_replies_count_format, q.getRepliesCount()));
        holder.btnLikeQuestion.setText(holder.itemView.getContext().getString(R.string.adapter_study_likes_count_format, q.getLikesCount()));
        holder.btnLikeQuestion.setTextColor(q.isLikedByCurrentUser() ? Color.RED : androidx.core.content.ContextCompat.getColor(holder.itemView.getContext(), R.color.grey_777777));

        if (holder.sQuestionNewJaime != null) {
            holder.sQuestionNewJaime.setText(String.valueOf(q.getLikesCount()));
            holder.sQuestionNewJaime.setVisibility(q.getLikesCount() > 0 ? View.VISIBLE : View.GONE);
        }
        if (holder.sQuestionNewComment != null) {
            holder.sQuestionNewComment.setText(String.valueOf(q.getRepliesCount()));
            holder.sQuestionNewComment.setVisibility(q.getRepliesCount() > 0 ? View.VISIBLE : View.GONE);
        }
        if (holder.sQuestionNewShare != null) {
            holder.sQuestionNewShare.setVisibility(View.GONE);
        }

        holder.btnLikeQuestion.setOnClickListener(v -> {
            SessionManager sm = new SessionManager(v.getContext());
            repository.toggleLikeQuestion(q.getId(), sm.getUserId(), () -> {
                holder.btnLikeQuestion.setText(v.getContext().getString(R.string.adapter_study_likes_count_format, q.getLikesCount()));
                holder.btnLikeQuestion.setTextColor(q.isLikedByCurrentUser() ? Color.RED :
                        androidx.core.content.ContextCompat.getColor(v.getContext(), R.color.grey_777777));
            });
        });

        holder.btnShareQuestion.setOnClickListener(v -> {
            android.content.Intent shareIntent = new android.content.Intent(android.content.Intent.ACTION_SEND);
            shareIntent.setType("text/plain");
            shareIntent.putExtra(android.content.Intent.EXTRA_SUBJECT, q.getTitle());
            shareIntent.putExtra(android.content.Intent.EXTRA_TEXT, q.getTitle() + "\n\n" + q.getContent() + (q.getImagePath() != null ? "\n\n" + v.getContext().getString(R.string.adapter_study_attachment_prefix, q.getImagePath()) : ""));
            v.getContext().startActivity(android.content.Intent.createChooser(shareIntent, v.getContext().getString(R.string.adapter_study_share_subject)));
        });

        holder.btnReportQuestion.setOnClickListener(v -> {
            new androidx.appcompat.app.AlertDialog.Builder(v.getContext())
                    .setTitle(v.getContext().getString(R.string.adapter_study_dialog_report_title))
                    .setMessage(v.getContext().getString(R.string.adapter_study_dialog_report_msg))
                    .setPositiveButton(v.getContext().getString(R.string.adapter_btn_report), (dialog, which) -> {
                        repository.reportQuestion(q.getId(), () -> {
                            List<StudyQuestion> currentList = new ArrayList<>(getCurrentList());
                            currentList.remove(q);
                            submitList(currentList);
                            ToastUtils.showSuccess(v.getContext(), v.getContext().getString(R.string.adapter_study_toast_reported));
                        });
                    })
                    .setNegativeButton(v.getContext().getString(R.string.cancel), null)
                    .show();
        });

        holder.itemView.setOnClickListener(v -> {
            if (listener != null) {
                listener.onQuestionClick(q);
            }
        });
    }

    private boolean isVideoPath(String path) {
        if (path == null) return false;
        String lower = path.toLowerCase();
        return lower.endsWith(".mp4") || lower.endsWith(".mov") || lower.endsWith(".avi") ||
                lower.contains("youtube.com") || lower.contains("youtu.be");
    }

    private boolean isPdfPath(String path) {
        if (path == null) return false;
        String lower = path.toLowerCase();
        return lower.endsWith(".pdf") || lower.contains("pdf");
    }

    public static class ViewHolder extends RecyclerView.ViewHolder {
        ImageView imgAuthorAvatar, imgQuestionImage, imgQuestionVideoThumbnail, ibPlayQuestionVideo;
        View layoutQuestionVideo, layoutQuestionPdf;
        TextView tvAuthorName, tvQuestionTime, tvQuestionCategory, tvQuestionTitle, tvQuestionContent, tvPdfFileName;
        TextView btnLikeQuestion;
        TextView sQuestionNewJaime, sQuestionNewComment, sQuestionNewShare;
        com.google.android.material.button.MaterialButton tvRepliesCount, btnShareQuestion, btnReportQuestion;
        android.widget.Button btnOpenPdfPreview;

        public ViewHolder(@NonNull View itemView) {
            super(itemView);
            imgAuthorAvatar = itemView.findViewById(R.id.imgAuthorAvatar);
            imgQuestionImage = itemView.findViewById(R.id.imgQuestionImage);
            layoutQuestionVideo = itemView.findViewById(R.id.layoutQuestionVideo);
            imgQuestionVideoThumbnail = itemView.findViewById(R.id.imgQuestionVideoThumbnail);
            ibPlayQuestionVideo = itemView.findViewById(R.id.ibPlayQuestionVideo);
            layoutQuestionPdf = itemView.findViewById(R.id.layoutQuestionPdf);
            tvPdfFileName = itemView.findViewById(R.id.tvPdfFileName);
            btnOpenPdfPreview = itemView.findViewById(R.id.btnOpenPdfPreview);
            tvAuthorName = itemView.findViewById(R.id.tvAuthorName);
            tvQuestionTime = itemView.findViewById(R.id.tvQuestionTime);
            tvQuestionCategory = itemView.findViewById(R.id.tvQuestionCategory);
            tvQuestionTitle = itemView.findViewById(R.id.tvQuestionTitle);
            tvQuestionContent = itemView.findViewById(R.id.tvQuestionContent);
            tvRepliesCount = itemView.findViewById(R.id.tvRepliesCount);
            btnLikeQuestion = itemView.findViewById(R.id.btnLikeQuestion);
            btnShareQuestion = itemView.findViewById(R.id.btnShareQuestion);
            btnReportQuestion = itemView.findViewById(R.id.btnReportQuestion);
            sQuestionNewJaime = itemView.findViewById(R.id.s_question_new_jaime);
            sQuestionNewComment = itemView.findViewById(R.id.s_question_new_comment);
            sQuestionNewShare = itemView.findViewById(R.id.s_question_new_share);
        }
    }
}
