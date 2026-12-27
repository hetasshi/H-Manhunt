package me.matistan05.minecraftmanhunt.update;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import org.jetbrains.annotations.Nullable;

import java.util.Locale;

record Release(String tag, String assetName, String downloadUrl, @Nullable String sha256) {
    private static final String SHA256_PREFIX = "sha256:";

    static @Nullable Release find(JsonElement response, String preferredAsset) {
        JsonArray releases = new JsonArray();
        if (response.isJsonArray()) {
            releases = response.getAsJsonArray();
        } else {
            releases.add(response);
        }
        for (JsonElement element : releases) {
            JsonObject release = element.getAsJsonObject();
            if (release.has("draft") && release.get("draft").getAsBoolean()) {
                continue;
            }
            for (JsonElement asset : release.getAsJsonArray("assets")) {
                JsonObject file = asset.getAsJsonObject();
                String name = file.get("name").getAsString();
                boolean suitable = preferredAsset.isEmpty()
                        ? name.toLowerCase(Locale.ROOT).endsWith(".jar")
                        : name.equalsIgnoreCase(preferredAsset);
                if (suitable) {
                    return new Release(release.get("tag_name").getAsString(), name,
                            file.get("browser_download_url").getAsString(), sha256(file.get("digest")));
                }
            }
        }
        return null;
    }

    private static @Nullable String sha256(@Nullable JsonElement digest) {
        if (digest == null || digest.isJsonNull() || !digest.getAsString().startsWith(SHA256_PREFIX)) {
            return null;
        }
        return digest.getAsString().substring(SHA256_PREFIX.length());
    }
}
