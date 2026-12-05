package com.lunarhavenx.auth;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;

import javax.imageio.ImageIO;
import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.PBEKeySpec;
import java.awt.image.BufferedImage;
import java.io.*;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.nio.file.attribute.PosixFilePermissions;
import java.security.*;
import java.security.spec.*;
import java.sql.*;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Executors;

/**
 * Development-grade LunarHavenX Yggdrasil-compatible account/session service.
 * Put behind HTTPS and complete the deployment checklist before public use.
 */
public final class ServerAuthApplication {
    private static final ObjectMapper JSON = new ObjectMapper();
    private static final String ROOT = env("LHX_API_ROOT", "http://localhost:8787/api/yggdrasil/");
    private static final String PUBLIC_ORIGIN = env("LHX_PUBLIC_ORIGIN", "http://localhost:8787");
    private static final Path DATA = Paths.get(env("LHX_DATA_DIR", "data")).toAbsolutePath();
    private static final Path SKINS = DATA.resolve("skins");
    private static final Path DB = DATA.resolve("accounts.sqlite");
    private static final Map<String, Deque<Long>> ATTEMPTS = new ConcurrentHashMap<>();
    private static final SecureRandom RANDOM = new SecureRandom();
    private static KeyPair signingKey;
    private static final long TOKEN_TTL_SECONDS = 24 * 60 * 60L;

    private ServerAuthApplication() { }

    public static void main(String[] args) throws Exception {
        Files.createDirectories(SKINS);
        initializeDatabase();
        signingKey = loadOrCreateKeyPair();
        int port = Integer.parseInt(env("PORT", "8787"));
        HttpServer server = HttpServer.create(new InetSocketAddress("0.0.0.0", port), 64);
        server.createContext("/", ServerAuthApplication::handle);
        server.setExecutor(Executors.newFixedThreadPool(Math.max(4, Runtime.getRuntime().availableProcessors())));
        server.start();
        System.out.println("LunarHavenX account API listening on port " + port);
        System.out.println("Development mode only until HTTPS, email verification, backups and monitoring are configured.");
    }

    private static void handle(HttpExchange x) throws IOException {
        try {
            String path = x.getRequestURI().getPath();
            String method = x.getRequestMethod();
            if ("GET".equals(method) && "/health".equals(path)) { send(x, 200, Map.of("status", "ok")); return; }
            if ("GET".equals(method) && ("/".equals(path) || "/api/yggdrasil".equals(path) || "/api/yggdrasil/".equals(path))) { metadata(x); return; }
            if ("POST".equals(method) && "/account/register".equals(path)) { register(x); return; }
            if ("POST".equals(method) && "/account/skin".equals(path)) { uploadSkin(x); return; }
            if ("POST".equals(method) && "/api/yggdrasil/authserver/authenticate".equals(path)) { authenticate(x); return; }
            if ("POST".equals(method) && "/api/yggdrasil/authserver/refresh".equals(path)) { refresh(x); return; }
            if ("POST".equals(method) && "/api/yggdrasil/authserver/validate".equals(path)) { validate(x); return; }
            if ("POST".equals(method) && "/api/yggdrasil/authserver/invalidate".equals(path)) { invalidate(x); return; }
            if ("POST".equals(method) && "/api/yggdrasil/sessionserver/session/minecraft/join".equals(path)) { join(x); return; }
            if ("GET".equals(method) && "/api/yggdrasil/sessionserver/session/minecraft/hasJoined".equals(path)) { hasJoined(x); return; }
            if ("GET".equals(method) && path.startsWith("/api/yggdrasil/sessionserver/session/minecraft/profile/")) { profile(x, path.substring(path.lastIndexOf('/') + 1)); return; }
            if ("POST".equals(method) && "/api/yggdrasil/api/profiles/minecraft".equals(path)) { profilesByName(x); return; }
            if ("GET".equals(method) && path.startsWith("/textures/") && path.endsWith(".png")) { serveSkin(x, path.substring(9, path.length() - 4)); return; }
            send(x, 404, error("NotFound", "Endpoint not found."));
        } catch (IllegalArgumentException e) {
            send(x, 400, error("IllegalArgumentException", safeMessage(e)));
        } catch (Exception e) {
            e.printStackTrace(System.err);
            send(x, 500, error("InternalError", "The account service could not complete the request."));
        } finally {
            x.close();
        }
    }

