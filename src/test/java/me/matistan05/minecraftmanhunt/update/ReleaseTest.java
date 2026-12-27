package me.matistan05.minecraftmanhunt.update;

import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;

class ReleaseTest {
    private static final String RELEASE = """
            {"tag_name": "v3.1.0", "draft": %s, "assets": [
              {"name": "notes.txt", "browser_download_url": "https://example.com/notes.txt"},
              {"name": "H-Manhunt.jar", "browser_download_url": "https://example.com/a.jar", "digest": "sha256:abc"},
              {"name": "other.jar", "browser_download_url": "https://example.com/b.jar", "digest": null}]}""";

    @Test
    void picksFirstJarByDefault() {
        Release release = find(RELEASE.formatted(false), "");
        assertNotNull(release);
        assertEquals("H-Manhunt.jar", release.assetName());
        assertEquals("abc", release.sha256());
    }

    @Test
    void picksConfiguredAsset() {
        Release release = find(RELEASE.formatted(false), "OTHER.jar");
        assertNotNull(release);
        assertEquals("https://example.com/b.jar", release.downloadUrl());
        assertNull(release.sha256());
    }

    @Test
    void skipsDraftsInList() {
        assertNull(find("[" + RELEASE.formatted(true) + "]", ""));
        assertNotNull(find("[" + RELEASE.formatted(true) + "," + RELEASE.formatted(false) + "]", ""));
    }

    private static Release find(String json, String asset) {
        return Release.find(JsonParser.parseString(json), asset);
    }
}
