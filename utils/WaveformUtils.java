package td.teladoum.baobab.utils;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Utilitaire pour le traitement, le regroupement (rebinning) et la normalisation
 * des amplitudes audio (Style WhatsApp / Telegram / Messenger).
 */
public class WaveformUtils {

    private static final float BARS_PER_SECOND = 8f;

    public static List<Float> processRawAmplitudes(List<Integer> rawAmplitudes, long durationMs) {
        List<Integer> displayInts = buildDisplayWaveform(rawAmplitudes, durationMs);
        List<Float> result = new ArrayList<>();
        for (int amp : displayInts) {
            int normalized = normalizeAmplitude(amp);
            float scaled = Math.min(40f, Math.max(4f, (normalized / 800f)));
            result.add(scaled);
        }
        return result;
    }

    public static List<Integer> buildDisplayWaveform(List<Integer> rawAmplitudes, long durationMs) {
        float durationSeconds = Math.max(1f, durationMs / 1000f);
        int targetBars = Math.max(20, Math.round(durationSeconds * BARS_PER_SECOND));

        if (rawAmplitudes == null || rawAmplitudes.isEmpty()) {
            return Collections.emptyList();
        }

        if (rawAmplitudes.size() <= targetBars) {
            return new ArrayList<>(rawAmplitudes);
        }

        List<Integer> result = new ArrayList<>(targetBars);
        float samplesPerBar = rawAmplitudes.size() / (float) targetBars;

        for (int i = 0; i < targetBars; i++) {
            int start = (int) (i * samplesPerBar);
            int end = Math.min(rawAmplitudes.size(), (int) ((i + 1) * samplesPerBar));

            int merged = mergeSamples(rawAmplitudes, start, end);
            result.add(merged);
        }

        return result;
    }

    private static int mergeSamples(List<Integer> samples, int start, int end) {
        long sum = 0;
        int max = 0;
        int count = 0;

        for (int i = start; i < end; i++) {
            int value = samples.get(i);
            sum += value;
            max = Math.max(max, value);
            count++;
        }

        if (count == 0) {
            return 0;
        }

        int avg = (int) (sum / count);
        return (avg + max) / 2;
    }

    private static int normalizeAmplitude(int amplitude) {
        float normalized = amplitude / 32768f;
        normalized = (float) Math.sqrt(normalized);
        return (int) (normalized * 32768);
    }
}