    private static void metadata(HttpExchange x) throws Exception {
        String publicKey = Base64.getEncoder().encodeToString(signingKey.getPublic().getEncoded());
        send(x, 200, Map.of(
                "meta", Map.of("serverName", "LunarHavenX Accounts", "implementationName", "LunarHavenX Auth", "implementationVersion", "0.1.0"),
                "skinDomains", List.of(new java.net.URI(PUBLIC_ORIGIN).getHost()),
                "signaturePublickey", "-----BEGIN PUBLIC KEY-----\n" + Base64.getMimeEncoder(64, new byte[]{'\n'}).encodeToString(signingKey.getPublic().getEncoded()) + "\n-----END PUBLIC KEY-----",
                "apiRoot", ROOT
        ));
    }

    private static void register(HttpExchange x) throws Exception {
        Map<String,Object> b = body(x);
        String name = required(b, "username").trim();
        String email = required(b, "email").trim().toLowerCase(Locale.ROOT);
        String password = required(b, "password");
        if (!name.matches("[A-Za-z0-9_]{3,16}")) throw new IllegalArgumentException("Username must be 3–16 letters, numbers or underscores.");
        if (!email.matches("^[^\\s@]+@[^\\s@]+\\.[^\\s@]+$")) throw new IllegalArgumentException("A valid email is required.");
        if (password.length() < 12 || password.length() > 128) throw new IllegalArgumentException("Password must contain 12–128 characters.");
        if (!rateLimit("register:" + clientIp(x), 5, 3600)) { send(x, 429, error("TooManyRequests", "Try again later.")); return; }
        String uuid = UUID.randomUUID().toString().replace("-", "");
        byte[] salt = new byte[16]; RANDOM.nextBytes(salt);
        String hash = passwordHash(password, salt);
        try (Connection c = connect(); PreparedStatement p = c.prepareStatement("INSERT INTO accounts(username,email,password_salt,password_hash,profile_uuid,created_at) VALUES(?,?,?,?,?,?)")) {
            p.setString(1, name); p.setString(2, email); p.setString(3, Base64.getEncoder().encodeToString(salt)); p.setString(4, hash); p.setString(5, uuid); p.setLong(6, now());
            p.executeUpdate();
        } catch (SQLException e) {
            send(x, 409, error("Conflict", "Username or email is already registered.")); return;
        }
        send(x, 201, Map.of("username", name, "uuid", uuid, "message", "Account created. Email verification must be enabled before public launch."));
    }

    private static void authenticate(HttpExchange x) throws Exception {
        Map<String,Object> b = body(x);
        String login = required(b, "username").trim();
        if (!rateLimit("login:" + login.toLowerCase(Locale.ROOT), 6, 600)) { send(x, 429, error("TooManyRequests", "Too many login attempts. Try again later.")); return; }
        String password = required(b, "password");
        Map<String,Object> account = account(login);
        if (account == null || !constantTimeEquals((String)account.get("password_hash"), passwordHash(password, Base64.getDecoder().decode((String)account.get("password_salt"))))) {
            send(x, 403, error("ForbiddenOperationException", "Invalid credentials.")); return;
        }
        String token = randomToken();
        String clientToken = Objects.toString(b.get("clientToken"), randomToken());
        long expires = now() + TOKEN_TTL_SECONDS;
        try (Connection c = connect(); PreparedStatement p = c.prepareStatement("INSERT INTO tokens(token_hash,account_id,client_token,expires_at) VALUES(?,?,?,?)")) {
            p.setString(1, sha256(token)); p.setLong(2, (Long)account.get("id")); p.setString(3, clientToken); p.setLong(4, expires); p.executeUpdate();
        }
        Map<String,Object> profile = profileMap((String)account.get("profile_uuid"), (String)account.get("username"), false);
        send(x, 200, Map.of("accessToken", token, "clientToken", clientToken, "availableProfiles", List.of(profile), "selectedProfile", profile));
    }

