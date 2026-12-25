package td.teladoum.baobab.ui.learning;

import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.pdf.PdfRenderer;
import android.net.ConnectivityManager;
import android.net.NetworkCapabilities;
import android.net.Uri;
import android.os.Bundle;
import android.os.ParcelFileDescriptor;
import android.util.DisplayMetrics;
import android.util.Log;
import android.util.LruCache;
import android.view.LayoutInflater;
import android.view.Menu;
import android.view.MenuItem;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.ImageView;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.Toolbar;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsControllerCompat;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.firebase.storage.FirebaseStorage;
import com.google.firebase.storage.StorageReference;

import java.io.BufferedInputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.UUID;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import es.dmoral.toasty.Toasty;
import td.teladoum.baobab.R;
import td.teladoum.baobab.data.repository.ReadingHistoryRepository;
import td.teladoum.baobab.utils.PdfBookmarkManager;
import td.teladoum.baobab.utils.SessionManager;

/**
 * Activité de lecture PDF robuste avec gestion réseau, erreurs, et cache local par ID de livre (ou URL).
 */
public class PdfViewerActivity extends AppCompatActivity {

    private static final String TAG = "PdfViewerActivity";

    private PdfRenderer pdfRenderer;
    private ParcelFileDescriptor parcelFileDescriptor;
    private RecyclerView rvPdfPages;
    private TextView tvPageInfo, tvError;
    private ProgressBar progressBar;
    private PdfPageAdapter pageAdapter;
    private Toolbar toolbarPdf;
    private boolean isFullscreen = false;
    private Menu menu;
    private String currentPath;
    private Uri pdfUri;
    private String livreId;
    private ReadingHistoryRepository historyRepository;
    private SessionManager sessionManager;
    private PdfBookmarkManager bookmarkManager;
    private Button btnContinueReading;

    private final Object rendererLock = new Object();
    private final ExecutorService pdfExecutor = Executors.newFixedThreadPool(2);
    private final LruCache<Integer, Bitmap> pageCache = new LruCache<>(20 * 1024 * 1024) {
        @Override
        protected int sizeOf(Integer key, Bitmap value) {
            return value != null ? value.getByteCount() : 0;
        }
    };

