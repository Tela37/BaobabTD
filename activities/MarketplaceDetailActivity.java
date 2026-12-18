package td.teladoum.baobab.activities;

import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.view.MenuItem;
import android.view.View;
import android.widget.Button;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.Toolbar;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsControllerCompat;

import com.bumptech.glide.Glide;

import es.dmoral.toasty.Toasty;
import td.teladoum.baobab.R;

/**
 * 📚 [GUIDE PÉDAGOGIQUE - MarketplaceDetailActivity]
 * Affiche les détails complets d'une annonce Marketplace et gère l'interaction avec le vendeur :
 * - Affichage de la photo principale et de la galerie de miniatures (si plusieurs photos).
 * - Appel téléphonique direct, WhatsApp, et Chat In-App.
 * - Notation et signalement d'annonces.
 */
public class MarketplaceDetailActivity extends AppCompatActivity {

    private String sellerPhone;
    private int sellerId;
    private String sellerName;

    /**
     * Point d'entrée de la vue détaillée d'une annonce Marketplace : affichage des informations,
     * photos et actions de contact (Appel, WhatsApp, Chat).
     */
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        //   androidx.activity.EdgeToEdge.enable(this);
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_marketplace_detail);

        // 2. Ajuster les paddings pour ne pas recouvrir le contenu sous les barres système
        td.teladoum.baobab.utils.WindowUtils.setupEdgeToEdge(this);

        WindowInsetsControllerCompat controller = WindowCompat.getInsetsController(getWindow(), getWindow().getDecorView());
        if (controller != null) {
            // true = icônes sombres (pour fond clair), false = icônes blanches (pour fond sombre)
            controller.setAppearanceLightStatusBars(true);
            controller.setAppearanceLightNavigationBars(true);
        }

        Toolbar toolbar = findViewById(R.id.toolbarMarketplaceDetail);
        setSupportActionBar(toolbar);
        if (getSupportActionBar() != null) {
            getSupportActionBar().setDisplayHomeAsUpEnabled(true);
            getSupportActionBar().setDisplayShowHomeEnabled(true);
        }

        Intent intent = getIntent();
        int itemId = intent.getIntExtra("item_id", -1);
        int initialViews = intent.getIntExtra("views_count", 0);
        String title = intent.getStringExtra("title");
        String description = intent.getStringExtra("description");
        double price = intent.getDoubleExtra("price", 0);
        String category = intent.getStringExtra("category");
        String city = intent.getStringExtra("city");
        sellerName = intent.getStringExtra("seller_name");
        sellerPhone = intent.getStringExtra("seller_phone");
        sellerId = intent.getIntExtra("seller_id", -1);
        String imagePath = intent.getStringExtra("image_path");

        td.teladoum.baobab.repositories.MarketplaceRepository repository = new td.teladoum.baobab.repositories.MarketplaceRepository(this);
        td.teladoum.baobab.utils.SessionManager sessionManager = new td.teladoum.baobab.utils.SessionManager(this);

        if (itemId != -1) {
            repository.incrementViews(itemId);
        }

        ImageView imgPhoto = findViewById(R.id.imgDetailPhoto);
        TextView tvCategoryBadge = findViewById(R.id.tvDetailCategoryBadge);
        TextView tvCityBadge = findViewById(R.id.tvDetailCityBadge);
        TextView tvPrice = findViewById(R.id.tvDetailPrice);
        TextView tvTitle = findViewById(R.id.tvDetailTitle);
        TextView tvSeller = findViewById(R.id.tvDetailSeller);
        TextView tvViews = findViewById(R.id.tvDetailViews);
        TextView tvDescription = findViewById(R.id.tvDetailDescription);

        if (tvTitle != null) tvTitle.setText(title != null ? title : getString(R.string.marketplace_default_title));
        if (tvCategoryBadge != null) tvCategoryBadge.setText(category != null ? category : getString(R.string.marketplace_default_category));
        if (tvCityBadge != null) tvCityBadge.setText(city != null ? city : getString(R.string.marketplace_default_city));
        if (tvPrice != null) {
            if (price <= 0) {
                tvPrice.setText(R.string.price_on_quote_free);
            } else {
                long priceLong = (long) price;
                tvPrice.setText(String.format(java.util.Locale.FRANCE, "%,d FCFA", priceLong).replace(',', ' '));
            }
        }
        if (tvSeller != null) tvSeller.setText(getString(R.string.seller_contact_format, sellerName != null ? sellerName : getString(R.string.marketplace_default_seller)));
        if (tvViews != null) tvViews.setText(getString(R.string.views_count_format, initialViews + 1));
        if (tvDescription != null) tvDescription.setText(description != null && !description.trim().isEmpty() ? description : getString(R.string.marketplace_no_description));

        if (imgPhoto != null) {
            java.util.List<String> imageList = new java.util.ArrayList<>();
            if (imagePath != null && !imagePath.trim().isEmpty()) {
                td.teladoum.baobab.models.MarketplaceItem tempItem = new td.teladoum.baobab.models.MarketplaceItem();
                tempItem.setImagePath(imagePath);
                imageList = tempItem.getImageList();
            }

            android.widget.HorizontalScrollView scrollThumbnails = findViewById(R.id.scrollDetailThumbnails);
            android.widget.LinearLayout layoutThumbnails = findViewById(R.id.layoutDetailThumbnails);

            if (!imageList.isEmpty()) {
                loadPhotoIntoView(this, imageList.get(0), imgPhoto);
                if (imageList.size() > 1 && scrollThumbnails != null && layoutThumbnails != null) {
                    scrollThumbnails.setVisibility(View.VISIBLE);
                    layoutThumbnails.removeAllViews();
                    for (String path : imageList) {
                        ImageView thumb = new ImageView(this);
                        int sizePx = (int) (70 * getResources().getDisplayMetrics().density);
                        int marginPx = (int) (6 * getResources().getDisplayMetrics().density);
                        android.widget.LinearLayout.LayoutParams lp = new android.widget.LinearLayout.LayoutParams(sizePx, sizePx);
                        lp.setMarginEnd(marginPx);
                        thumb.setLayoutParams(lp);
                        thumb.setScaleType(ImageView.ScaleType.CENTER_CROP);
                        loadPhotoIntoView(this, path, thumb);
                        thumb.setOnClickListener(v -> loadPhotoIntoView(this, path, imgPhoto));
                        layoutThumbnails.addView(thumb);
                    }
                } else if (scrollThumbnails != null) {
                    scrollThumbnails.setVisibility(View.GONE);
                }
            } else {
                imgPhoto.setImageResource(R.drawable.ic_launcher_background);
            }
        }

        Button btnCall = findViewById(R.id.btnCallSeller);
        if (btnCall != null) {
            btnCall.setOnClickListener(v -> callSeller());
        }

        Button btnWhatsapp = findViewById(R.id.btnWhatsappSeller);
        if (btnWhatsapp != null) {
            btnWhatsapp.setOnClickListener(v -> openWhatsapp());
        }

        Button btnChat = findViewById(R.id.btnChatSeller);
        if (btnChat != null) {
            btnChat.setOnClickListener(v -> openInAppChat());
        }

        Button btnDelete = findViewById(R.id.btnDeleteListing);
        if (btnDelete != null) {
            if (sellerId == sessionManager.getUserId() && sellerId > 0) {
                btnDelete.setVisibility(View.VISIBLE);
                btnDelete.setText("⚙️");
                btnDelete.setOnClickListener(v -> {
                    String[] ownerOptions = new String[]{
                            "✏️ Modifier l'annonce",
                            "📦 Marquer comme Vendu",
                            "🟢 Marquer comme Actif",
                            "🗑️ Supprimer l'annonce"
                    };
                    new androidx.appcompat.app.AlertDialog.Builder(this)
                            .setTitle("Gérer mon annonce")
                            .setItems(ownerOptions, (d, which) -> {
                                if (which == 0) {
                                    Intent editIntent = new Intent(this, PublishMarketplaceActivity.class);
                                    editIntent.putExtra("edit_item_id", itemId);
                                    editIntent.putExtra("title", title);
                                    editIntent.putExtra("description", description);
                                    editIntent.putExtra("price", price);
                                    editIntent.putExtra("category", category);
                                    editIntent.putExtra("city", city);
                                    editIntent.putExtra("seller_phone", sellerPhone);
                                    editIntent.putExtra("image_path", imagePath);
                                    startActivity(editIntent);
                                    finish();
                                } else if (which == 1) {
                                    repository.updateItemStatus(itemId, td.teladoum.baobab.models.MarketplaceItem.STATUS_SOLD, () -> {
                                        Toasty.success(this, "Annonce marquée comme vendue", Toast.LENGTH_SHORT).show();
                                        finish();
                                    }, () -> Toasty.error(this, "Erreur lors de la mise à jour", Toast.LENGTH_SHORT).show());
                                } else if (which == 2) {
                                    repository.updateItemStatus(itemId, td.teladoum.baobab.models.MarketplaceItem.STATUS_ACTIVE, () -> {
                                        Toasty.success(this, "Annonce réactivée", Toast.LENGTH_SHORT).show();
                                        finish();
                                    }, () -> Toasty.error(this, "Erreur lors de la mise à jour", Toast.LENGTH_SHORT).show());
                                } else if (which == 3) {
                                    new androidx.appcompat.app.AlertDialog.Builder(this)
                                            .setTitle(R.string.dialog_title_delete_listing)
                                            .setMessage(R.string.dialog_msg_delete_listing)
                                            .setPositiveButton(R.string.delete, (dialog, w) -> {
                                                repository.deleteItem(itemId);
                                                Toasty.success(this, getString(R.string.marketplace_toast_item_deleted), Toast.LENGTH_SHORT).show();
                                                finish();
                                            })
                                            .setNegativeButton(R.string.cancel, null)
                                            .show();
                                }
                            })
                            .show();
                });
            } else {
                btnDelete.setVisibility(View.GONE);
            }
        }
    }

    /**
     * Lance l'appel téléphonique direct vers le numéro du vendeur.
     */
    /**
     * Lance un appel téléphonique direct au vendeur de l'annonce.
     */
    private void callSeller() {
        if (sellerPhone == null || sellerPhone.trim().isEmpty()) {
            Toasty.warning(this, getString(R.string.marketplace_toast_no_phone), Toasty.LENGTH_SHORT).show();
            return;
        }
        try {
            Intent intent = new Intent(Intent.ACTION_DIAL, Uri.parse("tel:" + sellerPhone.replaceAll("[^0-9+]", "")));
            startActivity(intent);
        } catch (Exception e) {
            Toasty.error(this, getString(R.string.marketplace_toast_call_error), Toasty.LENGTH_SHORT).show();
        }
    }

    /**
     * Ouvre l'application WhatsApp avec un message pré-rempli pour contacter le vendeur.
     */
    /**
     * Ouvre WhatsApp pour contacter directement le vendeur de l'annonce.
     */
    private void openWhatsapp() {
        if (sellerPhone == null || sellerPhone.trim().isEmpty()) {
            Toasty.warning(this, getString(R.string.marketplace_toast_no_whatsapp), Toasty.LENGTH_SHORT).show();
            return;
        }
        try {
            String digits = sellerPhone.replaceAll("[^0-9]", "");
            String msg = getString(R.string.marketplace_whatsapp_message_format, sellerName != null ? sellerName : "");
            Intent intent = new Intent(Intent.ACTION_VIEW, Uri.parse("https://api.whatsapp.com/send?phone=" + digits + "&text=" + Uri.encode(msg)));
            startActivity(intent);
        } catch (Exception e) {
            Toasty.error(this, getString(R.string.marketplace_toast_whatsapp_error), Toasty.LENGTH_SHORT).show();
        }
    }

    /**
     * Ouvre l'écran de discussion interne (In-App Chat) avec le vendeur.
     */
    /**
     * Ouvre une discussion in-app avec le vendeur de l'annonce.
     */
    private void openInAppChat() {
        if (sellerId <= 0) {
            Toasty.warning(this, getString(R.string.marketplace_toast_seller_not_found), Toasty.LENGTH_SHORT).show();
            return;
        }
        Intent intent = new Intent(this, ChatActivity.class);
        intent.putExtra("receiver_id", sellerId);
        intent.putExtra("receiver_name", sellerName != null ? sellerName : getString(R.string.marketplace_default_seller));
        startActivity(intent);
    }

    @Override
    public boolean onCreateOptionsMenu(android.view.Menu menu) {
        getMenuInflater().inflate(R.menu.menu_marketplace_detail, menu);
        return true;
    }

    @Override
    public boolean onOptionsItemSelected(@NonNull MenuItem item) {
        if (item.getItemId() == android.R.id.home) {
            finish();
            return true;
        } else if (item.getItemId() == R.id.action_rate_seller) {
            showRateSellerDialog();
            return true;
        } else if (item.getItemId() == R.id.action_report_item) {
            showReportDialog();
            return true;
        }
        return super.onOptionsItemSelected(item);
    }

    /**
     * Affiche une boîte de dialogue permettant à l'acheteur de noter le vendeur (de 1 à 5 étoiles).
     */
    /**
     * Affiche la boîte de dialogue pour noter le vendeur.
     */
    private void showRateSellerDialog() {
        String[] ratings = new String[]{"⭐⭐⭐⭐⭐ (5/5 - Excellent)", "⭐⭐⭐⭐ (4/5 - Très bien)", "⭐⭐⭐ (3/5 - Bien)", "⭐⭐ (2/5 - Moyen)", "⭐ (1/5 - Décevant)"};
        new androidx.appcompat.app.AlertDialog.Builder(this)
                .setTitle(R.string.dialog_title_rate_seller)
                .setItems(ratings, (dialog, which) -> {
                    Toasty.success(this, R.string.toast_rated, Toast.LENGTH_SHORT).show();
                })
                .show();
    }

    /**
     * Affiche une boîte de dialogue pour signaler une annonce inappropriée.
     */
    /**
     * Permet de signaler une annonce ou une publication suspecte.
     */
    private void showReportDialog() {
        new androidx.appcompat.app.AlertDialog.Builder(this)
                .setTitle(R.string.dialog_title_report_item)
                .setMessage(R.string.dialog_msg_report_publication)
                .setPositiveButton(R.string.yes, (dialog, which) -> {
                    Toasty.success(this, R.string.toast_reported, Toast.LENGTH_SHORT).show();
                })
                .setNegativeButton(R.string.cancel, null)
                .show();
    }

    /**
     * Charge une image dans une ImageView à l'aide de Glide (gère les fichiers locaux et les URLs distantes).
     */
    /**
     * Charge une image (depuis le stockage local ou URL) dans un ImageView avec Glide.
     */
    private void loadPhotoIntoView(android.content.Context context, String path, ImageView imageView) {
        if (path != null && !path.trim().isEmpty()) {
            String trimmed = path.trim();
            Object loadSource = trimmed;
            if (trimmed.startsWith("/")) {
                loadSource = new java.io.File(trimmed);
            }
            Glide.with(context)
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
