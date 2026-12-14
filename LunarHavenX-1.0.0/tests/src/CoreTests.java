import com.lunarhavenx.launcher.core.*;
import com.lunarhavenx.launcher.core.auth.Account;
import java.nio.file.*;
import java.util.*;

/** Testes offline da lógica pura do núcleo (sem rede). Saída ≠ 0 se algo falhar. */
public class CoreTests {
    static int failures = 0, passed = 0;

    static void check(boolean ok, String name) {
        if (ok) { passed++; System.out.println("  ok   " + name); }
        else { failures++; System.out.println("  FAIL " + name); }
    }

    static void eq(Object a, Object b, String name) {
        check(Objects.equals(a, b), name + (Objects.equals(a, b) ? "" : "  (obtido=" + a + ", esperado=" + b + ")"));
    }

    public static void main(String[] args) throws Exception {
        System.out.println("Json");
        Object j = Json.parse("{\"a\":[1,2.5,true,null,\"x\\n\\u00e9\"],\"b\":{\"c\":\"d\"}}");
        eq(Json.str(j, "b", "c"), "d", "path aninhado");
        eq(Json.list(Json.path(j, "a")).get(0), 1L, "inteiro vira Long");
        eq(Json.list(Json.path(j, "a")).get(4), "x\né", "escapes");
        eq(Json.write(Json.parse(Json.write(j))).equals(Json.write(j)), true, "ida e volta");
        boolean threw = false;
        try { Json.parse("{\"a\":1} lixo"); } catch (IllegalArgumentException e) { threw = true; }
        check(threw, "rejeita lixo após o JSON");

        System.out.println("Maven / regras");
        eq(VersionManager.mavenPath("net.minecraft:launchwrapper:1.12", null), "net/minecraft/launchwrapper/1.12/launchwrapper-1.12.jar", "mavenPath simples");
        eq(VersionManager.mavenPath("org.lwjgl.lwjgl:lwjgl-platform:2.9.4-nightly-20150209", "natives-windows"),
                "org/lwjgl/lwjgl/lwjgl-platform/2.9.4-nightly-20150209/lwjgl-platform-2.9.4-nightly-20150209-natives-windows.jar", "mavenPath com classifier");
        String os = Platform.osName();
        String other = os.equals("windows") ? "linux" : "windows";
        List<Object> allowOs = Json.list(Json.parse("[{\"action\":\"allow\",\"os\":{\"name\":\"" + os + "\"}}]"));
        List<Object> allowOther = Json.list(Json.parse("[{\"action\":\"allow\",\"os\":{\"name\":\"" + other + "\"}}]"));
        List<Object> allowAllDenyOs = Json.list(Json.parse("[{\"action\":\"allow\"},{\"action\":\"disallow\",\"os\":{\"name\":\"" + os + "\"}}]"));
        List<Object> feat = Json.list(Json.parse("[{\"action\":\"allow\",\"features\":{\"is_demo_user\":true}}]"));
        check(VersionManager.rulesAllow(null, new HashSet<String>()), "sem regras = permitido");
        check(VersionManager.rulesAllow(allowOs, new HashSet<String>()), "allow para o SO atual");
        check(!VersionManager.rulesAllow(allowOther, new HashSet<String>()), "allow para outro SO = bloqueado");
        check(!VersionManager.rulesAllow(allowAllDenyOs, new HashSet<String>()), "allow geral + disallow do SO atual = bloqueado");
        check(!VersionManager.rulesAllow(feat, new HashSet<String>()), "feature ausente = bloqueado");
        check(VersionManager.rulesAllow(feat, new HashSet<>(Arrays.asList("is_demo_user"))), "feature presente = permitido");

        System.out.println("Java");
        eq(JavaRuntime.parseMajor("openjdk version \"1.8.0_402\""), 8, "Java 1.8.0_402 → 8");
        eq(JavaRuntime.parseMajor("openjdk version \"17.0.10\" 2024-01-16"), 17, "Java 17");
        eq(JavaRuntime.parseMajor("java version \"21\""), 21, "Java 21");
        eq(JavaRuntime.parseMajor("lixo"), -1, "saída desconhecida");

        System.out.println("Merge Forge + vanilla, resolve e comando de lançamento (1.8.9, formato antigo)");
        Path tmp = Files.createTempDirectory("lhx-test");
        VersionManager vm = new VersionManager(tmp);
        Path vdir = tmp.resolve("versions/1.8.9");
        Files.createDirectories(vdir);
        Files.write(vdir.resolve("1.8.9.json"), ("{\"id\":\"1.8.9\",\"mainClass\":\"net.minecraft.client.main.Main\","
                + "\"minecraftArguments\":\"--username ${auth_player_name} --version ${version_name}\","
                + "\"assetIndex\":{\"id\":\"1.8\",\"url\":\"x\",\"sha1\":\"y\"},"
                + "\"downloads\":{\"client\":{\"url\":\"u\",\"sha1\":\"s\",\"size\":1}},"
                + "\"libraries\":[{\"name\":\"com.google.guava:guava:17.0\",\"downloads\":{\"artifact\":{\"path\":\"com/google/guava/guava/17.0/guava-17.0.jar\",\"url\":\"u\",\"sha1\":\"a\",\"size\":1}}},"
                + "{\"name\":\"org.lwjgl.lwjgl:lwjgl-platform:2.9.4\",\"natives\":{\"windows\":\"natives-windows\",\"linux\":\"natives-linux\",\"osx\":\"natives-osx\"},"
                + "\"extract\":{\"exclude\":[\"META-INF/\"]},\"downloads\":{\"classifiers\":{\"natives-windows\":{\"path\":\"p/win.jar\",\"url\":\"u\",\"sha1\":\"b\",\"size\":1},"
                + "\"natives-linux\":{\"path\":\"p/lin.jar\",\"url\":\"u\",\"sha1\":\"b\",\"size\":1},\"natives-osx\":{\"path\":\"p/osx.jar\",\"url\":\"u\",\"sha1\":\"b\",\"size\":1}}}}]}").getBytes("UTF-8"));
        Path fdir = tmp.resolve("versions/1.8.9-forge");
        Files.createDirectories(fdir);
        Files.write(fdir.resolve("1.8.9-forge.json"), ("{\"id\":\"1.8.9-forge\",\"inheritsFrom\":\"1.8.9\",\"jar\":\"1.8.9\","
                + "\"mainClass\":\"net.minecraft.launchwrapper.Launch\","
                + "\"minecraftArguments\":\"--username ${auth_player_name} --version ${version_name} --tweakClass net.minecraftforge.fml.common.launcher.FMLTweaker\","
                + "\"libraries\":[{\"name\":\"net.minecraftforge:forge:1.8.9-11.15.1.2318-1.8.9\",\"clientreq\":true},"
                + "{\"name\":\"net.minecraft:launchwrapper:1.12\",\"url\":\"http://files.minecraftforge.net/maven/\",\"clientreq\":true},"
                + "{\"name\":\"com.google.guava:guava:18.0\",\"clientreq\":true},"
                + "{\"name\":\"only.server:lib:1\",\"clientreq\":false}]}").getBytes("UTF-8"));
        Map<String, Object> merged = vm.loadMerged("1.8.9-forge");
        eq(Json.str(merged, "mainClass"), "net.minecraft.launchwrapper.Launch", "mainClass do Forge prevalece");
        eq(Json.str(merged, "_jarId"), "1.8.9", "jar do vanilla");
        VersionManager.Resolved r = vm.resolve(merged, new HashSet<String>());
        eq(r.classpath.size(), 3, "classpath: forge, launchwrapper, guava (sem lib server-only, sem duplicata)");
        check(r.classpath.get(2).name.contains("guava:18.0"), "guava 18 (Forge) vence guava 17 (vanilla)");
        eq(r.natives.size(), 1, "1 lib de natives para o SO atual");
        eq(r.classpath.get(1).url, "https://maven.minecraftforge.net/net/minecraft/launchwrapper/1.12/launchwrapper-1.12.jar", "URL do Forge normalizada para https");

        Account acc = new Account();
        acc.name = "Teste"; acc.uuid = "00000000000000000000000000000001"; acc.accessToken = "SEGREDO123";
        LaunchEngine.Options o = new LaunchEngine.Options();
        o.java = Paths.get("/jre8/bin/java"); o.gameDir = tmp.resolve("game"); o.nativesDir = tmp.resolve("natives");
        o.account = acc; o.ramMb = 3072; o.versionId = "1.8.9-forge";
        o.assets = new VersionManager.AssetInfo();
        o.assets.indexName = "1.8"; o.assets.assetsRoot = tmp.resolve("assets"); o.assets.gameAssets = tmp.resolve("assets");
        List<String> cmd = LaunchEngine.buildCommand(r, o);
        check(cmd.contains("-Xmx3072M"), "RAM aplicada");
        check(cmd.contains("net.minecraft.launchwrapper.Launch"), "mainClass no comando");
        check(cmd.indexOf("-cp") >= 0 && cmd.indexOf("-cp") < cmd.indexOf("net.minecraft.launchwrapper.Launch"), "-cp antes da mainClass");
        check(cmd.contains("--tweakClass") && cmd.contains("net.minecraftforge.fml.common.launcher.FMLTweaker"), "tweakClass do Forge");
        eq(cmd.get(cmd.indexOf("--username") + 1), "Teste", "placeholder auth_player_name");
        check(!LaunchEngine.redact(cmd, acc).contains("SEGREDO123"), "token removido do log");

        System.out.println("Cliente sem Forge (standalone)");
        eq(StandaloneInstaller.versionFromJarName("LunarHavenX-Standalone-0.6.0-alpha.jar"), "0.6.0-alpha", "versão a partir do nome do JAR");
        boolean badName = false;
        try { StandaloneInstaller.versionFromJarName("outro.jar"); } catch (IllegalArgumentException e) { badName = true; }
        check(badName, "rejeita nome de JAR inesperado");
        Map<String, Object> sj = StandaloneInstaller.buildVersionJson("--username ${auth_player_name} --version ${version_name}", "0.6.0-alpha");
        Path sdir = tmp.resolve("versions/" + StandaloneInstaller.VERSION_ID);
        Files.createDirectories(sdir);
        Files.write(sdir.resolve(StandaloneInstaller.VERSION_ID + ".json"), Json.write(sj).getBytes("UTF-8"));
        Path cjar = tmp.resolve("libraries/com/lunarhavenx/client/0.6.0-alpha/client-0.6.0-alpha.jar");
        Files.createDirectories(cjar.getParent());
        Files.write(cjar, new byte[]{1});
        Map<String, Object> smerged = vm.loadMerged(StandaloneInstaller.VERSION_ID);
        eq(Json.str(smerged, "_jarId"), "1.8.9", "usa o JAR do Minecraft 1.8.9");
        VersionManager.Resolved sr = vm.resolve(smerged, new HashSet<String>());
        boolean hasLw = false, hasClient = false, hasForge = false;
        for (VersionManager.Lib l : sr.classpath) {
            if (l.name.startsWith("net.minecraft:launchwrapper:")) hasLw = true;
            if (l.name.equals("com.lunarhavenx:client:0.6.0-alpha")) hasClient = true;
            if (l.name.toLowerCase().contains("forge")) hasForge = true;
        }
        check(hasLw && hasClient, "classpath tem launchwrapper e o cliente");
        check(!hasForge, "classpath sem Forge");
        VersionManager.Lib clientLib = null;
        for (VersionManager.Lib l : sr.classpath) if (l.name.equals("com.lunarhavenx:client:0.6.0-alpha")) clientLib = l;
        eq(clientLib.file, cjar, "JAR do cliente em libraries/");
        check(clientLib.sha1 == null, "cliente local: sem SHA-1 exigido");
        o.versionId = StandaloneInstaller.VERSION_ID;
        List<String> scmd = LaunchEngine.buildCommand(sr, o);
        check(scmd.contains("net.minecraft.launchwrapper.Launch"), "inicia pelo LaunchWrapper");
        int tc = scmd.indexOf("--tweakClass");
        check(tc > 0 && StandaloneInstaller.TWEAK_CLASS.equals(scmd.get(tc + 1)), "--tweakClass aponta para o tweaker do cliente");
        check(!scmd.toString().contains("FMLTweaker"), "comando sem FMLTweaker");
        eq(scmd.get(scmd.indexOf("--version") + 1), "LunarHavenX-1.8.9", "version_name = id da versão");

        System.out.println("Config");
        LauncherConfig c = new LauncherConfig(tmp);
        c.ramMb = 4096; c.msClientId = "abc"; c.save();
        LauncherConfig c2 = LauncherConfig.load(tmp);
        eq(c2.ramMb, 4096, "config persiste RAM");
        check(c2.standalone, "modo standalone é o padrão");
        c2.standalone = false; c2.save();
        check(!LauncherConfig.load(tmp).standalone, "standalone persiste");
        java.util.List<String> mirrors = VersionManager.urlCandidates("https://repo1.maven.org/maven2/org/ow2/asm/asm-all/5.0.3/asm-all-5.0.3.jar");
        check(mirrors.size() == 3 && mirrors.get(1).startsWith("https://repo.maven.apache.org/maven2/org/ow2/asm/"), "Maven Central tem espelhos de reserva");
        check(VersionManager.urlCandidates("https://libraries.minecraft.net/x.jar").size() == 1, "outras URLs não têm espelho");

        System.out.println("\n" + passed + " ok, " + failures + " falhas");
        System.exit(failures == 0 ? 0 : 1);
    }
}