    private static void refresh(HttpExchange x) throws Exception {
        Map<String,Object> b = body(x);
        String oldToken = required(b, "accessToken");
        String oldHash = sha256(oldToken);
        String clientToken = Objects.toString(b.get("clientToken"), "");
        Map<String,Object> row = null;
        try (Connection c = connect(); PreparedStatement p = c.prepareStatement("SELECT t.account_id,t.client_token,a.profile_uuid,a.username FROM tokens t JOIN accounts a ON a.id=t.account_id WHERE t.token_hash=?")) {
            p.setString(1, oldHash);
            try (ResultSet rs = p.executeQuery()) {
                if (rs.next()) row = Map.of("account_id",rs.getLong(1),"client_token",rs.getString(2),"profile_uuid",rs.getString(3),"username",rs.getString(4));
            }
        }
        if (row == null || (!clientToken.isEmpty() && !clientToken.equals(row.get("client_token")))) {
            send(x, 403, error("ForbiddenOperationException", "Invalid token.")); return;
        }
        String selected = b.containsKey("selectedProfile") ? Objects.toString(((Map<?,?>)b.get("selectedProfile")).get("id"), "") : (String)row.get("profile_uuid");
        if (!selected.replace("-", "").equals(row.get("profile_uuid"))) {
            send(x, 403, error("ForbiddenOperationException", "Profile does not belong to this account.")); return;
        }
        String fresh = randomToken();
        try (Connection c = connect(); PreparedStatement del = c.prepareStatement("DELETE FROM tokens WHERE token_hash=?"); PreparedStatement ins = c.prepareStatement("INSERT INTO tokens(token_hash,account_id,client_token,expires_at) VALUES(?,?,?,?)")) {
            c.setAutoCommit(false);
            del.setString(1, oldHash); del.executeUpdate();
            ins.setString(1, sha256(fresh)); ins.setLong(2, (Long)row.get("account_id")); ins.setString(3, (String)row.get("client_token")); ins.setLong(4, now()+TOKEN_TTL_SECONDS); ins.executeUpdate();
            c.commit();
        }
        Map<String,Object> profile = profileMap((String)row.get("profile_uuid"), (String)row.get("username"), false);
        send(x, 200, Map.of("accessToken",fresh,"clientToken",row.get("client_token"),"selectedProfile",profile));
    }

    private static void validate(HttpExchange x) throws Exception {
        Map<String,Object> b = body(x);
        Map<String,Object> token = token(required(b, "accessToken"));
        if (token == null || (b.containsKey("clientToken") && !Objects.equals(b.get("clientToken"), token.get("client_token")))) { send(x, 403, error("ForbiddenOperationException", "Invalid token.")); return; }
        sendEmpty(x, 204);
    }

    private static void invalidate(HttpExchange x) throws Exception {
        Map<String,Object> b = body(x);
        try (Connection c = connect(); PreparedStatement p = c.prepareStatement("DELETE FROM tokens WHERE token_hash=?")) {
            p.setString(1, sha256(required(b, "accessToken"))); p.executeUpdate();
        }
        sendEmpty(x, 204);
    }

    private static void join(HttpExchange x) throws Exception {
        Map<String,Object> b = body(x);
        Map<String,Object> t = token(required(b, "accessToken"));
        String uuid = required(b, "selectedProfile").replace("-", "");
        String serverId = required(b, "serverId");
        if (t == null || !Objects.equals(uuid, t.get("profile_uuid"))) { send(x, 403, error("ForbiddenOperationException", "Invalid session.")); return; }
        try (Connection c = connect(); PreparedStatement p = c.prepareStatement("INSERT OR REPLACE INTO joins(server_id,token_hash,client_ip,expires_at) VALUES(?,?,?,?)")) {
            p.setString(1, serverId); p.setString(2, sha256(required(b, "accessToken"))); p.setString(3, clientIp(x)); p.setLong(4, now() + 45); p.executeUpdate();
        }
        sendEmpty(x, 204);
    }

