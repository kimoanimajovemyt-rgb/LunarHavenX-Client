package com.lunarhavenx.paper;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.bukkit.ChatColor;
import org.bukkit.Location;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.player.AsyncPlayerChatEvent;
import org.bukkit.event.player.PlayerCommandPreprocessEvent;
import org.bukkit.event.player.PlayerDropItemEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerMoveEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.plugin.java.JavaPlugin;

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

public final class LunarHavenXPlugin extends JavaPlugin implements Listener {
    private final HttpClient http = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(8))
            .followRedirects(HttpClient.Redirect.NEVER)
            .build();
    private final Map<UUID, PendingLogin> pending = new ConcurrentHashMap<>();
    private final Set<UUID> authenticating = ConcurrentHashMap.newKeySet();
    private final Set<UUID> authenticated = ConcurrentHashMap.newKeySet();
    private LunarIdentityManager identityManager;

    @Override
    public void onEnable() {
        saveDefaultConfig();
        getServer().getPluginManager().registerEvents(this, this);
        identityManager = new LunarIdentityManager(this);
        getServer().getPluginManager().registerEvents(identityManager, this);
        identityManager.registerChannels();
        getLogger().info("LunarHavenX Paper ativado. Configure api-root em config.yml.");
    }

    @Override
    public void onDisable() {
        pending.clear();
        authenticating.clear();
        authenticated.clear();
        if (identityManager != null) identityManager.unregisterChannels();
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!(sender instanceof Player player)) {
            sender.sendMessage("Este comando só pode ser usado por um jogador.");
            return true;
        }
        if (args.length == 0 || args[0].equalsIgnoreCase("status")) {
            player.sendMessage(color(authenticated.contains(player.getUniqueId())
                    ? "&aSua conta está autenticada nesta sessão."
                    : "&eSua conta ainda não foi autenticada."));
            return true;
        }
        if (args[0].equalsIgnoreCase("identity") && args.length == 2 && identityManager != null) {
            if (args[1].equalsIgnoreCase("off")) {
                identityManager.setVisible(player, false);
                player.sendMessage(color("&eSua identificação de client foi ocultada no TAB."));
            } else if (args[1].equalsIgnoreCase("on")) {
                identityManager.setVisible(player, true);
                player.sendMessage(color("&aSua identificação de client voltou a aparecer no TAB."));
            } else {
                player.sendMessage(color("&eUso: /lhx identity <on|off>"));
            }
            return true;
        }
        if (args[0].equalsIgnoreCase("cancel")) {
            pending.remove(player.getUniqueId());
            player.sendMessage(color("&eAutenticação cancelada."));
            return true;
        }
        if (args[0].equalsIgnoreCase("login") && args.length == 2) {
            UUID id = player.getUniqueId();
            if (authenticated.contains(id)) {
                player.sendMessage(color("&aSua conta já está autenticada nesta sessão."));
                return true;
            }
            String username = args[1];
            if (!username.matches("[A-Za-z0-9_]{3,16}")) {
                player.sendMessage(color("&cNome de usuário inválido."));
                return true;
            }
            long timeout = Math.max(15L, getConfig().getLong("login-timeout-seconds", 60L));
            pending.put(id, new PendingLogin(username, System.currentTimeMillis() + timeout * 1000L));
            player.sendMessage(color("&eDigite sua senha LunarHavenX na próxima mensagem."));
            player.sendMessage(color("&7A mensagem será interceptada pelo plugin e não será enviada no chat normal."));
            player.sendMessage(color("&7Use /lhx cancel para cancelar."));
            getServer().getScheduler().runTaskLater(this, () -> {
                PendingLogin current = pending.get(id);
                if (current != null && current.expiresAt <= System.currentTimeMillis()) {
                    pending.remove(id);
                    Player online = getServer().getPlayer(id);
                    if (online != null) online.sendMessage(color("&cTempo esgotado. Tente /lhx login <usuario> novamente."));
                }
            }, timeout * 20L);
            return true;
        }
        player.sendMessage(color("&eUso: /lhx login <usuario>, /lhx status, /lhx cancel ou /lhx identity <on|off>"));
        return true;
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onChat(AsyncPlayerChatEvent event) {
        UUID id = event.getPlayer().getUniqueId();
        PendingLogin login = pending.get(id);
        if (login == null && !authenticating.contains(id)) return;
        event.setCancelled(true);
        if (authenticating.contains(id)) return;

        String password = event.getMessage();
        pending.remove(id);
        if (System.currentTimeMillis() > login.expiresAt || password.isEmpty() || password.length() > 128) {
            UUID playerId = id;
            getServer().getScheduler().runTask(this, () -> {
                Player player = getServer().getPlayer(playerId);
                if (player != null) player.sendMessage(color("&cTempo esgotado ou senha inválida. Use /lhx login <usuario>."));
            });
            return;
        }
        authenticating.add(id);
        String username = login.username;
        getServer().getScheduler().runTaskAsynchronously(this, () -> authenticate(id, username, password));
    }

    private void authenticate(UUID playerId, String username, String password) {
        boolean success = false;
        String reason = "Authentication failed";
        try {
            String apiRoot = getConfig().getString("api-root", "").trim();
            URI root = URI.create(apiRoot.endsWith("/") ? apiRoot : apiRoot + "/");
            String scheme = root.getScheme();
            if (!"https".equalsIgnoreCase(scheme)
                    && !("http".equalsIgnoreCase(scheme)
                    && ("localhost".equalsIgnoreCase(root.getHost()) || "127.0.0.1".equals(root.getHost())))) {
                throw new IllegalStateException("The account API must use HTTPS.");
            }
            JsonObject requestBody = new JsonObject();
            requestBody.addProperty("username", username);
            requestBody.addProperty("password", password);
            requestBody.addProperty("agent", "Minecraft");
            requestBody.addProperty("clientToken", UUID.randomUUID().toString());
            HttpRequest request = HttpRequest.newBuilder(root.resolve("authserver/authenticate"))
                    .timeout(Duration.ofSeconds(12))
                    .header("Content-Type", "application/json")
                    .header("Accept", "application/json")
                    .POST(HttpRequest.BodyPublishers.ofString(requestBody.toString(), StandardCharsets.UTF_8))
                    .build();
            HttpResponse<String> response = http.send(request, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
            if (response.statusCode() == 200) {
                JsonObject json = JsonParser.parseString(response.body()).getAsJsonObject();
                JsonObject profile = json.getAsJsonObject("selectedProfile");
                String profileName = profile.get("name").getAsString();
                if (profileName.equalsIgnoreCase(username)) {
                    // O nome do perfil precisa coincidir com o nick que entrou no servidor.
                    success = true;
                } else reason = "Account profile name does not match";
            } else {
                reason = "Account API returned HTTP " + response.statusCode();
            }
        } catch (Exception ex) {
            reason = ex.getClass().getSimpleName() + ": " + ex.getMessage();
            getLogger().warning("Falha de autenticação para " + username + " (" + ex.getClass().getSimpleName() + ").");
        } finally {
            // Não registrar nem persistir a senha recebida.
            password = null;
        }

        final boolean authenticatedResult = success;
        final String failureReason = reason;
        getServer().getScheduler().runTask(this, () -> {
            authenticating.remove(playerId);
            Player player = getServer().getPlayer(playerId);
            if (player == null) return;
            if (authenticatedResult && player.getName().equalsIgnoreCase(username)) {
                authenticated.add(playerId);
                player.sendMessage(color("&aConta LunarHavenX autenticada. Bom jogo!"));
                if (identityManager != null) identityManager.applySkin(player, username);
            } else {
                player.sendMessage(color("&cNão foi possível autenticar. Confira usuário e senha e tente novamente."));
                getLogger().fine("Autenticação recusada para " + username + ": " + failureReason);
            }
        });
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent event) {
        Player player = event.getPlayer();
        authenticated.remove(player.getUniqueId());
        player.sendMessage(color("&6LunarHavenX &7- este servidor exige autenticação da sua conta."));
        player.sendMessage(color("&e/lhx login <usuario>"));
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        UUID id = event.getPlayer().getUniqueId();
        pending.remove(id);
        authenticating.remove(id);
        authenticated.remove(id);
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onMove(PlayerMoveEvent event) {
        if (authenticated.contains(event.getPlayer().getUniqueId())) return;
        Location from = event.getFrom();
        Location to = event.getTo();
        if (to != null && (from.getBlockX() != to.getBlockX()
                || from.getBlockY() != to.getBlockY()
                || from.getBlockZ() != to.getBlockZ())) event.setTo(from);
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onCommandPreprocess(PlayerCommandPreprocessEvent event) {
        if (authenticated.contains(event.getPlayer().getUniqueId())) return;
        String message = event.getMessage().toLowerCase();
        if (!message.equals("/lhx") && !message.startsWith("/lhx ")
                && !message.equals("/lunarhavenx") && !message.startsWith("/lunarhavenx ")) {
            event.setCancelled(true);
            event.getPlayer().sendMessage(color("&eAutentique-se primeiro: /lhx login <usuario>"));
        }
    }

    @EventHandler public void onInteract(PlayerInteractEvent e) { if (!authenticated.contains(e.getPlayer().getUniqueId())) e.setCancelled(true); }
    @EventHandler public void onBreak(BlockBreakEvent e) { if (!authenticated.contains(e.getPlayer().getUniqueId())) e.setCancelled(true); }
    @EventHandler public void onPlace(BlockPlaceEvent e) { if (!authenticated.contains(e.getPlayer().getUniqueId())) e.setCancelled(true); }
    @EventHandler public void onDrop(PlayerDropItemEvent e) { if (!authenticated.contains(e.getPlayer().getUniqueId())) e.setCancelled(true); }
    @EventHandler public void onInventory(InventoryClickEvent e) { if (e.getWhoClicked() instanceof Player p && !authenticated.contains(p.getUniqueId())) e.setCancelled(true); }
    @EventHandler public void onDamage(EntityDamageEvent e) { if (e.getEntity() instanceof Player p && !authenticated.contains(p.getUniqueId())) e.setCancelled(true); }

    private static String color(String text) { return ChatColor.translateAlternateColorCodes('&', text); }

    private static final class PendingLogin {
        private final String username;
        private final long expiresAt;
        private PendingLogin(String username, long expiresAt) {
            this.username = username;
            this.expiresAt = expiresAt;
        }
    }
}
