package td.teladoum.baobab.utils;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.pdf.PdfRenderer;
import android.net.Uri;
import android.os.ParcelFileDescriptor;
import android.view.ScaleGestureDetector;
import android.widget.ImageView;

import com.bumptech.glide.Glide;
import com.bumptech.glide.load.engine.DiskCacheStrategy;

import java.io.BufferedInputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;

import td.teladoum.baobab.R;

/**
 * Utilitaire pour la gestion des images et des audios, propulsé par Glide pour le cache et le chargement distant/local.
 */
public class ImageUtils {

    // Chaque demande est associee a une generation pour ignorer les appels
    // postes devenus obsoletes lors du recyclage d'une ImageView.
    private static final java.util.Map<ImageView, Long> imageGenerations =
            java.util.Collections.synchronizedMap(new java.util.WeakHashMap<>());

    private static long nextImageGeneration(ImageView view) {
        synchronized (imageGenerations) {
            Long old = imageGenerations.get(view);
            long next = old == null ? 1L : old + 1L;
            imageGenerations.put(view, next);
            return next;
        }
    }

    private static boolean isLatestImageGeneration(ImageView view, long generation) {
        synchronized (imageGenerations) {
            Long current = imageGenerations.get(view);
            return current != null && current == generation;
        }
    }

    private static void runLatestImageRequest(ImageView view, Runnable action) {
        if (view == null) return;
        long generation = nextImageGeneration(view);
        Runnable guarded = () -> {
            if (isLatestImageGeneration(view, generation)) action.run();
        };
        if (android.os.Looper.myLooper() == android.os.Looper.getMainLooper()) {
            guarded.run();
        } else {
            view.post(guarded);
        }
    }

    // Doit etre executee uniquement sur le thread principal.
    private static void clearGlideOnMain(ImageView view) {
        try {
            Glide.with(view).clear(view);
        } catch (RuntimeException e) {
            android.util.Log.w("ImageUtils", "Annulation Glide impossible", e);
        }
        view.setImageDrawable(null);
    }

    /** Annule Glide et invalide les demandes differees precedentes. */
    public static void clearImage(ImageView imageView) {
        if (imageView == null) return;
        runLatestImageRequest(imageView, () -> clearGlideOnMain(imageView));
    }

    public static String getAudioDuration(String audioPath) {
        if (audioPath == null || audioPath.trim().isEmpty()) return "0:00";
        try (android.media.MediaMetadataRetriever retriever = new android.media.MediaMetadataRetriever()) {
            retriever.setDataSource(audioPath);
            String timeStr = retriever.extractMetadata(android.media.MediaMetadataRetriever.METADATA_KEY_DURATION);
            if (timeStr != null) {
                long timeMs = Long.parseLong(timeStr);
                long seconds = (timeMs / 1000) % 60;
                long minutes = (timeMs / (1000 * 60)) % 60;
                return String.format(java.util.Locale.getDefault(), "%d:%02d", minutes, seconds);
            }
        } catch (Exception e) {
            // ignore
        }
        return "0:00";
    }

    public static long getAudioDurationMs(String audioPath) {
        if (audioPath == null || audioPath.trim().isEmpty()) return 5000L;
        try (android.media.MediaMetadataRetriever retriever = new android.media.MediaMetadataRetriever()) {
            retriever.setDataSource(audioPath);
            String timeStr = retriever.extractMetadata(android.media.MediaMetadataRetriever.METADATA_KEY_DURATION);
            if (timeStr != null) {
                return Long.parseLong(timeStr);
            }
        } catch (Exception e) {
            // ignore
        }
        return 5000L;
    }

    public static String saveImageToInternalStorage(Context context, Uri imageUri) {
        if (context == null || imageUri == null) {
            return null;
        }

        try {
            File dir = new File(context.getFilesDir(), "profile_images");
            if (!dir.exists()) {
                dir.mkdirs();
            }

            String filename = "img_" + System.currentTimeMillis() + "_" + System.nanoTime() + ".jpg";
            File destinationFile = new File(dir, filename);

            InputStream rawInputStream = context.getContentResolver().openInputStream(imageUri);
            if (rawInputStream == null) {
                return null;
            }
            InputStream inputStream = new BufferedInputStream(rawInputStream);

            Bitmap bitmap = BitmapFactory.decodeStream(inputStream);
            inputStream.close();

            if (bitmap == null) {
                return null;
            }

            FileOutputStream outputStream = new FileOutputStream(destinationFile);
            bitmap.compress(Bitmap.CompressFormat.JPEG, 90, outputStream);
            outputStream.flush();
            outputStream.close();

            // Enregistrer une copie directement dans la racine publique des photos (Pictures/BaobabTD) sans forcer de toast d'erreur
            saveBitmapToDownloads(context, bitmap, false);

            return destinationFile.getAbsolutePath();

        } catch (Exception e) {
            e.printStackTrace();
            return null;
        }
    }

