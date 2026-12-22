package td.teladoum.baobab.adapters;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.DiffUtil;
import androidx.recyclerview.widget.RecyclerView;

import com.bumptech.glide.Glide;

import java.io.File;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

import td.teladoum.baobab.R;
import td.teladoum.baobab.models.MarketplaceItem;

/**
 * Adaptateur RecyclerView multi-vue pour la Marketplace (Produits, Services, Emplois, Locations).
 */
public class MarketplaceAdapter extends RecyclerView.Adapter<RecyclerView.ViewHolder> {

    private static final int VIEW_TYPE_PRODUCT = 0;
    private static final int VIEW_TYPE_SERVICE = 1;
    private static final int VIEW_TYPE_JOB = 2;
    private static final int VIEW_TYPE_RENTAL = 3;

    private final List<MarketplaceItem> itemList;
    private final OnItemClickListener listener;

    public interface OnItemClickListener {
        void onItemClick(MarketplaceItem item);
    }

    public MarketplaceAdapter(List<MarketplaceItem> itemList, OnItemClickListener listener) {
        this.itemList = itemList;
        this.listener = listener;
    }

    public void updateItems(List<MarketplaceItem> newItems) {
        if (newItems == null) return;
        List<MarketplaceItem> oldList = new ArrayList<>(this.itemList);
        this.itemList.clear();
        this.itemList.addAll(newItems);

        DiffUtil.DiffResult diffResult = DiffUtil.calculateDiff(new DiffUtil.Callback() {
            @Override
            public int getOldListSize() {
                return oldList.size();
            }

            @Override
            public int getNewListSize() {
                return newItems.size();
            }

            @Override
            public boolean areItemsTheSame(int oldItemPosition, int newItemPosition) {
                return oldList.get(oldItemPosition).getId() == newItems.get(newItemPosition).getId();
            }

            @Override
            public boolean areContentsTheSame(int oldItemPosition, int newItemPosition) {
                MarketplaceItem o = oldList.get(oldItemPosition);
                MarketplaceItem n = newItems.get(newItemPosition);
                return o.getPrice() == n.getPrice()
                        && Objects.equals(o.getTitle(), n.getTitle())
                        && Objects.equals(o.getCity(), n.getCity())
                        && Objects.equals(o.getCategory(), n.getCategory())
                        && Objects.equals(o.getImagePath(), n.getImagePath());
            }
        });

        diffResult.dispatchUpdatesTo(this);
    }

    @Override
    public int getItemViewType(int position) {
        MarketplaceItem item = itemList.get(position);
        String category = item.getCategory() != null ? item.getCategory().toUpperCase() : "ACHAT";
        if (category.contains("SERV")) {
            return VIEW_TYPE_SERVICE;
        } else if (category.contains("EMPL") || category.contains("JOB")) {
            return VIEW_TYPE_JOB;
        } else if (category.contains("LOC") || category.contains("RENT")) {
            return VIEW_TYPE_RENTAL;
        } else {
            return VIEW_TYPE_PRODUCT;
        }
    }

