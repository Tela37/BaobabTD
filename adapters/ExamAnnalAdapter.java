package td.teladoum.baobab.adapters;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import java.util.List;

import td.teladoum.baobab.R;
import td.teladoum.baobab.models.ExamAnnal;

/**
 * Adaptateur pour afficher la liste des annales d'examens et concours.
 */
public class ExamAnnalAdapter extends RecyclerView.Adapter<ExamAnnalAdapter.ExamAnnalViewHolder> {

    private final List<ExamAnnal> annalList;
    private final OnExamClickListener listener;

    public interface OnExamClickListener {
        void onTakeExamClick(ExamAnnal annal);
        void onViewPdfClick(ExamAnnal annal);
        void onViewCorrectionClick(ExamAnnal annal);
        void onCreateQuizClick(ExamAnnal annal);
    }

    public ExamAnnalAdapter(List<ExamAnnal> annalList, OnExamClickListener listener) {
        this.annalList = annalList;
        this.listener = listener;
    }

    public void updateData(List<ExamAnnal> newList) {
        if (newList != null) {
            annalList.clear();
            annalList.addAll(newList);
            notifyDataSetChanged();
        }
    }

    @NonNull
    @Override
    public ExamAnnalViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_exam_annal, parent, false);
        return new ExamAnnalViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull ExamAnnalViewHolder holder, int position) {
        ExamAnnal annal = annalList.get(position);
        if (annal == null) return;

        holder.tvTitle.setText(annal.getTitle());
        holder.tvCategory.setText(annal.getCategory() + " • " + annal.getYear());
        holder.tvSubjectLevel.setText(annal.getSubject() + " (" + annal.getLevel() + ") • Durée : " + annal.getDuration());

        holder.btnTakeExam.setOnClickListener(v -> {
            if (listener != null) listener.onTakeExamClick(annal);
        });

        holder.btnViewPdf.setOnClickListener(v -> {
            if (listener != null) listener.onViewPdfClick(annal);
        });

        holder.btnViewCorrection.setOnClickListener(v -> {
            if (listener != null) listener.onViewCorrectionClick(annal);
        });

        holder.btnCreateQuiz.setOnClickListener(v -> {
            if (listener != null) listener.onCreateQuizClick(annal);
        });
    }

    @Override
    public int getItemCount() {
        return annalList.size();
    }

    static class ExamAnnalViewHolder extends RecyclerView.ViewHolder {
        TextView tvTitle, tvCategory, tvSubjectLevel;
        Button btnTakeExam, btnViewPdf, btnViewCorrection, btnCreateQuiz;

        public ExamAnnalViewHolder(@NonNull View itemView) {
            super(itemView);
            tvTitle = itemView.findViewById(R.id.tvExamTitle);
            tvCategory = itemView.findViewById(R.id.tvExamCategoryYear);
            tvSubjectLevel = itemView.findViewById(R.id.tvExamSubjectLevel);
            btnTakeExam = itemView.findViewById(R.id.btnTakeExam);
            btnViewPdf = itemView.findViewById(R.id.btnViewPdf);
            btnViewCorrection = itemView.findViewById(R.id.btnViewCorrection);
            btnCreateQuiz = itemView.findViewById(R.id.btnCreateQuiz);
        }
    }
}