    private static void hasJoined(HttpExchange x) throws Exception {
        String username = x.getRequestURI().getQuery() == null ? null : query(x, "username");
        String serverId = query(x, "serverId");
        if (username == null || serverId == null) { sendEmpty(x, 204); return; }
        Map<String,Object> row = null;
        try (Connection c = connect(); PreparedStatement p = c.prepareStatement("SELECT a.profile_uuid,a.username,j.client_ip FROM joins j JOIN tokens t ON t.token_hash=j.token_hash JOIN accounts a ON a.id=t.account_id WHERE j.server_id=? AND j.expires_at>?")) {
            p.setString(1, serverId); p.setLong(2, now());
            try (ResultSet rs = p.executeQuery()) { if (rs.next()) row = Map.of("uuid",rs.getString(1),"name",rs.getString(2),"ip",rs.getString(3)); }
        }
        if (row == null || !username.equalsIgnoreCase((String)row.get("name"))) { sendEmpty(x, 204); return; }
        String requestedIp = query(x, "ip");
        if (requestedIp != null && !requestedIp.equals(row.get("ip"))) { sendEmpty(x, 204); return; }
        send(x, 200, profileMap((String)row.get("uuid"), (String)row.get("name"), true));
    }

    private static void profile(HttpExchange x, String uuid) throws Exception {
        Map<String,Object> a = accountByUuid(uuid);
        if (a == null) { sendEmpty(x, 204); return; }
        boolean unsigned = !"false".equalsIgnoreCase(query(x, "unsigned"));
        send(x, 200, profileMap((String)a.get("profile_uuid"), (String)a.get("username"), !unsigned));
    }

    private static void profilesByName(HttpExchange x) throws Exception {
        List<String> names = JSON.readValue(x.getRequestBody(), new TypeReference<List<String>>() {});
        List<Map<String,Object>> out = new ArrayList<>();
        if (names != null) for (String name : names.subList(0, Math.min(100, names.size()))) {
            Map<String,Object> a = account(name);
            if (a != null) out.add(profileMap((String)a.get("profile_uuid"), (String)a.get("username"), false));
        }
        send(x, 200, out);
    }

    private static void uploadSkin(HttpExchange x) throws Exception {
        Map<String,Object> b = body(x);
        Map<String,Object> t = bearerToken(x);
        if (t == null) { send(x, 401, error("Unauthorized", "A valid LunarHavenX access token is required.")); return; }
        String encoded = required(b, "skinBase64");
        if (encoded.length() > 1_500_000) throw new IllegalArgumentException("Skin file is too large.");
        byte[] png;
        try { png = Base64.getDecoder().decode(encoded); } catch (IllegalArgumentException e) { throw new IllegalArgumentException("skinBase64 must be valid Base64 PNG data."); }
        if (png.length > 1_000_000) throw new IllegalArgumentException("Skin file is too large.");
        BufferedImage image = ImageIO.read(new ByteArrayInputStream(png));
        if (image == null || !((image.getWidth() == 64 && image.getHeight() == 64) || (image.getWidth() == 64 && image.getHeight() == 32))) throw new IllegalArgumentException("Skin must be a PNG image sized 64x64 or 64x32.");
        String uuid = (String)t.get("profile_uuid");
        Files.write(SKINS.resolve(uuid + ".png"), png, StandardOpenOption.CREATE, StandardOpenOption.TRUNCATE_EXISTING);
        send(x, 200, Map.of("status", "skin_saved", "profileId", uuid));
    }

    private static void serveSkin(HttpExchange x, String uuid) throws Exception {
        if (!uuid.matches("[a-fA-F0-9]{32}")) { sendEmpty(x, 404); return; }
        Path file = SKINS.resolve(uuid + ".png");
        if (!Files.isRegularFile(file)) { sendEmpty(x, 404); return; }
        byte[] bytes = Files.readAllBytes(file);
        x.getResponseHeaders().set("Content-Type", "image/png");
        x.getResponseHeaders().set("Cache-Control", "public, max-age=300");
        x.sendResponseHeaders(200, bytes.length);
        x.getResponseBody().write(bytes);
    }

