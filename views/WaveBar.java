package td.teladoum.baobab.views;

/**
 * Modèle représentant une barre de forme d'onde audio avec son amplitude et la durée exacte qu'elle représente.
 * Optimisé pour le seek en O(log n) avec index temporel cumulatif (Style WhatsApp / Telegram / Messenger).
 */
public class WaveBar {

    private float amplitude;
    private long durationMs;
    private long startTimeMs;
    private long endTimeMs;
    private float startX;
    private float endX;

    public WaveBar(float amplitude, long durationMs) {
        this.amplitude = amplitude;
        this.durationMs = durationMs;
        this.startTimeMs = 0;
        this.endTimeMs = durationMs;
    }

    public WaveBar(float amplitude, long durationMs, long startTimeMs, long endTimeMs) {
        this.amplitude = amplitude;
        this.durationMs = durationMs;
        this.startTimeMs = startTimeMs;
        this.endTimeMs = endTimeMs;
    }

    public WaveBar(int amplitude, long durationMs) {
        this.amplitude = (float) amplitude;
        this.durationMs = durationMs;
        this.startTimeMs = 0;
        this.endTimeMs = durationMs;
    }

    public WaveBar(int amplitude, long durationMs, long startTimeMs, long endTimeMs) {
        this.amplitude = (float) amplitude;
        this.durationMs = durationMs;
        this.startTimeMs = startTimeMs;
        this.endTimeMs = endTimeMs;
    }

    public float getAmplitude() {
        return amplitude;
    }

    public int getAmplitudeInt() {
        return (int) amplitude;
    }

    public void setAmplitude(float amplitude) {
        this.amplitude = amplitude;
    }

    public long getDurationMs() {
        return durationMs;
    }

    public void setDurationMs(long durationMs) {
        this.durationMs = durationMs;
    }

    public long getStartTimeMs() {
        return startTimeMs;
    }

    public void setStartTimeMs(long startTimeMs) {
        this.startTimeMs = startTimeMs;
    }

    public long getEndTimeMs() {
        return endTimeMs;
    }

    public void setEndTimeMs(long endTimeMs) {
        this.endTimeMs = endTimeMs;
    }

    public float getStartX() {
        return startX;
    }

    public void setStartX(float startX) {
        this.startX = startX;
    }

    public float getEndX() {
        return endX;
    }

    public void setEndX(float endX) {
        this.endX = endX;
    }
}
