package td.teladoum.baobab.adapters;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.List;
import java.util.Locale;

import td.teladoum.baobab.R;
import td.teladoum.baobab.models.LearningHistoryItem;

/**
 * Adaptateur pour afficher l'historique d'activité de l'étudiant.
 */
public class LearningHistoryAdapter extends RecyclerView.Adapter<LearningHistoryAdapter.HistoryViewHolder> {

    private final List<LearningHistoryItem> historyList;

    public LearningHistoryAdapter(List<LearningHistoryItem> historyList) {
        this.historyList = historyList;
    }

    public void updateData(List<LearningHistoryItem> newList) {
        if (newList != null) {
            historyList.clear();
            historyList.addAll(newList);
            notifyDataSetChanged();
        }
    }

    @NonNull
    @Override
    public HistoryViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_learning_history, parent, false);
        return new HistoryViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull HistoryViewHolder holder, int position) {
        LearningHistoryItem item = historyList.get(position);
        if (item == null) return;

        holder.tvAction.setText(item.getAction());
        holder.tvTitle.setText(item.getTitle());

        String formattedDate = new SimpleDateFormat("dd/MM/yyyy à HH:mm", Locale.getDefault()).format(new Date(item.getTimestamp()));
        holder.tvDate.setText(formattedDate);
    }

    @Override
    public int getItemCount() {
        return historyList.size();
    }

    static class HistoryViewHolder extends RecyclerView.ViewHolder {
        TextView tvAction, tvTitle, tvDate;
        ImageView imgIcon;

        public HistoryViewHolder(@NonNull View itemView) {
            super(itemView);
            tvAction = itemView.findViewById(R.id.tvHistoryAction);
            tvTitle = itemView.findViewById(R.id.tvHistoryTitle);
            tvDate = itemView.findViewById(R.id.tvHistoryDate);
            imgIcon = itemView.findViewById(R.id.imgHistoryIcon);
        }
    }
}
