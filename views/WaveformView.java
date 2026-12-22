package td.teladoum.baobab.views;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.media.MediaPlayer;
import android.os.Handler;
import android.os.Looper;
import android.util.AttributeSet;
import android.util.SparseIntArray;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewParent;
import android.widget.HorizontalScrollView;

import androidx.annotation.NonNull;
import androidx.core.content.ContextCompat;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import td.teladoum.baobab.R;

/**
 * Vue personnalisée de forme d'onde audio (Waveform) interactive, scrollable, compressée et fluide (Style WhatsApp / Telegram / Messenger).
 * Gère de manière autonome : amplitudes, compression, durée, suivi de lecture à 60 FPS, auto-scroll, seek tactile précis,
 * animation du curseur, oscillation du waveform et coloration de la partie lue.
 */
public class WaveformView extends HorizontalScrollView {

    private final WaveCanvasView waveCanvasView;
    private MediaPlayer mediaPlayer;
    private boolean isDragging = false;

    private long playbackPositionMs = 0;
    private long totalDurationMs = 0;
    private boolean isPlaying = false;

    private final Handler animationHandler = new Handler(Looper.getMainLooper());
    private float animationPhase = 0f;
    private HorizontalScrollView parentScrollView;
    private float lastAutoScrollX = -1f;

    private final Runnable animationRunnable = new Runnable() {
        @Override
        public void run() {
            if (!isPlaying) {
                return;
            }

            if (mediaPlayer != null) {
                try {
                    if (mediaPlayer.isPlaying()) {
                        setPlaybackPosition(mediaPlayer.getCurrentPosition());
                    }
                } catch (IllegalStateException ignored) {}
            }

            animationPhase += 0.15f;
            waveCanvasView.setAnimationPhase(animationPhase);
            postInvalidateOnAnimation();
            waveCanvasView.postInvalidateOnAnimation();

            animationHandler.postDelayed(this, 16); // ~60 FPS
        }
    };

    public WaveformView(Context context) {
        this(context, null);
    }

    public WaveformView(Context context, AttributeSet attrs) {
        this(context, attrs, 0);
    }

    public WaveformView(Context context, AttributeSet attrs, int defStyleAttr) {
        super(context, attrs, defStyleAttr);

        setHorizontalScrollBarEnabled(false);
        setOverScrollMode(OVER_SCROLL_NEVER);

        waveCanvasView = new WaveCanvasView(context);
        addView(waveCanvasView,
                new LayoutParams(
                        ViewGroup.LayoutParams.WRAP_CONTENT,
                        ViewGroup.LayoutParams.MATCH_PARENT));

        waveCanvasView.setOnSeekChangedListener(positionMs -> {
            if (mediaPlayer != null) {
                try {
                    mediaPlayer.seekTo((int) positionMs);
                    setPlaybackPosition(positionMs);
                } catch (Exception ignored) {}
            }
        });
    }