    public static String saveVideoToInternalStorage(Context context, Uri videoUri) {
        if (context == null || videoUri == null) {
            return null;
        }

        try {
            File dir = new File(context.getFilesDir(), "post_videos");
            if (!dir.exists()) {
                dir.mkdirs();
            }

            String filename = "video_" + System.currentTimeMillis() + "_" + System.nanoTime() + ".mp4";
            File destinationFile = new File(dir, filename);

            InputStream rawInputStream = context.getContentResolver().openInputStream(videoUri);
            if (rawInputStream == null) {
                return null;
            }
            InputStream inputStream = new BufferedInputStream(rawInputStream);

            FileOutputStream outputStream = new FileOutputStream(destinationFile);
            byte[] buffer = new byte[8192];
            int bytesRead;
            while ((bytesRead = inputStream.read(buffer)) != -1) {
                outputStream.write(buffer, 0, bytesRead);
            }

            inputStream.close();
            outputStream.flush();
            outputStream.close();

            return destinationFile.getAbsolutePath();

        } catch (Exception e) {
            e.printStackTrace();
            return null;
        }
    }

    public static String saveFileToInternalStorage(Context context, Uri fileUri, String prefix) {
        if (context == null || fileUri == null) {
            return null;
        }

        try {
            File dir = new File(context.getFilesDir(), "document_files");
            if (!dir.exists()) {
                dir.mkdirs();
            }

            String filename = (prefix != null ? prefix : "file") + "_" + System.currentTimeMillis() + "_" + System.nanoTime() + ".pdf";
            File destinationFile = new File(dir, filename);

            InputStream rawInputStream = context.getContentResolver().openInputStream(fileUri);
            if (rawInputStream == null) {
                return null;
            }
            InputStream inputStream = new BufferedInputStream(rawInputStream);

            FileOutputStream outputStream = new FileOutputStream(destinationFile);
            byte[] buffer = new byte[8192];
            int bytesRead;
            while ((bytesRead = inputStream.read(buffer)) != -1) {
                outputStream.write(buffer, 0, bytesRead);
            }

            inputStream.close();
            outputStream.flush();
            outputStream.close();

            return destinationFile.getAbsolutePath();

        } catch (Exception e) {
            e.printStackTrace();
            return null;
        }
    }

    public static boolean isBase64Image(String str) {
        if (str == null) return false;
        String trimmed = str.trim();
        return trimmed.startsWith("data:image/") || (trimmed.length() > 100 && !trimmed.startsWith("http") && !trimmed.startsWith("/"));
    }

    public static Bitmap decodeBase64ToBitmap(String base64Str) {
        try {
            if (base64Str == null) return null;
            String cleanBase64 = base64Str.trim();
            if (cleanBase64.contains(",")) {
                cleanBase64 = cleanBase64.substring(cleanBase64.indexOf(",") + 1);
            }
            byte[] decodedBytes = android.util.Base64.decode(cleanBase64, android.util.Base64.DEFAULT);
            return BitmapFactory.decodeByteArray(decodedBytes, 0, decodedBytes.length);
        } catch (Exception e) {
            e.printStackTrace();
            return null;
        }
    }

    public static String bitmapToBase64(Bitmap bitmap) {
        if (bitmap == null) return null;
        try {
            int maxDim = 800;
            int width = bitmap.getWidth();
            int height = bitmap.getHeight();
            if (width > maxDim || height > maxDim) {
                float ratio = Math.min((float) maxDim / width, (float) maxDim / height);
                width = Math.round(width * ratio);
                height = Math.round(height * ratio);
                bitmap = Bitmap.createScaledBitmap(bitmap, width, height, true);
            }

            java.io.ByteArrayOutputStream byteArrayOutputStream = new java.io.ByteArrayOutputStream();
            bitmap.compress(Bitmap.CompressFormat.JPEG, 75, byteArrayOutputStream);
            byte[] byteArray = byteArrayOutputStream.toByteArray();
            return "data:image/jpeg;base64," + android.util.Base64.encodeToString(byteArray, android.util.Base64.NO_WRAP);
        } catch (Exception e) {
            e.printStackTrace();
            return null;
        }
    }

