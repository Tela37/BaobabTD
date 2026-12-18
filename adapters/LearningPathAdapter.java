package td.teladoum.baobab.adapters;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.ProgressBar;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import java.util.List;

import td.teladoum.baobab.R;
import td.teladoum.baobab.models.LearningPath;

/**
 * Adaptateur pour afficher la liste des parcours d'apprentissage.
 */
public class LearningPathAdapter extends RecyclerView.Adapter<LearningPathAdapter.PathViewHolder> {

    private final List<LearningPath> pathList;
    private final OnPathClickListener listener;

    public interface OnPathClickListener {
        void onPathClick(LearningPath path);
    }

    public LearningPathAdapter(List<LearningPath> pathList, OnPathClickListener listener) {
        this.pathList = pathList;
        this.listener = listener;
    }

    @NonNull
    @Override
    public PathViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_learning_path, parent, false);
        return new PathViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull PathViewHolder holder, int position) {
        LearningPath path = pathList.get(position);
        if (path == null) return;

        holder.tvTitle.setText(path.getTitle());
        holder.tvDescription.setText(path.getDescription());
        holder.tvProgress.setText(path.getProgressPercent() + "%");
        holder.progressBar.setProgress(path.getProgressPercent());
        holder.tvStats.setText(path.getCoursesCount() + " Cours • " + path.getExercisesCount() + " Exercices • " + path.getQuizzesCount() + " Quiz • " + path.getAnnalesCount() + " Annales");

        holder.btnOpen.setOnClickListener(v -> {
            if (listener != null) listener.onPathClick(path);
        });

        holder.itemView.setOnClickListener(v -> {
            if (listener != null) listener.onPathClick(path);
        });
    }

    @Override
    public int getItemCount() {
        return pathList.size();
    }

    static class PathViewHolder extends RecyclerView.ViewHolder {
        TextView tvTitle, tvDescription, tvProgress, tvStats;
        ProgressBar progressBar;
        Button btnOpen;

        public PathViewHolder(@NonNull View itemView) {
            super(itemView);
            tvTitle = itemView.findViewById(R.id.tvPathTitle);
            tvDescription = itemView.findViewById(R.id.tvPathDescription);
            tvProgress = itemView.findViewById(R.id.tvPathProgress);
            tvStats = itemView.findViewById(R.id.tvPathStats);
            progressBar = itemView.findViewById(R.id.progressBarPath);
            btnOpen = itemView.findViewById(R.id.btnOpenPath);
        }
    }
}