    @Override
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        ViewParent parent = getParent();
        if (parent instanceof HorizontalScrollView) {
            parentScrollView = (HorizontalScrollView) parent;
        }
    }

    public void attachPlayer(MediaPlayer player) {
        this.mediaPlayer = player;
        waveCanvasView.attachPlayer(player);
        if (player != null) {
            try {
                totalDurationMs = player.getDuration();
            } catch (Exception e) {
                totalDurationMs = 0;
            }
            waveCanvasView.setTotalDurationMs(totalDurationMs);
            if (player.isPlaying()) {
                startPlayback();
            }
            player.setOnCompletionListener(mp -> {
                stopPlayback();
                playbackPositionMs = 0;
                setPlaybackPosition(0);
            });
        } else {
            stopPlayback();
        }
    }

    public void startPlayback() {
        isPlaying = true;
        waveCanvasView.setPlaying(true);
        animationHandler.post(animationRunnable);
    }

    public void stopPlayback() {
        isPlaying = false;
        waveCanvasView.setPlaying(false);
        animationHandler.removeCallbacks(animationRunnable);
        postInvalidateOnAnimation();
        waveCanvasView.postInvalidateOnAnimation();
    }

    // Compatibilité avec les anciennes méthodes
    public void startProgressTracking() {
        startPlayback();
    }

    public void stopProgressTracking() {
        stopPlayback();
    }

    public void updatePlaybackPosition(long positionMs) {
        setPlaybackPosition(positionMs);
    }

    public void setPlaybackPosition(long positionMs) {
        playbackPositionMs = positionMs;
        waveCanvasView.setPlaybackPosition(positionMs);
        ensurePlaybackVisible();
        postInvalidateOnAnimation();
    }

    public String getCurrentTimeText() {
        long sec = playbackPositionMs / 1000;
        return String.format(
                Locale.getDefault(),
                "%02d:%02d",
                sec / 60,
                sec % 60
        );
    }

    public String formatTime(long positionMs) {
        long sec = positionMs / 1000;
        return String.format(
                Locale.getDefault(),
                "%02d:%02d",
                sec / 60,
                sec % 60
        );
    }

    private void ensurePlaybackVisible() {
        HorizontalScrollView scroll = parentScrollView != null ? parentScrollView : this;
        float playbackX = waveCanvasView.getPlaybackX();
        int visibleLeft = scroll.getScrollX();
        int visibleRight = visibleLeft + scroll.getWidth();
        int margin = (int) dp(80);

        if (playbackX > visibleRight - margin) {
            if (Math.abs(playbackX - lastAutoScrollX) > dp(20)) {
                scroll.smoothScrollTo(
                        (int) playbackX - scroll.getWidth() / 2,
                        0
                );
                lastAutoScrollX = playbackX;
            }
        }
    }

    private float dp(float value) {
        return value * getResources().getDisplayMetrics().density;
    }

    public boolean isDragging() {
        return isDragging || waveCanvasView.isDragging();
    }

    public void setOnSeekChangedListener(OnSeekChangedListener listener) {
        waveCanvasView.setOnSeekChangedListener(listener);
    }

    public void addAmplitude(int amplitude) {
        waveCanvasView.addAmplitude(amplitude);
        post(() -> smoothScrollTo(waveCanvasView.getWidth(), 0));
    }

    public void setWaveform(List<Float> data) {
        waveCanvasView.setWaveform(data);
        if (mediaPlayer != null) {
            try {
                totalDurationMs = mediaPlayer.getDuration();
                waveCanvasView.setTotalDurationMs(totalDurationMs);
            } catch (Exception ignored) {}
        }
    }

    public void setProgress(int index) {
        waveCanvasView.setProgress(index);
    }

    public void setProgressFloat(float progress) {
        waveCanvasView.setProgressFloat(progress);
    }

    @Override
    protected void onDetachedFromWindow() {
        super.onDetachedFromWindow();
        stopPlayback();
    }

    // Inner Canvas View handling drawing, compression, O(log n) binary search, SparseIntArray pixel cache, and Messenger-style deferred seek
    public static class WaveCanvasView extends View {

        private static final int MAX_BARS = 600;

        private final List<WaveBar> waveBars = new ArrayList<>();
        private final SparseIntArray pixelToBarMap = new SparseIntArray();
        private final Paint playedPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint normalPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint cursorPaint = new Paint(Paint.ANTI_ALIAS_FLAG);

        private float progress = 0f;
        private final float barWidth;
        private final float spacing;
        private long totalDurationMs;
        private long playbackPositionMs = 0;
        private float animationPhase = 0f;
        private boolean isPlaying = false;
        private OnSeekChangedListener listener;
        private MediaPlayer mediaPlayer;
        private boolean isDragging = false;

        public WaveCanvasView(Context context) {
            this(context, null);
        }

        public WaveCanvasView(Context context, AttributeSet attrs) {
            super(context, attrs);

            barWidth = dp(3);
            spacing = dp(2);

            int playedColor;
            int normalColor;
            try {
                playedColor = ContextCompat.getColor(context, R.color.audio_bar_played);
            } catch (Exception e) {
                playedColor = ContextCompat.getColor(context, R.color.color_4caf50);
            }
            try {
                normalColor = ContextCompat.getColor(context, R.color.audio_bar_unplayed);
            } catch (Exception e) {
                normalColor = ContextCompat.getColor(context, R.color.color_d0d0d0);
            }

            playedPaint.setColor(playedColor);
            normalPaint.setColor(normalColor);

            cursorPaint.setColor(Color.WHITE);
            cursorPaint.setStrokeWidth(dp(2));
        }

        private float dp(float value) {
            return value * getResources().getDisplayMetrics().density;
        }

        public void setOnSeekChangedListener(OnSeekChangedListener listener) {
            this.listener = listener;
        }

        public void attachPlayer(MediaPlayer player) {
            this.mediaPlayer = player;
            if (player != null && player.getDuration() > 0) {
                totalDurationMs = player.getDuration();
                rebuildIndex();
            }
        }

        public void setTotalDurationMs(long durationMs) {
            this.totalDurationMs = durationMs;
            rebuildIndex();
        }

        public void setPlaying(boolean playing) {
            this.isPlaying = playing;
            postInvalidateOnAnimation();
        }

        public void setAnimationPhase(float phase) {
            this.animationPhase = phase;
            postInvalidateOnAnimation();
        }

        public void setPlaybackPosition(long positionMs) {
            this.playbackPositionMs = positionMs;
            if (totalDurationMs > 0) {
                this.progress = Math.max(0f, Math.min(1f, (float) positionMs / totalDurationMs));
            }
            postInvalidateOnAnimation();
        }

        public boolean isDragging() {
            return isDragging;
        }

        public void setWaveform(List<Float> data) {
            waveBars.clear();
            totalDurationMs = 0;
            if (data != null) {
                for (Float f : data) {
                    int amp = f != null ? (int) (f * 300f) : 10;
                    WaveBar bar = new WaveBar(normalize(amp), 50);
                    waveBars.add(bar);
                    totalDurationMs += 50;
                }
            }
            if (mediaPlayer != null && mediaPlayer.getDuration() > 0) {
                totalDurationMs = mediaPlayer.getDuration();
            }
            rebuildIndex();
            requestLayout();
            postInvalidateOnAnimation();
        }

        public void addAmplitude(int amplitude) {
            WaveBar bar = new WaveBar(normalize(amplitude), 50);
            waveBars.add(bar);
            totalDurationMs += 50;

            if (waveBars.size() > MAX_BARS) {
                compressOldBars();
            }

            rebuildIndex();
            requestLayout();
            postInvalidateOnAnimation();
        }

        private int normalize(int amplitude) {
            float value = amplitude / 32768f;
            value = (float) Math.sqrt(value);
            return (int) (value * 32768);
        }

        private void compressOldBars() {
            int recentCount = 100;
            if (waveBars.size() <= recentCount) {
                return;
            }

            List<WaveBar> oldPart = new ArrayList<>(
                    waveBars.subList(0, waveBars.size() - recentCount)
            );
            List<WaveBar> recentPart = new ArrayList<>(
                    waveBars.subList(waveBars.size() - recentCount, waveBars.size())
            );

            List<WaveBar> compressed = new ArrayList<>();
            for (int i = 0; i < oldPart.size(); i += 2) {
                WaveBar first = oldPart.get(i);
                WaveBar second = i + 1 < oldPart.size() ? oldPart.get(i + 1) : null;

                if (second == null) {
                    compressed.add(first);
                    continue;
                }

                int amplitude = mergeAmplitude(first.getAmplitude(), second.getAmplitude());
                long duration = first.getDurationMs() + second.getDurationMs();

                compressed.add(new WaveBar(amplitude, duration));
            }

            waveBars.clear();
            waveBars.addAll(compressed);
            waveBars.addAll(recentPart);
        }

        private int mergeAmplitude(float a, float b) {
            float max = Math.max(a, b);
            float avg = (a + b) / 2f;
            return (int) (max * 0.7f + avg * 0.3f);
        }

        public void rebuildIndex() {
            long currentTime = 0;
            float currentX = 0f;

            for (WaveBar bar : waveBars) {
                bar.setStartTimeMs(currentTime);
                currentTime += bar.getDurationMs();
                bar.setEndTimeMs(currentTime);

                bar.setStartX(currentX);
                currentX += barWidth + spacing;
                bar.setEndX(currentX);
            }
            totalDurationMs = currentTime;
            rebuildPixelCache();
        }

        private void rebuildPixelCache() {
            pixelToBarMap.clear();
            for (int i = 0; i < waveBars.size(); i++) {
                WaveBar bar = waveBars.get(i);
                int start = (int) bar.getStartX();
                int end = (int) bar.getEndX();
                for (int x = start; x <= end; x++) {
                    pixelToBarMap.put(x, i);
                }
            }
        }

        public float getPlaybackX() {
            if (waveBars.isEmpty()) return 0f;
            for (WaveBar bar : waveBars) {
                if (playbackPositionMs <= bar.getEndTimeMs()) {
                    long duration = bar.getDurationMs();
                    float ratio = duration > 0 ? (float) (playbackPositionMs - bar.getStartTimeMs()) / duration : 0f;
                    ratio = Math.max(0f, Math.min(1f, ratio));
                    return bar.getStartX() + ratio * (bar.getEndX() - bar.getStartX());
                }
            }
            return getContentWidth();
        }

        private float getContentWidth() {
            return waveBars.size() * (barWidth + spacing);
        }

        public int findBarForTime(long positionMs) {
            if (waveBars.isEmpty()) return 0;
            int low = 0;
            int high = waveBars.size() - 1;

            while (low <= high) {
                int mid = (low + high) >>> 1;
                WaveBar bar = waveBars.get(mid);

                if (positionMs < bar.getStartTimeMs()) {
                    high = mid - 1;
                } else if (positionMs > bar.getEndTimeMs()) {
                    low = mid + 1;
                } else {
                    return mid;
                }
            }
            return Math.max(0, Math.min(low, waveBars.size() - 1));
        }

        public void setProgress(float progress) {
            this.progress = Math.max(0f, Math.min(1f, progress));
            if (totalDurationMs > 0) {
                this.playbackPositionMs = (long) (progress * totalDurationMs);
            }
            postInvalidateOnAnimation();
        }

        public void setProgressFloat(float progress) {
            setProgress(progress);
        }

        public void setProgress(int index) {
            int total = waveBars.size();
            if (total > 0) {
                setProgress((float) index / total);
            }
        }

        @Override
        protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
            int width = (int) Math.ceil(
                    waveBars.size()
                            * (barWidth + spacing)
            );
            int height = MeasureSpec.getSize(heightMeasureSpec);
            setMeasuredDimension(
                    Math.max(width, getSuggestedMinimumWidth()),
                    height
            );
        }

        private long positionFromPixel(float absoluteX) {
            if (waveBars.isEmpty()) return 0;

            int barIndex = pixelToBarMap.get((int) absoluteX, -1);
            if (barIndex >= 0 && barIndex < waveBars.size()) {
                WaveBar bar = waveBars.get(barIndex);
                float ratio = (absoluteX - bar.getStartX()) / Math.max(1f, bar.getEndX() - bar.getStartX());
                ratio = Math.max(0f, Math.min(1f, ratio));
                return bar.getStartTimeMs() + (long) (ratio * bar.getDurationMs());
            }

            int low = 0;
            int high = waveBars.size() - 1;

            while (low <= high) {
                int mid = (low + high) >>> 1;
                WaveBar bar = waveBars.get(mid);

                if (absoluteX < bar.getStartX()) {
                    high = mid - 1;
                } else if (absoluteX > bar.getEndX()) {
                    low = mid + 1;
                } else {
                    float ratio = (absoluteX - bar.getStartX()) / Math.max(1f, bar.getEndX() - bar.getStartX());
                    ratio = Math.max(0f, Math.min(1f, ratio));
                    return bar.getStartTimeMs() + (long) (ratio * bar.getDurationMs());
                }
            }

            if (absoluteX <= waveBars.get(0).getStartX()) {
                return waveBars.get(0).getStartTimeMs();
            }
            return waveBars.get(waveBars.size() - 1).getEndTimeMs();
        }

        @Override
        public boolean onTouchEvent(MotionEvent event) {
            ViewParent parent = getParent();
            float scrollX = 0f;
            while (parent != null) {
                if (parent instanceof HorizontalScrollView) {
                    scrollX = ((HorizontalScrollView) parent).getScrollX();
                    break;
                }
                parent = parent.getParent();
            }
            float absoluteX = event.getX() + scrollX;

            switch (event.getAction()) {
                case MotionEvent.ACTION_DOWN:
                case MotionEvent.ACTION_MOVE:
                    isDragging = true;
                    long previewPosition = positionFromPixel(absoluteX);
                    float p = totalDurationMs > 0 ? (float) previewPosition / totalDurationMs : 0f;
                    setProgress(p);
                    return true;
                case MotionEvent.ACTION_UP:
                    isDragging = false;
                    long finalPosition = positionFromPixel(absoluteX);
                    if (listener != null) {
                        listener.onSeekChanged(finalPosition);
                    }
                    float pUp = totalDurationMs > 0 ? (float) finalPosition / totalDurationMs : 0f;
                    setProgress(pUp);
                    performClick();
                    return true;
            }
            return super.onTouchEvent(event);
        }

        @Override
        public boolean performClick() {
            return super.performClick();
        }

        @Override
        protected void onDraw(@NonNull Canvas canvas) {
            super.onDraw(canvas);

            if (waveBars.isEmpty()) {
                return;
            }

            float playbackX = getPlaybackX();
            int height = getHeight();

            for (int i = 0; i < waveBars.size(); i++) {
                WaveBar bar = waveBars.get(i);
                float x = bar.getStartX();

                float amplitude = bar.getAmplitude() / 32768f;
                float barHeight = Math.max(dp(6), amplitude * height * 0.8f);

                // Oscillation autour du curseur
                float distance = Math.abs(playbackX - bar.getStartX());
                if (isPlaying && distance < dp(40f)) {
                    float pulse = (float) Math.sin(animationPhase + (bar.getStartX() * 0.02f));
                    barHeight += pulse * dp(3f);
                    barHeight = Math.max(dp(6), barHeight);
                }

                Paint paint = bar.getEndX() <= playbackX ? playedPaint : normalPaint;

                canvas.drawRoundRect(
                        x,
                        height / 2f - barHeight / 2f,
                        x + barWidth,
                        height / 2f + barHeight / 2f,
                        dp(2),
                        dp(2),
                        paint
                );
            }

            // Curseur Messenger
            if (playbackPositionMs > 0 || isPlaying) {
                canvas.drawLine(
                        playbackX,
                        0,
                        playbackX,
                        height,
                        cursorPaint
                );
            }
        }
    }
}