    public static String uriToBase64(Context context, Uri uri) {
        if (context == null || uri == null) return null;
        try {
            InputStream rawInputStream = context.getContentResolver().openInputStream(uri);
            if (rawInputStream == null) return null;
            InputStream inputStream = new BufferedInputStream(rawInputStream);
            Bitmap bitmap = BitmapFactory.decodeStream(inputStream);
            inputStream.close();
            return bitmapToBase64(bitmap);
        } catch (Exception e) {
            e.printStackTrace();
            return null;
        }
    }

    public static String extractFirstImage(String imagePath) {
        if (imagePath == null || imagePath.trim().isEmpty()) return null;
        String trimmed = imagePath.trim();
        if (trimmed.contains("||")) {
            String[] parts = trimmed.split("\\|\\|");
            for (String p : parts) {
                if (p != null && !p.trim().isEmpty()) {
                    return p.trim();
                }
            }
        }
        return trimmed;
    }

    public static boolean isImagePathValid(Context context, String imagePath) {
        imagePath = extractFirstImage(imagePath);
        if (imagePath == null || imagePath.trim().isEmpty()) {
            return false;
        }

        String trimmed = imagePath.trim();

        if (isBase64Image(trimmed)) {
            return true;
        }

        if (trimmed.startsWith("http://") || trimmed.startsWith("https://")) {
            return true;
        }

        if (trimmed.startsWith("content://")) {
            if (context == null) return true;
            try {
                Uri uri = Uri.parse(trimmed);
                try (InputStream inputStream = context.getContentResolver().openInputStream(uri)) {
                    if (inputStream != null) {
                        return true;
                    }
                }
            } catch (Exception e1) {
                try {
                    Uri uri = Uri.parse(trimmed);
                    try (android.content.res.AssetFileDescriptor afd = context.getContentResolver().openAssetFileDescriptor(uri, "r")) {
                        return afd != null;
                    }
                } catch (Exception e2) {
                    return false;
                }
            }
            return false;
        }

        String filePath = trimmed;
        if (filePath.startsWith("file://")) {
            filePath = filePath.substring(7);
        }

        if (filePath.startsWith("/")) {
            File file = new File(filePath);
            return file.exists() && file.isFile() && file.length() > 0;
        }

        if (trimmed.startsWith("android.resource://")) {
            return true;
        }

        return false;
    }

    public static boolean isVideoPathValid(Context context, String videoPath) {
        if (videoPath == null || videoPath.trim().isEmpty()) {
            return false;
        }

        String trimmed = videoPath.trim();

        if (trimmed.startsWith("http://") || trimmed.startsWith("https://")) {
            return true;
        }

        if (trimmed.startsWith("content://")) {
            if (context == null) return true;
            try {
                Uri uri = Uri.parse(trimmed);
                try (InputStream inputStream = context.getContentResolver().openInputStream(uri)) {
                    if (inputStream != null) {
                        return true;
                    }
                }
            } catch (Exception e1) {
                try {
                    Uri uri = Uri.parse(trimmed);
                    try (android.content.res.AssetFileDescriptor afd = context.getContentResolver().openAssetFileDescriptor(uri, "r")) {
                        return afd != null;
                    }
                } catch (Exception e2) {
                    return false;
                }
            }
            return false;
        }

        String filePath = trimmed;
        if (filePath.startsWith("file://")) {
            filePath = filePath.substring(7);
        }

        if (filePath.startsWith("/")) {
            File file = new File(filePath);
            return file.exists() && file.isFile() && file.length() > 0;
        }

        return false;
    }