    private static Map<String,Object> profileMap(String uuid, String name, boolean signed) throws Exception {
        String id = uuid.replace("-", "");
        Map<String,Object> profile = new LinkedHashMap<>();
        profile.put("id", id); profile.put("name", name);
        Path skin = SKINS.resolve(id + ".png");
        if (Files.isRegularFile(skin)) {
            Map<String,Object> textures = new LinkedHashMap<>();
            textures.put("timestamp", System.currentTimeMillis());
            textures.put("profileId", id); textures.put("profileName", name);
            textures.put("textures", Map.of("SKIN", Map.of("url", PUBLIC_ORIGIN + "/textures/" + id + ".png")));
            String value = Base64.getEncoder().encodeToString(JSON.writeValueAsBytes(textures));
            Map<String,Object> property = new LinkedHashMap<>(); property.put("name", "textures"); property.put("value", value);
            if (signed) property.put("signature", sign(value));
            profile.put("properties", List.of(property));
        } else profile.put("properties", List.of());
        return profile;
    }

    private static void initializeDatabase() throws Exception {
        try (Connection c = connect(); Statement s = c.createStatement()) {
            s.execute("CREATE TABLE IF NOT EXISTS accounts(id INTEGER PRIMARY KEY AUTOINCREMENT, username TEXT NOT NULL COLLATE NOCASE UNIQUE, email TEXT NOT NULL COLLATE NOCASE UNIQUE, password_salt TEXT NOT NULL, password_hash TEXT NOT NULL, profile_uuid TEXT NOT NULL UNIQUE, created_at INTEGER NOT NULL)");
            s.execute("CREATE TABLE IF NOT EXISTS tokens(token_hash TEXT PRIMARY KEY, account_id INTEGER NOT NULL, client_token TEXT NOT NULL, expires_at INTEGER NOT NULL, FOREIGN KEY(account_id) REFERENCES accounts(id) ON DELETE CASCADE)");
            s.execute("CREATE TABLE IF NOT EXISTS joins(server_id TEXT PRIMARY KEY, token_hash TEXT NOT NULL, client_ip TEXT NOT NULL, expires_at INTEGER NOT NULL)");
        }
    }

