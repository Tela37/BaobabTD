package td.teladoum.baobab.helpers;

import android.app.Activity;
import android.content.Intent;
import td.teladoum.baobab.models.Post;

/** Partage d'une URL de publication. Configurer DOMAIN avant diffusion. */
public final class PostShareHelper {
    // Domaine HTTPS a remplacer par VOTRE domaine public servant les liens des posts.
    // Un domaine non configure ne peut pas fournir un lien fonctionnel.
    private static final String DOMAIN = "https://baobabtd.app";
    private PostShareHelper() { }

    public static String getPostUrl(int postId) {
        if (postId <= 0) throw new IllegalArgumentException("Identifiant du post invalide");
        return DOMAIN + "/post/" + postId;
    }

    public static void share(Activity activity, int postId, String author, String content) {
        String url = getPostUrl(postId);
        StringBuilder text = new StringBuilder();
        if (content != null && !content.trim().isEmpty()) {
            text.append("💬 \"").append(content.trim()).append("\"");
            if (author != null && !author.trim().isEmpty()) {
                text.append("\n— ").append(author.trim());
            }
        } else if (author != null && !author.trim().isEmpty()) {
            text.append("Publication de ").append(author.trim());
        } else {
            text.append("Publication sur BaobabTD");
        }
        text.append("\n\n🔗 Lire sur BaobabTD :\n").append(url);
        Intent intent = new Intent(Intent.ACTION_SEND);
        intent.setType("text/plain");
        intent.putExtra(Intent.EXTRA_TEXT, text.toString());
        activity.startActivity(Intent.createChooser(intent, "Partager la publication"));
    }

    public static void share(Activity activity, Post post) {
        if (post == null) return;
        share(activity, post.getId(), post.getAuthorName(), post.getContent());
    }
}