    public static void loadProfileImage(Context context, String imagePath, ImageView imageView) {
        if (imageView == null) return;
        final String requestedPath = imagePath;
        runLatestImageRequest(imageView, () -> {
            clearGlideOnMain(imageView);
            String path = extractFirstImage(requestedPath);
            Context targetContext = imageView.getContext();
            if (!isImagePathValid(targetContext, path)) {
                imageView.setImageResource(R.drawable.ic_profile);
                return;
            }
            if (isBase64Image(path)) {
                Bitmap bitmap = decodeBase64ToBitmap(path);
                if (bitmap != null) {
                    imageView.setImageBitmap(bitmap);
                } else {
                    imageView.setImageResource(R.drawable.ic_profile);
                }
                return;
            }
            try {
                Glide.with(imageView)
                        .load(path)
                        .placeholder(R.drawable.ic_profile)
                        .error(R.drawable.ic_profile)
                        .diskCacheStrategy(DiskCacheStrategy.ALL)
                        .into(imageView);
            } catch (RuntimeException e) {
                android.util.Log.e("ImageUtils", "Echec loadProfileImage", e);
                imageView.setImageResource(R.drawable.ic_profile);
            }
        });
    }

    public static void loadFullImage(Context context, String imagePath, ImageView imageView) {
        if (imageView == null) return;
        final String requestedPath = imagePath;
        runLatestImageRequest(imageView, () -> {
            clearGlideOnMain(imageView);
            String path = extractFirstImage(requestedPath);
            Context targetContext = imageView.getContext();
            if (!isImagePathValid(targetContext, path)) {
                imageView.setImageDrawable(null);
                return;
            }
            if (isBase64Image(path)) {
                Bitmap bitmap = decodeBase64ToBitmap(path);
                if (bitmap != null) {
                    imageView.setImageBitmap(bitmap);
                } else {
                    imageView.setImageDrawable(null);
                }
                return;
            }
            try {
                Glide.with(imageView)
                        .load(path)
                        .placeholder(android.R.color.transparent)
                        .error(android.R.color.transparent)
                        .diskCacheStrategy(DiskCacheStrategy.ALL)
                        .into(imageView);
            } catch (RuntimeException e) {
                android.util.Log.e("ImageUtils", "Echec loadFullImage", e);
                imageView.setImageDrawable(null);
            }
        });
    }

    public static void loadPostImage(Context context, String imagePath, ImageView imageView) {
        if (imageView == null) return;
        final String requestedPath = imagePath;
        runLatestImageRequest(imageView, () -> {
            clearGlideOnMain(imageView);
            String path = extractFirstImage(requestedPath);
            Context targetContext = imageView.getContext();
            if (!isImagePathValid(targetContext, path)) {
                imageView.setImageResource(R.drawable.baobab);
                return;
            }
            if (isBase64Image(path)) {
                Bitmap bitmap = decodeBase64ToBitmap(path);
                if (bitmap != null) {
                    imageView.setImageBitmap(bitmap);
                } else {
                    imageView.setImageResource(R.drawable.baobab);
                }
                return;
            }
            try {
                Glide.with(imageView)
                        .load(path)
                        .centerCrop()
                        .placeholder(R.drawable.baobab)
                        .error(R.drawable.baobab)
                        .diskCacheStrategy(DiskCacheStrategy.ALL)
                        .into(imageView);
            } catch (RuntimeException e) {
                android.util.Log.e("ImageUtils", "Echec loadPostImage", e);
                imageView.setImageResource(R.drawable.baobab);
            }
        });
    }

    public static void loadStoryImage(Context context, String imagePath, ImageView imageView) {
        if (imageView == null) return;
        final String requestedPath = imagePath;
        runLatestImageRequest(imageView, () -> {
            clearGlideOnMain(imageView);
            String path = extractFirstImage(requestedPath);
            Context targetContext = imageView.getContext();
            if (!isImagePathValid(targetContext, path)) {
                imageView.setImageResource(R.drawable.ic_profile);
                return;
            }
            if (isBase64Image(path)) {
                Bitmap bitmap = decodeBase64ToBitmap(path);
                if (bitmap != null) {
                    imageView.setImageBitmap(bitmap);
                } else {
                    imageView.setImageResource(R.drawable.ic_profile);
                }
                return;
            }
            try {
                Glide.with(imageView)
                        .load(path)
                        .centerCrop()
                        .placeholder(R.drawable.ic_profile)
                        .error(R.drawable.ic_profile)
                        .diskCacheStrategy(DiskCacheStrategy.ALL)
                        .into(imageView);
            } catch (RuntimeException e) {
                android.util.Log.e("ImageUtils", "Echec loadStoryImage", e);
                imageView.setImageResource(R.drawable.ic_profile);
            }
        });
    }