    private static Connection connect() throws SQLException { return DriverManager.getConnection("jdbc:sqlite:" + DB); }
    private static Map<String,Object> account(String login) throws Exception {
        try (Connection c=connect(); PreparedStatement p=c.prepareStatement("SELECT * FROM accounts WHERE username=? COLLATE NOCASE OR email=? COLLATE NOCASE")) {
            p.setString(1,login); p.setString(2,login);
            try(ResultSet r=p.executeQuery()){ if(!r.next()) return null; return accountRow(r); }
        }
    }
    private static Map<String,Object> accountByUuid(String uuid) throws Exception {
        try(Connection c=connect(); PreparedStatement p=c.prepareStatement("SELECT * FROM accounts WHERE profile_uuid=?")) {
            p.setString(1,uuid.replace("-",""));
            try(ResultSet r=p.executeQuery()){ if(!r.next()) return null; return accountRow(r); }
        }
    }
    private static Map<String,Object> accountRow(ResultSet r) throws Exception {
        Map<String,Object> m=new HashMap<>(); m.put("id",r.getLong("id")); m.put("username",r.getString("username")); m.put("password_salt",r.getString("password_salt")); m.put("password_hash",r.getString("password_hash")); m.put("profile_uuid",r.getString("profile_uuid")); return m;
    }
    private static Map<String,Object> token(String raw) throws Exception {
        try(Connection c=connect(); PreparedStatement p=c.prepareStatement("SELECT t.*,a.profile_uuid FROM tokens t JOIN accounts a ON a.id=t.account_id WHERE t.token_hash=? AND t.expires_at>?")) {
            p.setString(1,sha256(raw)); p.setLong(2,now());
            try(ResultSet r=p.executeQuery()){ if(!r.next()) return null; return Map.of("client_token",r.getString("client_token"),"profile_uuid",r.getString("profile_uuid")); }
        }
    }
    private static Map<String,Object> bearerToken(HttpExchange x) throws Exception {
        String auth=x.getRequestHeaders().getFirst("Authorization");
        if(auth==null || !auth.startsWith("Bearer ")) return null;
        return token(auth.substring(7).trim());
    }
    private static KeyPair loadOrCreateKeyPair() throws Exception {
        Path priv=DATA.resolve("textures-signing.pk8"), pub=DATA.resolve("textures-signing.pub");
        KeyFactory f=KeyFactory.getInstance("RSA");
        if(Files.exists(priv)&&Files.exists(pub)) return new KeyPair(f.generatePublic(new X509EncodedKeySpec(Files.readAllBytes(pub))),f.generatePrivate(new PKCS8EncodedKeySpec(Files.readAllBytes(priv))));
        KeyPairGenerator g=KeyPairGenerator.getInstance("RSA"); g.initialize(2048); KeyPair kp=g.generateKeyPair();
        Files.write(priv,kp.getPrivate().getEncoded(),StandardOpenOption.CREATE_NEW); Files.write(pub,kp.getPublic().getEncoded(),StandardOpenOption.CREATE_NEW);
        try { Files.setPosixFilePermissions(priv, PosixFilePermissions.fromString("rw-------")); } catch(Exception ignored) { }
        return kp;
    }
    private static String sign(String value) throws Exception { Signature s=Signature.getInstance("SHA1withRSA"); s.initSign(signingKey.getPrivate()); s.update(value.getBytes(StandardCharsets.UTF_8)); return Base64.getEncoder().encodeToString(s.sign()); }
    private static String passwordHash(String password, byte[] salt) throws Exception {
        PBEKeySpec spec=new PBEKeySpec(password.toCharArray(),salt,310000,256);
        try { return Base64.getEncoder().encodeToString(SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).getEncoded()); } finally { spec.clearPassword(); }
    }
    private static boolean constantTimeEquals(String a,String b) { return a!=null&&b!=null&&MessageDigest.isEqual(a.getBytes(StandardCharsets.UTF_8),b.getBytes(StandardCharsets.UTF_8)); }
    private static String sha256(String s) throws Exception { return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(s.getBytes(StandardCharsets.UTF_8))); }
    private static String randomToken() { byte[] b=new byte[32]; RANDOM.nextBytes(b); return Base64.getUrlEncoder().withoutPadding().encodeToString(b); }
    private static long now(){return System.currentTimeMillis()/1000L;}
    private static boolean rateLimit(String key,int max,long window) {
        long n=now(); Deque<Long> q=ATTEMPTS.computeIfAbsent(key,k->new ArrayDeque<>());
        synchronized(q){ while(!q.isEmpty()&&q.peekFirst()<n-window)q.removeFirst(); if(q.size()>=max)return false; q.addLast(n); return true; }
    }
    private static Map<String,Object> body(HttpExchange x) throws IOException { return JSON.readValue(x.getRequestBody(),new TypeReference<Map<String,Object>>(){}); }
    private static String required(Map<String,Object> b,String k){Object v=b.get(k); if(!(v instanceof String)||((String)v).isBlank())throw new IllegalArgumentException("Missing field: "+k); return (String)v;}
    private static String query(HttpExchange x,String key) {
        String q=x.getRequestURI().getRawQuery(); if(q==null)return null;
        for(String pair:q.split("&")){String[] p=pair.split("=",2); if(p.length==2&&java.net.URLDecoder.decode(p[0],StandardCharsets.UTF_8).equals(key))return java.net.URLDecoder.decode(p[1],StandardCharsets.UTF_8);}
        return null;
    }
    private static String clientIp(HttpExchange x){return x.getRemoteAddress().getAddress().getHostAddress();}
    private static void send(HttpExchange x,int status,Object value)throws IOException {
        byte[] data=JSON.writeValueAsBytes(value); x.getResponseHeaders().set("Content-Type","application/json; charset=utf-8"); x.getResponseHeaders().set("Cache-Control","no-store"); x.sendResponseHeaders(status,data.length); x.getResponseBody().write(data);
    }
    private static void sendEmpty(HttpExchange x,int status)throws IOException{x.sendResponseHeaders(status,-1);}
    private static Map<String,String> error(String type,String message){return Map.of("error",type,"errorMessage",message);}
    private static String safeMessage(Exception e){return e.getMessage()==null?"Invalid request.":e.getMessage();}
    private static String env(String key,String fallback){String v=System.getenv(key);return v==null||v.isBlank()?fallback:v;}
}
