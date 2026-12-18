package td.teladoum.baobab.adapters;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.List;
import java.util.Locale;

import td.teladoum.baobab.R;
import td.teladoum.baobab.data.model.ArchivedBook;

public class ArchivedBookAdapter extends RecyclerView.Adapter<ArchivedBookAdapter.ViewHolder> {

    public interface Listener {
        void onRestore(ArchivedBook book);
        void onDeleteForever(ArchivedBook book);
    }

    private final List<ArchivedBook> items;
    private final Listener listener;

    public ArchivedBookAdapter(List<ArchivedBook> items, Listener listener) {
        this.items = items;
        this.listener = listener;
    }

    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View v = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_archived_book, parent, false);
        return new ViewHolder(v);
    }

    @Override
    public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
        ArchivedBook archive = items.get(position);

        if (archive.getLivre() != null) {
            holder.tvTitle.setText(archive.getLivre().getTitre());
        } else {
            holder.tvTitle.setText(holder.itemView.getContext().getString(R.string.placeholder_unknown_book));
        }

        String dateStr = "";
        if (archive.getDeletedAt() > 0) {
            SimpleDateFormat sdf = new SimpleDateFormat("dd/MM/yyyy à HH:mm", Locale.getDefault());
            dateStr = " - " + sdf.format(new Date(archive.getDeletedAt()));
        }

        String byName = (archive.getDeletedByName() != null && !archive.getDeletedByName().isEmpty())
                ? archive.getDeletedByName()
                : "Administrateur";

        holder.tvDeletedInfo.setText(holder.itemView.getContext().getString(R.string.format_deleted_by, byName) + dateStr);

        holder.btnRestore.setOnClickListener(v -> {
            if (listener != null) {
                listener.onRestore(archive);
            }
        });

        holder.btnDeleteForever.setOnClickListener(v -> {
            if (listener != null) {
                listener.onDeleteForever(archive);
            }
        });
    }

    @Override
    public int getItemCount() {
        return items.size();
    }

    static class ViewHolder extends RecyclerView.ViewHolder {
        TextView tvTitle;
        TextView tvDeletedInfo;
        Button btnRestore;
        Button btnDeleteForever;

        ViewHolder(View itemView) {
            super(itemView);
            tvTitle = itemView.findViewById(R.id.tvTitle);
            tvDeletedInfo = itemView.findViewById(R.id.tvDeletedInfo);
            btnRestore = itemView.findViewById(R.id.btnRestore);
            btnDeleteForever = itemView.findViewById(R.id.btnDeleteForever);
        }
    }
}