    public static void loadVideoThumbnail(Context context, String videoPath, ImageView imageView) {
        if (imageView == null || videoPath == null || videoPath.trim().isEmpty()) return;

        Context targetContext = context != null ? context : imageView.getContext();
        if (targetContext == null) return;

        try {
            String lower = videoPath.toLowerCase();
            if (lower.contains("youtube.com") || lower.contains("youtu.be")) {
                String videoId = "";
                if (lower.contains("youtu.be/")) {
                    videoId = videoPath.substring(videoPath.lastIndexOf("/") + 1);
                } else if (lower.contains("watch?v=")) {
                    int idx = videoPath.indexOf("watch?v=");
                    videoId = videoPath.substring(idx + 8);
                    int amp = videoId.indexOf("&");
                    if (amp != -1) videoId = videoId.substring(0, amp);
                }
                String thumbUrl = "https://img.youtube.com/vi/" + videoId + "/hqdefault.jpg";
                Glide.with(targetContext)
                        .load(thumbUrl)
                        .diskCacheStrategy(DiskCacheStrategy.ALL)
                        .centerCrop()
                        .into(imageView);
            } else {
                Glide.with(targetContext)
                        .asBitmap()
                        .load(videoPath)
                        .frame(1000000)
                        .diskCacheStrategy(DiskCacheStrategy.ALL)
                        .centerCrop()
                        .into(imageView);
            }
        } catch (Exception e) {
            imageView.setBackgroundColor(androidx.core.content.ContextCompat.getColor(targetContext, R.color.color_video_bg));
            imageView.setImageBitmap(null);
        }
    }

    /**
     * Active le zoom à deux doigts (Pinch-to-Zoom) sur un ImageView.
     */
    public static void enablePinchToZoom(ImageView imageView) {
        if (imageView == null) return;

        ScaleGestureDetector scaleGestureDetector = new ScaleGestureDetector(
                imageView.getContext(),
                new ScaleGestureDetector.SimpleOnScaleGestureListener() {
                    private float scaleFactor = 1.0f;

                    @Override
                    public boolean onScale(ScaleGestureDetector detector) {
                        scaleFactor *= detector.getScaleFactor();
                        scaleFactor = Math.max(0.8f, Math.min(scaleFactor, 4.0f));
                        imageView.setScaleX(scaleFactor);
                        imageView.setScaleY(scaleFactor);
                        return true;
                    }
                }
        );

        imageView.setOnTouchListener((v, event) -> {
            scaleGestureDetector.onTouchEvent(event);
            return true;
        });
    }

    public static void downloadImageToGallery(Context context, String imagePath) {
        if (context == null || imagePath == null || imagePath.trim().isEmpty()) return;
        try {
            File sourceFile = new File(imagePath);
            if (sourceFile.exists()) {
                try (InputStream rawInputStream = new java.io.FileInputStream(sourceFile);
                     BufferedInputStream bufferedInputStream = new BufferedInputStream(rawInputStream)) {
                    Bitmap bitmap = BitmapFactory.decodeStream(bufferedInputStream);
                    if (bitmap != null) {
                        saveBitmapToDownloads(context, bitmap, true);
                        return;
                    }
                }
            }

            Glide.with(context)
                    .asBitmap()
                    .load(imagePath)
                    .into(new com.bumptech.glide.request.target.CustomTarget<Bitmap>() {
                        @Override
                        public void onResourceReady(@androidx.annotation.NonNull Bitmap resource, com.bumptech.glide.request.transition.Transition<? super Bitmap> transition) {
                            saveBitmapToDownloads(context, resource, true);
                        }
                        @Override
                        public void onLoadCleared(@androidx.annotation.Nullable android.graphics.drawable.Drawable placeholder) {}
                    });
        } catch (Exception e) {
            e.printStackTrace();
            ToastUtils.showError(context, "Erreur lors du téléchargement");
        }
    }

    private static void saveBitmapToDownloads(Context context, Bitmap bitmap) {
        saveBitmapToDownloads(context, bitmap, true);
    }

