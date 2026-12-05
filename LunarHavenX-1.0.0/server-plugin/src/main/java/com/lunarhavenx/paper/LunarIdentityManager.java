package com.lunarhavenx.paper;

import com.destroystokyo.paper.profile.PlayerProfile;
import com.destroystokyo.paper.profile.ProfileProperty;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.plugin.messaging.PluginMessageListener;

import java.io.ByteArrayInputStream;
import java.io.DataInputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public final class LunarIdentityManager implements Listener, PluginMessageListener {
    private static final String LEGACY_BRAND = "MC|Brand";
    private static final String MODERN_BRAND = "minecraft:brand";
    private static final String IDENTITY_CHANNEL = "LHX|Identity";

    private final LunarHavenXPlugin plugin;
    private final HttpClient http = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(8))
            .followRedirects(HttpClient.Redirect.NEVER)
            .build();
    private final Map<UUID, ClientIdentity> identities = new ConcurrentHashMap<>();
    private final Set<UUID> hidden = ConcurrentHashMap.newKeySet();

    public LunarIdentityManager(LunarHavenXPlugin plugin) {
        this.plugin = plugin;
    }

    public void registerChannels() {
        plugin.getServer().getMessenger().registerIncomingPluginChannel(plugin, LEGACY_BRAND, this);
        plugin.getServer().getMessenger().registerIncomingPluginChannel(plugin, MODERN_BRAND, this);
        plugin.getServer().getMessenger().registerIncomingPluginChannel(plugin, IDENTITY_CHANNEL, this);
    }

    public void unregisterChannels() {
        plugin.getServer().getMessenger().unregisterIncomingPluginChannel(plugin, LEGACY_BRAND, this);
        plugin.getServer().getMessenger().unregisterIncomingPluginChannel(plugin, MODERN_BRAND, this);
        plugin.getServer().getMessenger().unregisterIncomingPluginChannel(plugin, IDENTITY_CHANNEL, this);
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent event) {
        Player player = event.getPlayer();
        identities.put(player.getUniqueId(), new ClientIdentity("Minecraft", ""));
        updateTab(player);
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        UUID id = event.getPlayer().getUniqueId();
        identities.remove(id);
        hidden.remove(id);
    }

    @Override
    public void onPluginMessageReceived(String channel, Player player, byte[] message) {
        if (!LEGACY_BRAND.equals(channel) && !MODERN_BRAND.equals(channel) && !IDENTITY_CHANNEL.equals(channel)) return;
        try (DataInputStream input = new DataInputStream(new ByteArrayInputStream(message))) {
            ClientIdentity identity;
            if (IDENTITY_CHANNEL.equals(channel)) {
                int protocol = input.readUnsignedByte();
                String client = input.readUTF();
                String version = input.readUTF();
                if (protocol != 1 || !"LunarHavenX".equalsIgnoreCase(client)
                        || version.length() > 32 || !version.matches("[A-Za-z0-9._+-]{1,32}")) return;
                identity = new ClientIdentity("LunarHavenX", version);
            } else {
                String brand = input.readUTF();
                identity = identifyBrand(brand);
            }
            identities.put(player.getUniqueId(), identity);
            Bukkit.getScheduler().runTask(plugin, () -> {
                Player online = Bukkit.getPlayer(player.getUniqueId());
                if (online != null) updateTab(online);
            });
        } catch (Exception ignored) {
            // Unrecognized or malformed brand payloads are ignored; never disconnect a player.
        }
    }

    public void setVisible(Player player, boolean visible) {
        if (visible) hidden.remove(player.getUniqueId());
        else hidden.add(player.getUniqueId());
        updateTab(player);
    }

    private void updateTab(Player player) {
        if (!plugin.getConfig().getBoolean("show-client-identity-in-tab", true)
                || hidden.contains(player.getUniqueId())) {
            player.setPlayerListName(player.getName());
            return;
        }
        ClientIdentity identity = identities.getOrDefault(player.getUniqueId(), new ClientIdentity("Minecraft", ""));
        String label = identity.client;
        String prefix;
        if ("LunarHavenX".equals(label)) prefix = "§8[§bLHX§8] §f";
        else if ("Lunar Client".equals(label)) prefix = "§8[§dLunar§8] §f";
        else if ("Badlion".equals(label)) prefix = "§8[§6Badlion§8] §f";
        else if ("CMPACK".equals(label)) prefix = "§8[§aCMPACK§8] §f";
        else if ("Fabric".equals(label)) prefix = "§8[§eFabric§8] §f";
        else if ("Forge".equals(label)) prefix = "§8[§6Forge§8] §f";
        else if ("Other" .equals(label)) prefix = "§8[§7Outro§8] §f";
        else prefix = "§8[§7Minecraft§8] §f";
        player.setPlayerListName(prefix + player.getName());
    }

    private static ClientIdentity identifyBrand(String brand) {
        String value = brand == null ? "" : brand.toLowerCase();
        if (value.contains("lunarhavenx")) return new ClientIdentity("LunarHavenX", "");
        if (value.contains("lunar")) return new ClientIdentity("Lunar Client", "");
        if (value.contains("badlion")) return new ClientIdentity("Badlion", "");
        if (value.contains("cmpack")) return new ClientIdentity("CMPACK", "");
        if (value.contains("fabric")) return new ClientIdentity("Fabric", "");
        if (value.contains("forge") || value.contains("fml")) return new ClientIdentity("Forge", "");
        if (value.contains("vanilla") || value.isEmpty()) return new ClientIdentity("Minecraft", "");
        return new ClientIdentity("Other", "");
    }

    public void applySkin(Player player, String username) {
        if (!plugin.getConfig().getBoolean("skin-sync-enabled", true)) return;
        String configuredRoot = plugin.getConfig().getString("api-root", "").trim();
        if (configuredRoot.isEmpty()) return;

        try {
            URI root = URI.create(configuredRoot.endsWith("/") ? configuredRoot : configuredRoot + "/");
            String scheme = root.getScheme();
            if (!"https".equalsIgnoreCase(scheme)
                    && !("http".equalsIgnoreCase(scheme)
                    && ("localhost".equalsIgnoreCase(root.getHost()) || "127.0.0.1".equals(root.getHost())))) return;

            JsonArray names = new JsonArray();
            names.add(username);
            HttpRequest lookup = HttpRequest.newBuilder(root.resolve("api/profiles/minecraft"))
                    .timeout(Duration.ofSeconds(10))
                    .header("Content-Type", "application/json")
                    .header("Accept", "application/json")
                    .POST(HttpRequest.BodyPublishers.ofString(names.toString(), StandardCharsets.UTF_8))
                    .build();

            HttpResponse<String> lookupResponse = http.send(lookup, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
            if (lookupResponse.statusCode() != 200) return;
            JsonArray profiles = JsonParser.parseString(lookupResponse.body()).getAsJsonArray();
            if (profiles.size() == 0) return;
            String profileId = profiles.get(0).getAsJsonObject().get("id").getAsString();

            HttpRequest profileRequest = HttpRequest.newBuilder(
                    root.resolve("sessionserver/session/minecraft/profile/" + profileId + "?unsigned=false"))
                    .timeout(Duration.ofSeconds(10))
                    .header("Accept", "application/json")
                    .GET().build();
            HttpResponse<String> profileResponse = http.send(profileRequest, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
            if (profileResponse.statusCode() != 200) return;

            JsonObject profile = JsonParser.parseString(profileResponse.body()).getAsJsonObject();
            JsonArray properties = profile.getAsJsonArray("properties");
            if (properties == null) return;
            for (int i = 0; i < properties.size(); i++) {
                JsonObject property = properties.get(i).getAsJsonObject();
                if (!"textures".equals(property.get("name").getAsString()) || !property.has("signature")) continue;
                String value = property.get("value").getAsString();
                String signature = property.get("signature").getAsString();
                Bukkit.getScheduler().runTask(plugin, () -> {
                    Player online = Bukkit.getPlayer(player.getUniqueId());
                    if (online == null || !online.getName().equalsIgnoreCase(username)) return;
                    try {
                        PlayerProfile current = online.getPlayerProfile();
                        current.setProperty(new ProfileProperty("textures", value, signature));
                        online.setPlayerProfile(current);
                        online.sendMessage("§bLunarHavenX §7- skin da conta sincronizada para os clientes compatíveis.");
                    } catch (Exception ex) {
                        plugin.getLogger().fine("Não foi possível aplicar a skin LunarHavenX para " + username + ".");
                    }
                });
                return;
            }
        } catch (Exception ex) {
            plugin.getLogger().fine("Sincronização de skin indisponível para " + username + ".");
        }
    }

    private static final class ClientIdentity {
        private final String client;
        private final String version;

        private ClientIdentity(String client, String version) {
            this.client = client;
            this.version = version;
        }
    }
}
