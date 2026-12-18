package td.teladoum.baobab.activities;

import android.os.Bundle;
import android.view.MenuItem;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.Toolbar;
import androidx.recyclerview.widget.GridLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import java.util.ArrayList;
import java.util.List;

import dagger.hilt.android.AndroidEntryPoint;
import es.dmoral.toasty.Toasty;
import td.teladoum.baobab.R;
import td.teladoum.baobab.adapters.MarketplaceAdapter;
import td.teladoum.baobab.models.MarketplaceItem;
import td.teladoum.baobab.repositories.MarketplaceRepository;
import td.teladoum.baobab.utils.SessionManager;

/**
 * 📚 [GUIDE PÉDAGOGIQUE - MyMarketplaceActivity]
 * Cette activité affiche les annonces personnelles de l'utilisateur connecté sur la Marketplace.
 * Elle permet à l'auteur de gérer ses articles (changer le statut : Disponible, Réservé, Vendu, ou supprimer l'annonce).
 */
@AndroidEntryPoint
public class MyMarketplaceActivity extends AppCompatActivity {

    private MarketplaceRepository repository;
    private SessionManager sessionManager;
    private MarketplaceAdapter adapter;
    private final List<MarketplaceItem> myList = new ArrayList<>();

    /**
     * [CYCLE DE VIE - onCreate]
     * Initialise l'interface, la barre d'outils, le RecyclerView en grille (2 colonnes)
     * et configure le clic sur une annonce personnelle pour afficher les options de gestion.
     */
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_my_marketplace);

        td.teladoum.baobab.utils.WindowUtils.setupEdgeToEdge(this);

        Toolbar toolbar = findViewById(R.id.toolbarMyMarketplace);
        setSupportActionBar(toolbar);
        if (getSupportActionBar() != null) {
            getSupportActionBar().setDisplayHomeAsUpEnabled(true);
            getSupportActionBar().setDisplayShowHomeEnabled(true);
        }

        repository = new MarketplaceRepository(this);
        sessionManager = new SessionManager(this);

        RecyclerView rv = findViewById(R.id.rvMyMarketplace);
        rv.setLayoutManager(new GridLayoutManager(this, 2));

        // Configuration de l'adaptateur et du dialogue d'option au clic sur une annonce
        adapter = new MarketplaceAdapter(myList, item -> {
            String[] options = new String[]{"✏️ Modifier l'annonce", "🟢 Marquer comme Actif", "📦 Marquer comme Vendu", "🗑️ Supprimer"};
            new AlertDialog.Builder(this)
                    .setTitle(item.getTitle())
                    .setItems(options, (dialog, which) -> {
                        if (which == 0) {
                            android.content.Intent editIntent = new android.content.Intent(this, PublishMarketplaceActivity.class);
                            editIntent.putExtra("edit_item_id", item.getId());
                            editIntent.putExtra("title", item.getTitle());
                            editIntent.putExtra("description", item.getDescription());
                            editIntent.putExtra("price", item.getPrice());
                            editIntent.putExtra("category", item.getCategory());
                            editIntent.putExtra("city", item.getCity());
                            editIntent.putExtra("seller_phone", item.getSellerPhone());
                            editIntent.putExtra("image_path", item.getImagePath());
                            startActivity(editIntent);
                        } else if (which == 1) {
                            repository.updateItemStatus(item.getId(), MarketplaceItem.STATUS_ACTIVE, () -> {
                                Toasty.success(this, "Annonce active", Toast.LENGTH_SHORT).show();
                                loadMyItems();
                            }, () -> Toasty.error(this, "Erreur", Toast.LENGTH_SHORT).show());
                        } else if (which == 2) {
                            repository.updateItemStatus(item.getId(), MarketplaceItem.STATUS_SOLD, () -> {
                                Toasty.success(this, getString(R.string.status_sold_msg), Toast.LENGTH_SHORT).show();
                                loadMyItems();
                            }, () -> Toasty.error(this, "Erreur", Toast.LENGTH_SHORT).show());
                        } else if (which == 3) {
                            repository.deleteItem(item.getId());
                            Toasty.success(this, R.string.marketplace_toast_item_deleted, Toast.LENGTH_SHORT).show();
                            loadMyItems();
                        }
                    })
                    .show();
        });

        rv.setAdapter(adapter);
        loadMyItems();
    }

    /**
     * Charge toutes les annonces depuis le repository et filtre uniquement celles de l'utilisateur connecté.
     */
    private void loadMyItems() {
        int currentUserId = sessionManager.getUserId();
        List<MarketplaceItem> all = repository.getAllItems();
        myList.clear();
        for (MarketplaceItem item : all) {
            if (item.getUserId() == currentUserId) {
                myList.add(item);
            }
        }
        adapter.updateItems(myList);
    }

    /**
     * [GESTION DU CLIC SUR LA FLÈCHE DE RETOUR]
     * Permet de fermer l'activité lorsqu'on clique sur le bouton retour de la barre d'outils.
     */
    @Override
    public boolean onOptionsItemSelected(@NonNull MenuItem item) {
        if (item.getItemId() == android.R.id.home) {
            finish();
            return true;
        }
        return super.onOptionsItemSelected(item);
    }
}