    private static void saveBitmapToDownloads(Context context, Bitmap bitmap, boolean showToast) {
        try {
            String filename = "BaobabTD_" + System.currentTimeMillis() + ".jpg";
            android.content.ContentValues values = new android.content.ContentValues();
            values.put(android.provider.MediaStore.Images.Media.DISPLAY_NAME, filename);
            values.put(android.provider.MediaStore.Images.Media.MIME_TYPE, "image/jpeg");
            if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.Q) {
                values.put(android.provider.MediaStore.Images.Media.RELATIVE_PATH, android.os.Environment.DIRECTORY_DOWNLOADS + "/BaobabTD");
            }

            Uri uri = context.getContentResolver().insert(android.provider.MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values);
            if (uri != null) {
                java.io.OutputStream out = context.getContentResolver().openOutputStream(uri);
                if (out != null) {
                    bitmap.compress(Bitmap.CompressFormat.JPEG, 100, out);
                    out.flush();
                    out.close();
                    if (showToast) {
                        ToastUtils.showSuccess(context, "Image téléchargée dans Téléchargements/BaobabTD 📥");
                    }
                }
            }
        } catch (Exception e) {
            e.printStackTrace();
            if (showToast) {
                ToastUtils.showError(context, "Erreur lors de l'enregistrement");
            }
        }
    }

    public static com.canhub.cropper.CropImageOptions getDefaultCropImageOptions(Context context) {
        com.canhub.cropper.CropImageOptions options = new com.canhub.cropper.CropImageOptions();
        options.guidelines = com.canhub.cropper.CropImageView.Guidelines.ON;
        options.cropMenuCropButtonTitle = context != null ? context.getString(R.string.validate_code) : "Valider";
        options.activityTitle = context != null ? context.getString(R.string.title_crop_image) : "Recadrer";
        options.scaleType = com.canhub.cropper.CropImageView.ScaleType.FIT_CENTER;
        options.autoZoomEnabled = false;
        options.initialCropWindowPaddingRatio = 0.12f; // Marge pour éviter que le cadran ne se confonde avec les bords de l'écran
        options.borderLineColor = android.graphics.Color.WHITE;
        options.guidelinesColor = context != null ? androidx.core.content.ContextCompat.getColor(context, R.color.crop_guidelines_color) : 0xC8FFFFFF;
        options.borderCornerColor = android.graphics.Color.WHITE;
        if (context != null) {
            options.activityBackgroundColor = androidx.core.content.ContextCompat.getColor(context, R.color.black);
            options.toolbarColor = androidx.core.content.ContextCompat.getColor(context, R.color.colorPrimary);
            options.toolbarTintColor = androidx.core.content.ContextCompat.getColor(context, R.color.white);
            options.toolbarTitleColor = androidx.core.content.ContextCompat.getColor(context, R.color.white);
            options.activityMenuTextColor = androidx.core.content.ContextCompat.getColor(context, R.color.white);
            options.activityMenuIconColor = androidx.core.content.ContextCompat.getColor(context, R.color.white);
        } else {
            options.activityBackgroundColor = 0xFF1E1E1E;
            options.toolbarColor = 0xFF2E7D32;
            options.toolbarTintColor = android.graphics.Color.WHITE;
            options.toolbarTitleColor = android.graphics.Color.WHITE;
            options.activityMenuTextColor = android.graphics.Color.WHITE;
            options.activityMenuIconColor = android.graphics.Color.WHITE;
        }
        options.imageSourceIncludeCamera = false;
        options.imageSourceIncludeGallery = true;
        return options;
    }

    public static Bitmap generatePdfThumbnail(Context context, Uri pdfUri) {
        if (context == null || pdfUri == null) return null;
        try {
            ParcelFileDescriptor fd = context.getContentResolver().openFileDescriptor(pdfUri, "r");
            if (fd == null) return null;
            PdfRenderer renderer = new PdfRenderer(fd);
            if (renderer.getPageCount() <= 0) {
                renderer.close();
                fd.close();
                return null;
            }
            PdfRenderer.Page page = renderer.openPage(0);
            Bitmap bitmap = Bitmap.createBitmap(
                    page.getWidth() * 6,
                    page.getHeight() * 6,
                    Bitmap.Config.ARGB_8888
            );
            page.render(
                    bitmap,
                    null,
                    null,
                    PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY
            );
            page.close();
            renderer.close();
            fd.close();
            return bitmap;
        } catch (Exception e) {
            e.printStackTrace();
            return null;
        }
    }

    public static void loadPdfThumbnail(
            Context context,
            String imagePath,
            ImageView imageView
    ) {
        if (imageView == null) return;
        Context targetContext = context != null ? context : imageView.getContext();
        if (targetContext == null) {
            imageView.setImageResource(R.drawable.ic_nav_library);
            return;
        }

        try {
            Glide.with(targetContext)
                    .load(imagePath)
                    .fitCenter()
                    .dontAnimate()
                    .dontTransform()
                    .diskCacheStrategy(DiskCacheStrategy.ALL)
                    .placeholder(R.drawable.ic_nav_library)
                    .error(R.drawable.ic_nav_library)
                    .into(imageView);
        } catch (Exception e) {
            imageView.setImageResource(R.drawable.ic_nav_library);
        }
    }

    public static String savePdfThumbnailToInternalStorage(Context context, Uri pdfUri) {
        Bitmap bitmap = generatePdfThumbnail(context, pdfUri);
        if (bitmap == null) return null;
        try {
            File dir = new File(context.getFilesDir(), "pdf_thumbnails");
            if (!dir.exists()) {
                dir.mkdirs();
            }
            String filename = "thumb_" + System.currentTimeMillis() + ".jpg";
            File destinationFile = new File(dir, filename);
            FileOutputStream outputStream = new FileOutputStream(destinationFile);
            bitmap.compress(Bitmap.CompressFormat.JPEG, 95, outputStream);
            outputStream.flush();
            outputStream.close();
            return destinationFile.getAbsolutePath();
        } catch (Exception e) {
            e.printStackTrace();
            return null;
        }
    }

    public static int getPdfPageCount(Context context, Uri pdfUri) {
        if (context == null || pdfUri == null) return 0;
        try (ParcelFileDescriptor fd = context.getContentResolver().openFileDescriptor(pdfUri, "r")) {
            if (fd != null) {
                PdfRenderer renderer = new PdfRenderer(fd);
                int count = renderer.getPageCount();
                renderer.close();
                return count;
            }
        } catch (Exception e) {
            e.printStackTrace();
        }
        return 0;
    }

    public static String getPdfFileSizeString(Context context, Uri pdfUri) {
        if (context == null || pdfUri == null) return "";
        try (InputStream inputStream = context.getContentResolver().openInputStream(pdfUri)) {
            if (inputStream != null) {
                int bytes = inputStream.available();
                long size = -1;
                try (ParcelFileDescriptor fd = context.getContentResolver().openFileDescriptor(pdfUri, "r")) {
                    if (fd != null) {
                        size = fd.getStatSize();
                    }
                } catch (Exception ignored) {}
                if (size <= 0) size = bytes;
                if (size < 1024) {
                    return size + " o";
                } else if (size < 1024 * 1024) {
                    return String.format(java.util.Locale.getDefault(), "%.1f Ko", size / 1024.0);
                } else {
                    return String.format(java.util.Locale.getDefault(), "%.1f Mo", size / (1024.0 * 1024.0));
                }
            }
        } catch (Exception e) {
            e.printStackTrace();
        }
        return "";
    }

    public static com.canhub.cropper.CropImageOptions getDefaultCropImageOptions() {
        return getDefaultCropImageOptions(null);
    }

    public static CharSequence formatNameWithVerifiedBadge(Context context, String name, boolean isVerified) {
        if (name == null) name = "";
        if (!isVerified) {
            return name;
        }
        String textWithBadge = name + "  ";
        android.text.SpannableString spannableString = new android.text.SpannableString(textWithBadge);
        android.graphics.drawable.Drawable d = androidx.core.content.ContextCompat
                .getDrawable(context, R.drawable.ic_verified_badge);
        if (d != null) {
            int size = (int) (18 * context.getResources().getDisplayMetrics().density);
            d.setBounds(0, 0, size, size);
            spannableString.setSpan(new android.text.style
                    .ImageSpan(d, android.text.style.DynamicDrawableSpan.ALIGN_CENTER),
                    textWithBadge.length() - 1, textWithBadge.length(),
                    android.text.Spannable.SPAN_EXCLUSIVE_EXCLUSIVE);
        }
        return spannableString;
    }
}

