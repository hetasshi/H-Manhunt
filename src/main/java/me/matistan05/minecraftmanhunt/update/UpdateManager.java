package me.matistan05.minecraftmanhunt.update;

import com.google.gson.JsonParser;
import me.matistan05.minecraftmanhunt.config.Settings;
import me.matistan05.minecraftmanhunt.text.Text;
import net.kyori.adventure.text.minimessage.tag.resolver.TagResolver;
import org.bukkit.Bukkit;
import org.bukkit.command.CommandSender;
import org.bukkit.plugin.Plugin;

import java.io.IOException;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Duration;
import java.util.HexFormat;
import java.util.logging.Level;

public final class UpdateManager implements AutoCloseable {
    private static final String USER_AGENT = "H-Manhunt-Updater";
    private static final String PREFIX = "<gray>[<white>H-Manhunt</white>] ";

    private final Plugin plugin;
    private final Settings settings;
    private final Path pluginJar;
    private final HttpClient httpClient = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(10))
            .followRedirects(HttpClient.Redirect.NORMAL)
            .build();

    public UpdateManager(Plugin plugin, Settings settings, Path pluginJar) {
        this.plugin = plugin;
        this.settings = settings;
        this.pluginJar = pluginJar;
    }

    public void checkOnStartup() {
        if (settings.updatesEnabled() && settings.checkUpdatesOnStartup()) {
            check(Bukkit.getConsoleSender(), false);
        }
    }

    public void check(CommandSender sender, boolean download) {
        if (!settings.updatesEnabled()) {
            reply(sender, "<red>Проверка обновлений отключена в config.yml (updates.enabled: false).");
            return;
        }
        String endpoint = "https://api.github.com/repos/" + encode(settings.updateOwner()) + "/"
                + encode(settings.updateRepository())
                + (settings.allowPrerelease() ? "/releases?per_page=15" : "/releases/latest");
        String assetName = settings.updateAssetName();
        String currentVersion = plugin.getPluginMeta().getVersion();
        Path updateFolder = plugin.getServer().getUpdateFolderFile().toPath();

        reply(sender, "<gray>Проверяю обновления на GitHub...");
        Bukkit.getScheduler().runTaskAsynchronously(plugin, () -> {
            try {
                Release release = Release.find(JsonParser.parseString(
                        new String(get(endpoint, "application/vnd.github+json"), StandardCharsets.UTF_8)), assetName);
                if (release == null) {
                    reply(sender, "<gray>В GitHub Releases нет подходящего релиза с .jar.");
                    return;
                }
                if (VersionComparator.INSTANCE.compare(release.tag(), currentVersion) <= 0) {
                    reply(sender, "<gray>Обновлений нет. Текущая версия: <white><version>",
                            Text.arg("version", currentVersion));
                    return;
                }
                reply(sender, "<green>Доступно обновление: <white><current> <gray>-></gray> <latest>",
                        Text.arg("current", currentVersion), Text.arg("latest", release.tag()));
                if (download) {
                    Path file = download(release, updateFolder);
                    reply(sender, "<green>Обновление скачано: <white><file></white>. Перезапустите сервер.",
                            Text.arg("file", file));
                }
            } catch (InterruptedException exception) {
                Thread.currentThread().interrupt();
            } catch (IOException | RuntimeException exception) {
                plugin.getLogger().log(Level.WARNING, "Ошибка при проверке обновлений", exception);
                reply(sender, "<red>Ошибка при проверке обновлений: <white><reason>",
                        Text.arg("reason", exception.getMessage()));
            }
        });
    }

    private Path download(Release release, Path updateFolder) throws IOException, InterruptedException {
        byte[] content = get(release.downloadUrl(), "application/octet-stream");
        if (release.sha256() != null && !release.sha256().equalsIgnoreCase(sha256(content))) {
            throw new IOException("контрольная сумма скачанного файла не совпала");
        }
        Files.createDirectories(updateFolder);
        Path target = updateFolder.resolve(pluginJar.getFileName().toString());
        Path temporary = updateFolder.resolve(pluginJar.getFileName() + ".download");
        Files.write(temporary, content);
        return Files.move(temporary, target, StandardCopyOption.REPLACE_EXISTING);
    }

    private byte[] get(String url, String accept) throws IOException, InterruptedException {
        HttpRequest request = HttpRequest.newBuilder(URI.create(url))
                .timeout(Duration.ofSeconds(45))
                .header("Accept", accept)
                .header("User-Agent", USER_AGENT)
                .build();
        HttpResponse<byte[]> response = httpClient.send(request, HttpResponse.BodyHandlers.ofByteArray());
        if (response.statusCode() != 200) {
            throw new IOException("GitHub ответил HTTP " + response.statusCode());
        }
        return response.body();
    }

    private static String sha256(byte[] content) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(content));
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException(exception);
        }
    }

    private void reply(CommandSender sender, String template, TagResolver... args) {
        if (Bukkit.isPrimaryThread()) {
            Text.send(sender, PREFIX + template, args);
        } else if (plugin.isEnabled()) {
            Bukkit.getScheduler().runTask(plugin, () -> Text.send(sender, PREFIX + template, args));
        }
    }

    private static String encode(String value) {
        return URLEncoder.encode(value, StandardCharsets.UTF_8);
    }

    @Override
    public void close() {
        httpClient.shutdownNow();
    }
}