    @NonNull
    @Override
    public RecyclerView.ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        LayoutInflater inflater = LayoutInflater.from(parent.getContext());
        if (viewType == VIEW_TYPE_SERVICE) {
            View view = inflater.inflate(R.layout.item_marketplace_service, parent, false);
            return new ServiceViewHolder(view);
        } else if (viewType == VIEW_TYPE_JOB) {
            View view = inflater.inflate(R.layout.item_marketplace_job, parent, false);
            return new JobViewHolder(view);
        } else if (viewType == VIEW_TYPE_RENTAL) {
            View view = inflater.inflate(R.layout.item_marketplace_rental, parent, false);
            return new RentalViewHolder(view);
        } else {
            View view = inflater.inflate(R.layout.item_marketplace_product, parent, false);
            return new ProductViewHolder(view);
        }
    }

    @Override
    public void onBindViewHolder(@NonNull RecyclerView.ViewHolder holder, int position) {
        MarketplaceItem item = itemList.get(position);
        if (holder instanceof ProductViewHolder) {
            ((ProductViewHolder) holder).bind(item, listener);
        } else if (holder instanceof ServiceViewHolder) {
            ((ServiceViewHolder) holder).bind(item, listener);
        } else if (holder instanceof JobViewHolder) {
            ((JobViewHolder) holder).bind(item, listener);
        } else if (holder instanceof RentalViewHolder) {
            ((RentalViewHolder) holder).bind(item, listener);
        }
    }

    @Override
    public int getItemCount() {
        return itemList != null ? itemList.size() : 0;
    }

    // --- ViewHolder pour Produits (Achat / Vente) ---
    public static class ProductViewHolder extends RecyclerView.ViewHolder {
        private final ImageView imgPhoto;
        private final TextView tvCategoryBadge;
        private final TextView tvCityBadge;
        private final TextView tvPrice;
        private final TextView tvTitle;
        private final TextView tvSellerInfo;

        public ProductViewHolder(@NonNull View itemView) {
            super(itemView);
            imgPhoto = itemView.findViewById(R.id.imgMarketplacePhoto);
            tvCategoryBadge = itemView.findViewById(R.id.tvCategoryBadge);
            tvCityBadge = itemView.findViewById(R.id.tvCityBadge);
            tvPrice = itemView.findViewById(R.id.tvMarketplacePrice);
            tvTitle = itemView.findViewById(R.id.tvMarketplaceTitle);
            tvSellerInfo = itemView.findViewById(R.id.tvSellerInfo);
        }

        public void bind(MarketplaceItem item, OnItemClickListener listener) {
            if (item == null) return;
            tvTitle.setText(item.getTitle());
            tvPrice.setText(item.getFormattedPrice());
            tvCategoryBadge.setText("📦 " + item.getCategory());
            tvCityBadge.setText(item.getCity());
            tvSellerInfo.setText(itemView.getContext().getString(R.string.adapter_marketplace_seller_format, item.getSellerName()));

            List<String> images = item.getImageList();
            String mainImage = !images.isEmpty() ? images.get(0) : item.getImagePath();
            loadImage(itemView, mainImage, imgPhoto);
            itemView.setOnClickListener(v -> { if (listener != null) listener.onItemClick(item); });
        }
    }

    // --- ViewHolder pour Services ---
    public static class ServiceViewHolder extends RecyclerView.ViewHolder {
        private final ImageView imgPhoto;
        private final TextView tvCategoryBadge;
        private final TextView tvCityBadge;
        private final TextView tvPrice;
        private final TextView tvTitle;
        private final TextView tvProvider;

        public ServiceViewHolder(@NonNull View itemView) {
            super(itemView);
            imgPhoto = itemView.findViewById(R.id.imgServicePhoto);
            tvCategoryBadge = itemView.findViewById(R.id.tvServiceCategoryBadge);
            tvCityBadge = itemView.findViewById(R.id.tvServiceCityBadge);
            tvPrice = itemView.findViewById(R.id.tvServicePrice);
            tvTitle = itemView.findViewById(R.id.tvServiceTitle);
            tvProvider = itemView.findViewById(R.id.tvServiceProvider);
        }

        public void bind(MarketplaceItem item, OnItemClickListener listener) {
            if (item == null) return;
            tvTitle.setText(item.getTitle());
            tvPrice.setText(item.getPrice() > 0 ? item.getFormattedPrice() + " / h ou devis" : "Tarif sur devis 🛠️");
            tvCategoryBadge.setText("🛠️ Service");
            tvCityBadge.setText(item.getCity());
            tvProvider.setText(itemView.getContext().getString(R.string.format_marketplace_provider, item.getSellerName()));

            List<String> images = item.getImageList();
            String mainImage = !images.isEmpty() ? images.get(0) : item.getImagePath();
            loadImage(itemView, mainImage, imgPhoto);
            itemView.setOnClickListener(v -> { if (listener != null) listener.onItemClick(item); });
        }
    }

    // --- ViewHolder pour Emplois / Stages ---
    public static class JobViewHolder extends RecyclerView.ViewHolder {
        private final ImageView imgPhoto;
        private final TextView tvCategoryBadge;
        private final TextView tvCityBadge;
        private final TextView tvSalary;
        private final TextView tvTitle;
        private final TextView tvCompany;

        public JobViewHolder(@NonNull View itemView) {
            super(itemView);
            imgPhoto = itemView.findViewById(R.id.imgJobPhoto);
            tvCategoryBadge = itemView.findViewById(R.id.tvJobCategoryBadge);
            tvCityBadge = itemView.findViewById(R.id.tvJobCityBadge);
            tvSalary = itemView.findViewById(R.id.tvJobSalary);
            tvTitle = itemView.findViewById(R.id.tvJobTitle);
            tvCompany = itemView.findViewById(R.id.tvJobCompany);
        }

        public void bind(MarketplaceItem item, OnItemClickListener listener) {
            if (item == null) return;
            tvTitle.setText(item.getTitle());
            tvSalary.setText(item.getPrice() > 0 ? item.getFormattedPrice() + " / mois" : "Salaire à discuter 💼");
            tvCategoryBadge.setText("💼 Emploi / Stage");
            tvCityBadge.setText(item.getCity());
            tvCompany.setText(itemView.getContext().getString(R.string.format_marketplace_recruiter, item.getSellerName()));

            List<String> images = item.getImageList();
            String mainImage = !images.isEmpty() ? images.get(0) : item.getImagePath();
            loadImage(itemView, mainImage, imgPhoto);
            itemView.setOnClickListener(v -> { if (listener != null) listener.onItemClick(item); });
        }
    }

    // --- ViewHolder pour Locations ---
    public static class RentalViewHolder extends RecyclerView.ViewHolder {
        private final ImageView imgPhoto;
        private final TextView tvCategoryBadge;
        private final TextView tvCityBadge;
        private final TextView tvPrice;
        private final TextView tvTitle;
        private final TextView tvOwner;

        public RentalViewHolder(@NonNull View itemView) {
            super(itemView);
            imgPhoto = itemView.findViewById(R.id.imgRentalPhoto);
            tvCategoryBadge = itemView.findViewById(R.id.tvRentalCategoryBadge);
            tvCityBadge = itemView.findViewById(R.id.tvRentalCityBadge);
            tvPrice = itemView.findViewById(R.id.tvRentalPrice);
            tvTitle = itemView.findViewById(R.id.tvRentalTitle);
            tvOwner = itemView.findViewById(R.id.tvRentalOwner);
        }

        public void bind(MarketplaceItem item, OnItemClickListener listener) {
            if (item == null) return;
            tvTitle.setText(item.getTitle());
            tvPrice.setText(item.getFormattedPrice() + " / mois");
            tvCategoryBadge.setText("🏠 Location");
            tvCityBadge.setText(item.getCity());
            tvOwner.setText(itemView.getContext().getString(R.string.format_marketplace_owner, item.getSellerName()));

            List<String> images = item.getImageList();
            String mainImage = !images.isEmpty() ? images.get(0) : item.getImagePath();
            loadImage(itemView, mainImage, imgPhoto);
            itemView.setOnClickListener(v -> { if (listener != null) listener.onItemClick(item); });
        }
    }

    private static void loadImage(View itemView, String imagePath, ImageView imageView) {
        if (imagePath != null && !imagePath.trim().isEmpty()) {
            String path = imagePath.trim();
            Object loadSource = path;
            if (path.startsWith("/")) {
                loadSource = new File(path);
            }
            Glide.with(itemView.getContext())
                    .load(loadSource)
                    .placeholder(R.drawable.ic_launcher_background)
                    .error(R.drawable.ic_launcher_background)
                    .centerCrop()
                    .into(imageView);
        } else {
            imageView.setImageResource(R.drawable.ic_launcher_background);
        }
    }
}
