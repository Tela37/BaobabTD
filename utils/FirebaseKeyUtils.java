package td.teladoum.baobab.utils;

import java.nio.charset.StandardCharsets;
import java.util.Base64;

public final class FirebaseKeyUtils {

    private FirebaseKeyUtils() {}

    public static String encodeKey(String value) {
        if (value == null) {
            return "";
        }
        return Base64
                .getUrlEncoder()
                .withoutPadding()
                .encodeToString(
                        value.getBytes(StandardCharsets.UTF_8)
                );
    }

    public static String decodeKey(String encoded) {
        if (encoded == null) {
            return "";
        }
        try {
            return new String(
                    Base64.getUrlDecoder().decode(encoded),
                    StandardCharsets.UTF_8
            );
        } catch (Exception e) {
            return encoded;
        }
    }

    public static boolean isValidKey(String value) {
        if (value == null) {
            return false;
        }
        return !value.matches(".*[.#$\\[\\]/].*");
    }

    public static String sanitize(String key) {
        if (key == null) {
            return "";
        }
        return key
                .replace(".", "_")
                .replace("#", "_")
                .replace("$", "_")
                .replace("[", "_")
                .replace("]", "_")
                .replace("/", "_");
    }
}