    private class PdfPageAdapter extends RecyclerView.Adapter<PdfPageAdapter.PageViewHolder> {
        @NonNull
        @Override
        public PageViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            View view = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_pdf_page, parent, false);
            return new PageViewHolder(view);
        }

        @Override
        public void onBindViewHolder(@NonNull PageViewHolder holder, int position) {
            synchronized (rendererLock) {
                if (pdfRenderer == null) {
                    return;
                }
            }

            Bitmap cached = pageCache.get(position);
            if (cached != null && !cached.isRecycled()) {
                holder.imgPdfPage.setImageBitmap(cached);
                return;
            }

            holder.imgPdfPage.setImageDrawable(null);

            final int adapterPosition = position;
            pdfExecutor.execute(() -> {
                try {
                    Bitmap bitmap;
                    synchronized (rendererLock) {
                        if (pdfRenderer == null || adapterPosition >= pdfRenderer.getPageCount()) {
                            return;
                        }
                        try (PdfRenderer.Page page = pdfRenderer.openPage(adapterPosition)) {
                            DisplayMetrics dm = holder.itemView.getResources().getDisplayMetrics();
                            int targetWidth = dm.widthPixels;
                            float ratio = (float) targetWidth / page.getWidth();
                            int targetHeight = (int) (page.getHeight() * ratio);

                            bitmap = Bitmap.createBitmap(targetWidth, targetHeight, Bitmap.Config.RGB_565);
                            page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY);
                        }
                    }

                    pageCache.put(adapterPosition, bitmap);
                    holder.itemView.post(() -> {
                        if (holder.getBindingAdapterPosition() == adapterPosition && holder.getBindingAdapterPosition() != RecyclerView.NO_POSITION) {
                            holder.imgPdfPage.setImageBitmap(bitmap);
                        }
                    });
                } catch (Exception e) {
                    Log.e(TAG, "Erreur rendu PDF", e);
                }
            });
        }

        @Override
        public void onViewRecycled(@NonNull PageViewHolder holder) {
            holder.imgPdfPage.setImageDrawable(null);
            super.onViewRecycled(holder);
        }

        @Override
        public int getItemCount() {
            synchronized (rendererLock) {
                return pdfRenderer != null ? pdfRenderer.getPageCount() : 0;
            }
        }

        class PageViewHolder extends RecyclerView.ViewHolder {
            ImageView imgPdfPage;
            PageViewHolder(@NonNull View itemView) {
                super(itemView);
                imgPdfPage = itemView.findViewById(R.id.imgPdfPage);
            }
        }
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_pdf_viewer);

        td.teladoum.baobab.utils.WindowUtils.setupEdgeToEdge(this);

        WindowInsetsControllerCompat controller = WindowCompat.getInsetsController(getWindow(), getWindow().getDecorView());
        if (controller != null) {
            controller.setAppearanceLightStatusBars(true);
            controller.setAppearanceLightNavigationBars(true);
        }

        toolbarPdf = findViewById(R.id.toolbarPdf);
        setSupportActionBar(toolbarPdf);
        if (getSupportActionBar() != null) {
            getSupportActionBar().setDisplayHomeAsUpEnabled(true);
            getSupportActionBar().setTitle(R.string.title_pdf_reader);
        }

        rvPdfPages = findViewById(R.id.rvPdfPages);
        tvPageInfo = findViewById(R.id.tvPageInfo);
        tvError = findViewById(R.id.tvError);
        progressBar = findViewById(R.id.progressBar);
        btnContinueReading = findViewById(R.id.btnContinueReading);
        rvPdfPages.setLayoutManager(new LinearLayoutManager(this));

        historyRepository = new ReadingHistoryRepository(this);
        sessionManager = new SessionManager(this);
        bookmarkManager = new PdfBookmarkManager(this);

        livreId = getIntent().getStringExtra("livre_id");

        if (livreId == null || livreId.trim().isEmpty()) {
            livreId = "unknown_book";
        }

        String pdfUrlOrPath = getIntent().getStringExtra("pdf_path");
        if (pdfUrlOrPath == null || pdfUrlOrPath.isEmpty()) {
            pdfUrlOrPath = getIntent().getStringExtra("pdf_url");
        }
        String title = getIntent().getStringExtra("pdf_title");
        if (title == null || title.isEmpty()) {
            title = getIntent().getStringExtra("titre");
        }
        if (title != null && !title.isEmpty() && getSupportActionBar() != null) {
            getSupportActionBar().setTitle(title);
        }

        openRenderer(pdfUrlOrPath);
    }

    private boolean isNetworkAvailable() {
        ConnectivityManager cm = (ConnectivityManager) getSystemService(Context.CONNECTIVITY_SERVICE);
        if (cm == null) return false;
        NetworkCapabilities capabilities = cm.getNetworkCapabilities(cm.getActiveNetwork());
        return capabilities != null && capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET);
    }

    private void showError(String message) {
        if (progressBar != null) progressBar.setVisibility(View.GONE);
        if (tvError != null) {
            tvError.setVisibility(View.VISIBLE);
            tvError.setText(message);
        }
        Toasty.error(this, message, Toasty.LENGTH_LONG).show();
    }

    private String getFirebaseErrorMessage(Exception e) {
        String msg = e != null ? e.getMessage() : "";
        if (msg == null) return "Erreur inconnue";
        msg = msg.toLowerCase();
        if (msg.contains("object does not exist")) {
            return "Le document n'existe plus";
        }
        if (msg.contains("permission")) {
            return "Accès refusé";
        }
        if (msg.contains("timeout")) {
            return "Délai d'attente dépassé";
        }
        if (msg.contains("network")) {
            return "Problème réseau";
        }
        return "Impossible de télécharger le document";
    }

    private File getPdfCacheFile(String livreId) {
        File cacheDir = new File(getCacheDir(), "pdf_cache");
        if (!cacheDir.exists()) {
            boolean ignored = cacheDir.mkdirs();
        }
        String safeKey = java.util.UUID.nameUUIDFromBytes(
                String.valueOf(livreId).getBytes(java.nio.charset.StandardCharsets.UTF_8)).toString();
        return new File(cacheDir, safeKey + ".pdf");
    }

    private boolean isPdfCached(String livreId) {
        File file = getPdfCacheFile(livreId);
        return file.exists() && file.length() > 0;
    }

    private void savePdfToCache(String livreId, byte[] pdfBytes) {
        try {
            File file = getPdfCacheFile(livreId);
            try (FileOutputStream fos = new FileOutputStream(file)) {
                fos.write(pdfBytes);
            }
        } catch (Exception e) {
            Log.e(TAG, "Erreur sauvegarde cache PDF", e);
        }
    }

    private void openRenderer(String path) {
        currentPath = path;
        if (path == null || path.trim().isEmpty()) {
            showError("Document indisponible");
            return;
        }

        livreId = getIntent().getStringExtra("livre_id");
        if (livreId == null || livreId.trim().isEmpty()) {
            String cacheKey = UUID.nameUUIDFromBytes(path.getBytes()).toString();
            livreId = cacheKey;
        }

        File cachedFile = getPdfCacheFile(livreId);

        if (path.startsWith("content://")) {
            pdfUri = Uri.parse(path);
            try {
                getContentResolver().takePersistableUriPermission(pdfUri, Intent.FLAG_GRANT_READ_URI_PERMISSION);
            } catch (Exception e) {
                Log.e(TAG, "Erreur permission URI", e);
            }

            try {
                File tempFile = File.createTempFile("temp_book", ".pdf", getCacheDir());
                try (InputStream rawInputStream = getContentResolver().openInputStream(pdfUri);
                     BufferedInputStream inputStream = new BufferedInputStream(rawInputStream);
                     FileOutputStream outputStream = new FileOutputStream(tempFile)) {
                    byte[] buffer = new byte[8192];
                    int read;
                    while ((read = inputStream.read(buffer)) != -1) {
                        outputStream.write(buffer, 0, read);
                    }
                }
                loadPdfFile(tempFile);
            } catch (Exception se) {
                openWithExternalApp(pdfUri);
                finish();
            }
        } else if (new File(path).exists()) {
            File file = new File(path);
            pdfUri = Uri.fromFile(file);
            loadPdfFile(file);
        } else if (isPdfCached(livreId) && !isNetworkAvailable()) {
            Toast.makeText(this, R.string.pdf_offline_cache_toast, Toast.LENGTH_SHORT).show();
            loadPdfFile(cachedFile);
        } else if (isPdfCached(livreId) && (path.startsWith("http://") || path.startsWith("https://") || path.startsWith("gs://") || path.contains("firebasestorage.googleapis.com"))) {
            // Utiliser le cache par ID de livre si disponible
            loadPdfFile(cachedFile);
        } else if (path.startsWith("http://") || path.startsWith("https://") || path.startsWith("gs://") || path.contains("firebasestorage.googleapis.com")) {
            if (!isNetworkAvailable()) {
                if (isPdfCached(livreId)) {
                    Toast.makeText(this, R.string.pdf_offline_cache_toast, Toast.LENGTH_SHORT).show();
                    loadPdfFile(cachedFile);
                } else {
                    showError("Aucune connexion Internet");
                }
                return;
            }

            if (progressBar != null) progressBar.setVisibility(View.VISIBLE);

            if (path.startsWith("gs://") || path.contains("firebasestorage.googleapis.com")) {
                try {
                    StorageReference ref = FirebaseStorage.getInstance().getReferenceFromUrl(path);
                    ref.getFile(cachedFile)
                            .addOnSuccessListener(task -> {
                                if (progressBar != null) {
                                    progressBar.setVisibility(View.GONE);
                                }
                                loadPdfFile(cachedFile);
                            })
                            .addOnFailureListener(e -> {
                                if (cachedFile.exists()) {
                                    loadPdfFile(cachedFile);
                                } else {
                                    showError(getFirebaseErrorMessage(e));
                                }
                            });
                } catch (Exception e) {
                    downloadViaHttpUrl(path, cachedFile, livreId);
                }
            } else {
                downloadViaHttpUrl(path, cachedFile, livreId);
            }
        } else {
            showError("Format de document invalide");
        }
    }

    private void downloadViaHttpUrl(String urlStr, File cachedFile, String livreId) {
        new Thread(() -> {
            try {
                URL url = new URL(urlStr);
                HttpURLConnection conn = (HttpURLConnection) url.openConnection();
                conn.setConnectTimeout(15000);
                conn.setReadTimeout(15000);
                conn.connect();

                int responseCode = conn.getResponseCode();
                if (responseCode != HttpURLConnection.HTTP_OK) {
                    runOnUiThread(() -> {
                        if (isPdfCached(livreId)) {
                            loadPdfFile(getPdfCacheFile(livreId));
                        } else {
                            showError("Erreur serveur : " + responseCode);
                        }
                    });
                    return;
                }

                byte[] buffer = new byte[8192];
                java.io.ByteArrayOutputStream byteArrayOutputStream = new java.io.ByteArrayOutputStream();
                try (InputStream inputStream = conn.getInputStream()) {
                    int read;
                    while ((read = inputStream.read(buffer)) != -1) {
                        byteArrayOutputStream.write(buffer, 0, read);
                    }
                }
                byte[] bytes = byteArrayOutputStream.toByteArray();

                savePdfToCache(livreId, bytes);

                runOnUiThread(() -> {
                    if (progressBar != null) progressBar.setVisibility(View.GONE);
                    loadPdfFile(cachedFile);
                });
            } catch (Exception e) {
                runOnUiThread(() -> {
                    if (isPdfCached(livreId)) {
                        if (progressBar != null) progressBar.setVisibility(View.GONE);
                        loadPdfFile(getPdfCacheFile(livreId));
                    } else {
                        showError("Impossible de télécharger le document");
                    }
                });
            }
        }).start();
    }

    private void loadPdfFile(File file) {
        try {
            if (progressBar != null) progressBar.setVisibility(View.GONE);
            if (file == null || !file.exists()) {
                showError("Fichier introuvable");
                return;
            }
            synchronized (rendererLock) {
                if (pdfRenderer != null) {
                    pdfRenderer.close();
                }
                if (parcelFileDescriptor != null) {
                    parcelFileDescriptor.close();
                }
                parcelFileDescriptor = ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY);
                pdfRenderer = new PdfRenderer(parcelFileDescriptor);
            }
            pageCache.evictAll();
            pageAdapter = new PdfPageAdapter();
            rvPdfPages.setAdapter(pageAdapter);
            pdfUri = Uri.fromFile(file);

            rvPdfPages.post(
                    this::setupContinueReadingButton
            );

            if (tvPageInfo != null) {
                synchronized (rendererLock) {
                    tvPageInfo.setText(getString(R.string.total_pages_format, pdfRenderer.getPageCount()));
                }
            }
        } catch (Exception e) {
            Log.e(TAG, "Erreur ouverture PDF", e);
            showError("Impossible d'ouvrir le PDF");
        }
    }

    private void setupContinueReadingButton() {

        if (historyRepository == null || btnContinueReading == null || sessionManager == null) return;

        int savedPage =
                historyRepository.getLastPage(
                        livreId,
                        sessionManager.getUserId()
                );

        if (savedPage <= 0) {

            btnContinueReading.setVisibility(View.GONE);
            return;
        }

        btnContinueReading.setVisibility(View.VISIBLE);

        btnContinueReading.setText(
                "📖 Continuer page "
                        + (savedPage + 1)
        );

        btnContinueReading.setOnClickListener(v -> {

            rvPdfPages.scrollToPosition(savedPage);

            btnContinueReading.setVisibility(View.GONE);

            Toasty.success(
                    this,
                    "Lecture reprise à la page "
                            + (savedPage + 1),
                    Toasty.LENGTH_SHORT
            ).show();

        });
    }

    @Override
    protected void onPause() {
        super.onPause();
        if (rvPdfPages != null && historyRepository != null && sessionManager != null && livreId != null) {
            LinearLayoutManager layoutManager = (LinearLayoutManager) rvPdfPages.getLayoutManager();
            if (layoutManager != null) {
                int firstVisiblePosition = layoutManager.findFirstVisibleItemPosition();
                if (firstVisiblePosition != RecyclerView.NO_POSITION) {
                    historyRepository.saveHistory(livreId, sessionManager.getUserId(), firstVisiblePosition);
                }
            }
        }
    }

    private void openWithExternalApp(Uri uri) {
        try {
            Intent intent = new Intent(Intent.ACTION_VIEW);
            intent.setDataAndType(uri, "application/pdf");
            intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_GRANT_WRITE_URI_PERMISSION);
            intent.setClipData(android.content.ClipData.newRawUri("PDF", uri));
            try {
                grantUriPermission(getPackageName(), uri, Intent.FLAG_GRANT_READ_URI_PERMISSION);
            } catch (Exception e) {
                Log.e(TAG, "Erreur grant URI permission", e);
            }
            startActivity(Intent.createChooser(intent, getString(R.string.chooser_open_pdf_with)));
        } catch (Exception e) {
            Log.e(TAG, "Erreur ouverture app externe", e);
            Toasty.error(this, R.string.toast_no_external_pdf_app, Toasty.LENGTH_SHORT).show();
        }
    }

    @Override
    public boolean onCreateOptionsMenu(Menu menu) {
        this.menu = menu;
        getMenuInflater().inflate(R.menu.pdf_viewer_menu, menu);
        updateFullscreenMenuIcon();
        return true;
    }

    @Override
    public boolean onOptionsItemSelected(@NonNull MenuItem item) {
        if (item.getItemId() == android.R.id.home) {
            finish();
            return true;
        } else if (item.getItemId() == R.id.action_bookmark) {
            if (rvPdfPages != null && sessionManager != null && livreId != null) {
                LinearLayoutManager layoutManager = (LinearLayoutManager) rvPdfPages.getLayoutManager();
                if (layoutManager != null) {
                    int currentPos = layoutManager.findFirstVisibleItemPosition();
                    if (currentPos != RecyclerView.NO_POSITION) {
                        bookmarkManager.toggleBookmark(livreId, sessionManager.getUserId(), currentPos);
                        boolean isBookmarked = bookmarkManager.isPageBookmarked(livreId, sessionManager.getUserId(), currentPos);
                        if (isBookmarked) {
                            Toasty.success(this, "Signet ajouté à la page " + (currentPos + 1), Toast.LENGTH_SHORT).show();
                        } else {
                            Toasty.info(this, "Signet retiré de la page " + (currentPos + 1), Toast.LENGTH_SHORT).show();
                        }
                    }
                }
            }
            return true;
        } else if (item.getItemId() == R.id.action_open_external) {
            if (pdfUri != null) {
                openWithExternalApp(pdfUri);
            } else if (currentPath != null) {
                Uri uri = currentPath.startsWith("content://") || currentPath.startsWith("file://") || currentPath.startsWith("http")
                        ? Uri.parse(currentPath)
                        : Uri.fromFile(new File(currentPath));
                openWithExternalApp(uri);
            } else {
                Toasty.error(this, R.string.toast_invalid_pdf_document, Toasty.LENGTH_SHORT).show();
            }
            return true;
        } else if (item.getItemId() == R.id.action_fullscreen) {
            toggleFullscreen();
            return true;
        }
        return super.onOptionsItemSelected(item);
    }

    private void toggleFullscreen() {
        isFullscreen = !isFullscreen;
        WindowInsetsControllerCompat controller = WindowCompat.getInsetsController(getWindow(), getWindow().getDecorView());

        if (isFullscreen) {
            if (getSupportActionBar() != null) {
                getSupportActionBar().hide();
            }
            if (toolbarPdf != null) {
                toolbarPdf.setVisibility(View.GONE);
            }
            if (controller != null) {
                controller.hide(androidx.core.view.WindowInsetsCompat.Type.systemBars());
                controller.setSystemBarsBehavior(WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE);
            }
        } else {
            if (getSupportActionBar() != null) {
                getSupportActionBar().show();
            }
            if (toolbarPdf != null) {
                toolbarPdf.setVisibility(View.VISIBLE);
            }
            if (controller != null) {
                controller.show(androidx.core.view.WindowInsetsCompat.Type.systemBars());
            }
        }
        updateFullscreenMenuIcon();
    }

    private void updateFullscreenMenuIcon() {
        if (menu == null) return;
        MenuItem item = menu.findItem(R.id.action_fullscreen);
        if (item != null) {
            item.setTitle(isFullscreen ? R.string.menu_exit_fullscreen : R.string.menu_fullscreen);
        }
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        pageCache.evictAll();
        if (pdfExecutor != null) {
            pdfExecutor.shutdown();
        }
        try {
            synchronized (rendererLock) {
                if (pdfRenderer != null) {
                    pdfRenderer.close();
                    pdfRenderer = null;
                }
                if (parcelFileDescriptor != null) {
                    parcelFileDescriptor.close();
                    parcelFileDescriptor = null;
                }
            }
        } catch (Exception e) {
            Log.e(TAG, "Erreur fermeture PDF", e);
        }
    }
}
