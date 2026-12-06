import com.lunarhavenx.launcher.core.*;
import com.lunarhavenx.client.core.*;
import com.lunarhavenx.legacy.LegacyPvpSnapshot;
import com.lunarhavenx.legacy.LegacyBridgeCodec;
import com.lunarhavenx.legacy.LegacyBridgeChannel;
import com.lunarhavenx.legacy.LegacyHudLayout;
import com.lunarhavenx.legacy.LegacyHudLayoutStore;
import com.lunarhavenx.legacy.LegacyHudEditorController;
import com.lunarhavenx.legacy.LegacyBootstrapTransformer;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.MethodVisitor;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.MethodNode;
import org.objectweb.asm.tree.MethodInsnNode;
import com.lunarhavenx.launcher.core.auth.Account;
import com.lunarhavenx.launcher.core.auth.OfflineAuth;
import com.lunarhavenx.launcher.core.auth.AccountStore;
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
        System.out.println("Desempenho adaptativo");
        com.lunarhavenx.legacy.AdaptivePerformanceAdvisor advisor =
                new com.lunarhavenx.legacy.AdaptivePerformanceAdvisor();
        eq(advisor.update(1000000000L, 10, 400L, 40),
                com.lunarhavenx.legacy.AdaptivePerformanceAdvisor.Recommendation.NORMAL,
                "aguarda amostras suficientes");
        eq(advisor.update(2000000000L, 60, 300L, 20),
                com.lunarhavenx.legacy.AdaptivePerformanceAdvisor.Recommendation.NORMAL,
                "não reduz por uma queda isolada");
        eq(advisor.update(6000000000L, 60, 300L, 20),
                com.lunarhavenx.legacy.AdaptivePerformanceAdvisor.Recommendation.NORMAL,
                "mantém janela de degradação");
        eq(advisor.update(7000000000L, 60, 300L, 20),
                com.lunarhavenx.legacy.AdaptivePerformanceAdvisor.Recommendation.REDUCE_VISUALS,
                "recomenda economia após degradação sustentada");
        eq(advisor.update(78000000000L, 60, 180L, 2),
                com.lunarhavenx.legacy.AdaptivePerformanceAdvisor.Recommendation.REDUCE_VISUALS,
                "inicia a janela de estabilidade para recuperar");
        eq(advisor.update(92000000000L, 60, 180L, 2),
                com.lunarhavenx.legacy.AdaptivePerformanceAdvisor.Recommendation.REDUCE_VISUALS,
                "não recupera antes dos 15 segundos estáveis");
        eq(advisor.update(93000000000L, 60, 180L, 2),
                com.lunarhavenx.legacy.AdaptivePerformanceAdvisor.Recommendation.NORMAL,
                "retorna ao normal após 15 segundos de estabilidade");

        System.out.println("Adaptador seguro de configurações gráficas");
        final class FakeGraphicsSettings implements com.lunarhavenx.legacy.LegacyPerformanceSettingsAdapter.SettingsAccess {
            int renderDistance = 12;
            boolean fancyGraphics = true;
            int clouds = 2;
            int particles = 0;
            int ambientOcclusion = 2;
            public int getRenderDistanceChunks() { return renderDistance; }
            public void setRenderDistanceChunks(int value) { renderDistance = value; }
            public boolean isFancyGraphics() { return fancyGraphics; }
            public void setFancyGraphics(boolean value) { fancyGraphics = value; }
            public int getClouds() { return clouds; }
            public void setClouds(int value) { clouds = value; }
            public int getParticleSetting() { return particles; }
            public void setParticleSetting(int value) { particles = value; }
            public int getAmbientOcclusion() { return ambientOcclusion; }
            public void setAmbientOcclusion(int value) { ambientOcclusion = value; }
        }
        FakeGraphicsSettings fakeGraphics = new FakeGraphicsSettings();
        com.lunarhavenx.legacy.LegacyPerformanceSettingsAdapter graphicsAdapter =
                new com.lunarhavenx.legacy.LegacyPerformanceSettingsAdapter();
        eq(graphicsAdapter.applyReduction(fakeGraphics),
                com.lunarhavenx.legacy.LegacyPerformanceSettingsAdapter.ApplyResult.APPLIED,
                "aplica redução visual uma única vez");
        eq(fakeGraphics.renderDistance, 6, "reduz distância de renderização");
        check(!fakeGraphics.fancyGraphics, "desativa gráficos sofisticados");
        eq(fakeGraphics.clouds, 0, "desativa nuvens");
        eq(fakeGraphics.particles, 1, "reduz partículas sem forçar o mínimo");
        eq(fakeGraphics.ambientOcclusion, 0, "desativa oclusão ambiente");
        eq(graphicsAdapter.applyReduction(fakeGraphics),
                com.lunarhavenx.legacy.LegacyPerformanceSettingsAdapter.ApplyResult.ALREADY_ACTIVE,
                "não reaplica ajustes a cada quadro");
        fakeGraphics.clouds = 2; // alteração manual do jogador durante o modo econômico
        eq(graphicsAdapter.restoreOriginal(fakeGraphics), 4,
                "restaura somente as quatro opções ainda controladas pelo adaptador");
        eq(fakeGraphics.renderDistance, 12, "restaura distância original");
        check(fakeGraphics.fancyGraphics, "restaura gráficos sofisticados");
        eq(fakeGraphics.clouds, 2, "preserva a alteração manual de nuvens");
        eq(fakeGraphics.particles, 0, "restaura partículas originais");
        eq(fakeGraphics.ambientOcclusion, 2, "restaura oclusão ambiente");
        eq(graphicsAdapter.restoreOriginal(fakeGraphics), 0, "restauração repetida não altera configurações");

        System.out.println("Controlador gráfico no thread do jogo");
        final class ThreadCheckedSettings implements com.lunarhavenx.legacy.LegacyPerformanceSettingsAdapter.SettingsAccess {
            int renderDistance = 12, clouds = 2, particles = 0, ambientOcclusion = 2;
            boolean fancyGraphics = true;
            Thread mutationThread;
            private void changed() { mutationThread = Thread.currentThread(); }
            public int getRenderDistanceChunks() { return renderDistance; }
            public void setRenderDistanceChunks(int value) { changed(); renderDistance = value; }
            public boolean isFancyGraphics() { return fancyGraphics; }
            public void setFancyGraphics(boolean value) { changed(); fancyGraphics = value; }
            public int getClouds() { return clouds; }
            public void setClouds(int value) { changed(); clouds = value; }
            public int getParticleSetting() { return particles; }
            public void setParticleSetting(int value) { changed(); particles = value; }
            public int getAmbientOcclusion() { return ambientOcclusion; }
            public void setAmbientOcclusion(int value) { changed(); ambientOcclusion = value; }
        }
        ThreadCheckedSettings threadSettings = new ThreadCheckedSettings();
        com.lunarhavenx.legacy.LegacyPerformanceController controller =
                new com.lunarhavenx.legacy.LegacyPerformanceController();
        controller.setSettingsResolver(new com.lunarhavenx.legacy.LegacyPerformanceController.SettingsResolver() {
            public com.lunarhavenx.legacy.LegacyPerformanceSettingsAdapter.SettingsAccess resolve(Object game) {
                return threadSettings;
            }
        });
        controller.request(com.lunarhavenx.legacy.AdaptivePerformanceAdvisor.Recommendation.REDUCE_VISUALS);
        final java.util.concurrent.atomic.AtomicReference<Throwable> requestError =
                new java.util.concurrent.atomic.AtomicReference<Throwable>();
        Thread requester = new Thread(new Runnable() {
            public void run() {
                try {
                    controller.request(com.lunarhavenx.legacy.AdaptivePerformanceAdvisor.Recommendation.REDUCE_VISUALS);
                } catch (Throwable error) { requestError.set(error); }
            }
        }, "background-settings-request");
        requester.start();
        requester.join();
        check(requestError.get() == null, "solicitação pode vir de thread auxiliar");
        eq(controller.processOnGameThread(new Object()),
                com.lunarhavenx.legacy.LegacyPerformanceController.ProcessResult.APPLIED,
                "aplica ajustes somente ao processar no thread do jogo");
        check(threadSettings.mutationThread == Thread.currentThread(),
                "todas as mutações ocorrem no thread que processa o quadro");
        eq(controller.processOnGameThread(new Object()),
                com.lunarhavenx.legacy.LegacyPerformanceController.ProcessResult.IDLE,
                "não repete aplicação sem nova solicitação");
        threadSettings.clouds = 2;
        controller.request(com.lunarhavenx.legacy.AdaptivePerformanceAdvisor.Recommendation.NORMAL);
        eq(controller.processOnGameThread(new Object()),
                com.lunarhavenx.legacy.LegacyPerformanceController.ProcessResult.RESTORED,
                "restaura opções ao retornar ao estado normal");
        eq(threadSettings.clouds, 2, "preserva mudança manual feita durante o modo econômico");
        eq(threadSettings.renderDistance, 12, "restaura distância original no thread do jogo");
        eq(controller.processOnGameThread(new Object()),
                com.lunarhavenx.legacy.LegacyPerformanceController.ProcessResult.IDLE,
                "não repete restauração sem nova solicitação");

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
        eq(LaunchService.requiredJavaMajor("1.8.9"), 8, "Minecraft 1.8.9 usa Java 8");
        eq(LaunchService.requiredJavaMajor("1.17.1"), 17, "Minecraft 1.17 usa Java 17 compatível");
        eq(LaunchService.requiredJavaMajor("1.18.2"), 17, "Minecraft 1.18 usa Java 17");
        eq(LaunchService.requiredJavaMajor("1.20.4"), 17, "Minecraft 1.20.4 usa Java 17");
        eq(LaunchService.requiredJavaMajor("1.20.6"), 21, "Minecraft 1.20.6 usa Java 21");
        eq(LaunchService.requiredJavaMajor("1.21.1"), 21, "Minecraft 1.21 usa Java 21");

        System.out.println("Merge Forge + vanilla, resolve e comando de lançamento (1.8.9, formato antigo)");
        Path tmp = Files.createTempDirectory("lhx-test");
        VersionManager vm = new VersionManager(tmp);
        System.out.println("Integridade do cache de downloads");
        Path validCache = tmp.resolve("cache-valid.jar");
        Files.write(validCache, "hello".getBytes("UTF-8"));
        VersionManager.Download validDownload = new VersionManager.Download(
                null, validCache, "aaf4c61ddcc5e8a2dabede0f3b482cd9aea9434d", 5L, "cache válido");
        vm.downloadAll(Collections.singletonList(validDownload), (message, progress) -> { }, "cache");
        check(true, "cache válido confere tamanho e SHA-1");
        Path corruptCache = tmp.resolve("cache-corrupt.jar");
        Files.write(corruptCache, "jello".getBytes("UTF-8"));
        VersionManager.Download corruptDownload = new VersionManager.Download(
                null, corruptCache, "aaf4c61ddcc5e8a2dabede0f3b482cd9aea9434d", 5L, "cache corrompido");
        boolean corruptRejected = false;
        try {
            vm.downloadAll(Collections.singletonList(corruptDownload), (message, progress) -> { }, "cache");
        } catch (java.io.IOException e) {
            corruptRejected = true;
        }
        check(corruptRejected, "cache de mesmo tamanho com SHA-1 incorreto é rejeitado");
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
        VersionManager.Resolved modernResolved = new VersionManager.Resolved();
        modernResolved.clientJar = tmp.resolve("modern-client.jar");
        modernResolved.json = Json.obj(Json.parse(
                "{\"mainClass\":\"net.minecraft.client.main.Main\","
                + "\"arguments\":{\"jvm\":[\"-Dlhx.library.path=${library_directory}\"],"
                + "\"game\":[\"--username\",\"\u0024{auth_player_name}\"]}}"));
        o.librariesDir = tmp.resolve("official-libraries");
        List<String> modernCommand = LaunchEngine.buildCommand(modernResolved, o);
        check(modernCommand.contains("-Dlhx.library.path=" + o.librariesDir),
                "placeholder library_directory aponta para a pasta libraries real");
        o.mainClassOverride = "net.minecraft.launchwrapper.Launch";
        o.extraClasspath.add(tmp.resolve("client-runtimes/LunarHavenX-Client-1.8.9.jar").toString());
        o.extraGameArgs.add("--tweakClass");
        o.extraGameArgs.add("com.lunarhavenx.legacy.LunarHavenXTweaker");
        List<String> tweakedCommand = LaunchEngine.buildCommand(r, o);
        check(tweakedCommand.contains("net.minecraft.launchwrapper.Launch"),
                "runtime legado substitui o entrypoint vanilla pelo LaunchWrapper");
        check(tweakedCommand.contains("com.lunarhavenx.legacy.LunarHavenXTweaker"),
                "runtime legado seleciona o Tweaker próprio");
        int tweakedCpIndex = tweakedCommand.indexOf("-cp") + 1;
        check(tweakedCpIndex > 0 && tweakedCommand.get(tweakedCpIndex).contains("LunarHavenX-Client-1.8.9.jar"),
                "classpath legado inclui o adaptador Java 8");


        System.out.println("Contas");
        Account offline = OfflineAuth.login("LunarTeste");
        eq(offline.type, Account.OFFLINE, "tipo de conta offline");
        eq(offline.name, "LunarTeste", "nome offline");
        eq(offline.uuid, OfflineAuth.login("LunarTeste").uuid, "UUID offline determinístico");
        check(offline.accessValid(), "sessão offline não expira");
        boolean invalidName = false;
        try { OfflineAuth.login("nome com espaço"); } catch (IllegalArgumentException e) { invalidName = true; }
        check(invalidName, "nome offline inválido rejeitado");
        AccountStore accountStore = new AccountStore(tmp.resolve("account-store"));
        accountStore.save(offline);
        Account loadedOffline = accountStore.load();
        check(loadedOffline != null && loadedOffline.isOffline(), "persistência da conta offline");
        eq(loadedOffline.name, "LunarTeste", "nome offline persistido");
        Account online = new Account();
        online.type = Account.MICROSOFT;
        online.name = "ContaTeste";
        online.uuid = "00000000000000000000000000000000";
        online.accessToken = "TOKEN_DE_TESTE_NAO_REAL";
        online.msRefreshToken = "REFRESH_DE_TESTE_NAO_REAL";
        accountStore.save(online);
        Path accountJson = tmp.resolve("account-store").resolve("account.json");
        Path protectedAccount = tmp.resolve("account-store").resolve("account.dpapi");
        check(!Files.exists(accountJson), "tokens de conta online nunca são gravados em JSON");
        if ("windows".equals(Platform.osName())) {
            check(Files.isRegularFile(protectedAccount), "sessão online protegida pelo DPAPI no Windows");
            String encryptedText = new String(Files.readAllBytes(protectedAccount), "ISO-8859-1");
            check(!encryptedText.contains(online.accessToken) && !encryptedText.contains(online.msRefreshToken),
                    "arquivo DPAPI não contém tokens em texto legível");
            Account restoredOnline = accountStore.load();
            check(restoredOnline != null && online.accessToken.equals(restoredOnline.accessToken)
                    && online.msRefreshToken.equals(restoredOnline.msRefreshToken),
                    "sessão online é recuperada pelo mesmo usuário Windows");
        } else {
            check(!Files.exists(protectedAccount), "sem cofre nativo, tokens online não são persistidos");
            check(accountStore.load() == null, "conta online exige novo login sem cofre nativo");
        }
        accountStore.delete();
        Map<String, Object> legacyOnline = new LinkedHashMap<>();
        legacyOnline.put("type", Account.MICROSOFT);
        legacyOnline.put("name", "ContaLegada");
        legacyOnline.put("uuid", "00000000000000000000000000000000");
        legacyOnline.put("accessToken", "TOKEN_LEGADO_DE_TESTE");
        legacyOnline.put("msRefreshToken", "REFRESH_LEGADO_DE_TESTE");
        Path accountFile = tmp.resolve("account-store").resolve("account.json");
        Files.write(accountFile, Json.write(legacyOnline).getBytes("UTF-8"));
        check(accountStore.load() == null && !Files.exists(accountFile),
                "arquivo legado com tokens em texto simples é descartado");

        System.out.println("Pacote portátil .lhxpack");
        Path exportRoot = tmp.resolve("export-instance");
        Files.createDirectories(exportRoot.resolve("mods"));
        Files.write(exportRoot.resolve("mods/example.jar"), "mod-de-teste".getBytes("UTF-8"));
        Files.write(exportRoot.resolve("options.txt"), "guiScale:2".getBytes("UTF-8"));
        Files.write(exportRoot.resolve("accounts.json"), "{token:nao-exportar}".getBytes("UTF-8"));
        java.io.ByteArrayOutputStream packageBytes = new java.io.ByteArrayOutputStream();
        PortableInstancePackage.InstanceInfo packageInfo = new PortableInstancePackage.InstanceInfo(
                "teste-fabric", "Instalação de teste", "1.21.1", "fabric", "0.16.9", "lunarhavenx-pc");
        PortableInstancePackage.exportPackage(exportRoot, packageInfo, packageBytes);
        Path importedRoot = tmp.resolve("imported");
        PortableInstancePackage.ImportResult imported = PortableInstancePackage.importPackage(
                new java.io.ByteArrayInputStream(packageBytes.toByteArray()), importedRoot);
        eq(imported.instance.id, "teste-fabric", "manifesto mantém ID");
        eq(imported.instance.minecraftVersion, "1.21.1", "manifesto mantém versão");
        check(Files.exists(imported.directory.resolve("mods/example.jar")), "mod importado");
        check(Files.exists(imported.directory.resolve("options.txt")), "configurações importadas");
        check(!Files.exists(imported.directory.resolve("accounts.json")), "credenciais não são exportadas");
        boolean duplicateRejected = false;
        try {
            PortableInstancePackage.importPackage(new java.io.ByteArrayInputStream(packageBytes.toByteArray()), importedRoot);
        } catch (java.io.IOException e) { duplicateRejected = true; }
        check(duplicateRejected, "não sobrescreve instalação existente");
        java.io.ByteArrayOutputStream malicious = new java.io.ByteArrayOutputStream();
        try (java.util.zip.ZipOutputStream zip = new java.util.zip.ZipOutputStream(malicious)) {
            zip.putNextEntry(new java.util.zip.ZipEntry("../escape.txt"));
            zip.write("nope".getBytes("UTF-8"));
            zip.closeEntry();
        }
        boolean traversalRejected = false;
        try {
            PortableInstancePackage.importPackage(new java.io.ByteArrayInputStream(malicious.toByteArray()), tmp.resolve("malicious"));
        } catch (java.io.IOException e) { traversalRejected = true; }
        check(traversalRejected, "rejeita path traversal no ZIP");

        VersionAdapterRegistry adapterRegistry = new VersionAdapterRegistry();
        VersionAdapterDescriptor classicAdapter = new VersionAdapterDescriptor(
                "minecraft-1-8-9", "1.8.9", "classic",
                EnumSet.of(VersionCapability.FPS, VersionCapability.PING,
                        VersionCapability.CPS, VersionCapability.KEYSTROKES), true);
        adapterRegistry.register(classicAdapter);
        eq(adapterRegistry.size(), 1, "registro de adaptadores");
        check(adapterRegistry.findVersion("1.8.9").isPresent(), "busca adaptador pela versão");
        check(adapterRegistry.findId("minecraft-1-8-9").isPresent(), "busca adaptador pelo ID");
        check(classicAdapter.supports(VersionCapability.CPS), "capacidade declarada pelo adaptador");
        boolean duplicateVersionRejected = false;
        try {
            adapterRegistry.register(new VersionAdapterDescriptor(
                    "minecraft-1-8-9-alt", "1.8.9", "classic", Set.of(), true));
        } catch (IllegalArgumentException e) { duplicateVersionRejected = true; }
        check(duplicateVersionRejected, "versão duplicada de adaptador rejeitada");
        boolean invalidVersionRejected = false;
        try {
            new VersionAdapterDescriptor("invalid-version", "1.8", "classic", Set.of(), true);
        } catch (IllegalArgumentException e) { invalidVersionRejected = true; }
        check(invalidVersionRejected, "versão Minecraft malformada rejeitada");

        VersionAdapterContext adapterContext = new VersionAdapterContext(new PvpMetrics(), new ClientSettings());
        check(adapterContext.metrics() != null && adapterContext.settings() != null,
                "contexto fornece métricas e configurações ao adaptador");
        boolean nullContextRejected = false;
        try { new VersionAdapterContext(null, new ClientSettings()); }
        catch (NullPointerException e) { nullContextRejected = true; }
        check(nullContextRejected, "contexto rejeita dependências nulas");

        System.out.println("Bridge Java 8 / Minecraft 1.8.9");
        LegacyPvpSnapshot legacySnapshot = new LegacyPvpSnapshot(
                144, 42, 7, 4,
                LegacyPvpSnapshot.KEY_FORWARD | LegacyPvpSnapshot.KEY_JUMP,
                120.5, 64.0, -32.25, 18.0f, 20, 2, 90000L);
        try {
            byte[] packet = LegacyBridgeCodec.encode(legacySnapshot);
            LegacyPvpSnapshot decoded = LegacyBridgeCodec.decode(packet);
            eq(decoded.getFps(), 144, "bridge preserva FPS");
            eq(decoded.getPingMs(), 42, "bridge preserva ping");
            eq(decoded.getLeftCps(), 7, "bridge preserva CPS esquerdo");
            eq(decoded.getRightCps(), 4, "bridge preserva CPS direito");
            eq(decoded.getPressedKeys(), LegacyPvpSnapshot.KEY_FORWARD | LegacyPvpSnapshot.KEY_JUMP,
                    "bridge preserva teclas pressionadas");
            eq(decoded.getX(), 120.5, "bridge preserva coordenada X");
            eq(decoded.getArmor(), 20, "bridge preserva armadura");
            eq(decoded.getSessionMillis(), 90000L, "bridge preserva tempo de sessão");
        } catch (java.io.IOException error) {
            check(false, "round-trip do protocolo: " + error.getMessage());
        }
        boolean badMagicRejected = false;
        try { LegacyBridgeCodec.decode(new byte[] {0, 0, 0, 0, 0, 1}); }
        catch (java.io.IOException expected) { badMagicRejected = true; }
        check(badMagicRejected, "bridge rejeita assinatura inválida");
        boolean truncatedRejected = false;
        try { LegacyBridgeCodec.decode(new byte[] {0x4c, 0x48, 0x58, 0x31, 0, 1}); }
        catch (java.io.IOException expected) { truncatedRejected = true; }
        check(truncatedRejected, "bridge rejeita pacote truncado");
        boolean invalidSnapshotRejected = false;
        try {
            new LegacyPvpSnapshot(99999, 10, 1, 1, 0, 0, 64, 0, 20, 0, 0, 1);
        } catch (IllegalArgumentException expected) { invalidSnapshotRejected = true; }
        check(invalidSnapshotRejected, "bridge rejeita métricas fora do intervalo");

        try {
            java.io.ByteArrayOutputStream framedBytes = new java.io.ByteArrayOutputStream();
            LegacyBridgeChannel sender = new LegacyBridgeChannel(
                    new java.io.ByteArrayInputStream(new byte[0]), framedBytes);
            sender.send(legacySnapshot);
            LegacyBridgeChannel receiver = new LegacyBridgeChannel(
                    new java.io.ByteArrayInputStream(framedBytes.toByteArray()),
                    new java.io.ByteArrayOutputStream());
            LegacyPvpSnapshot framed = receiver.receive();
            eq(framed.getFps(), 144, "pipe preserva snapshot");
            eq(receiver.receive(), null, "pipe identifica encerramento limpo");
        } catch (java.io.IOException error) {
            check(false, "framing do pipe: " + error.getMessage());
        }
        boolean invalidFrameRejected = false;
        try {
            byte[] badFrame = new byte[] {0, 0, 1, 0};
            new LegacyBridgeChannel(new java.io.ByteArrayInputStream(badFrame),
                    new java.io.ByteArrayOutputStream()).receive();
        } catch (java.io.IOException expected) { invalidFrameRejected = true; }
        check(invalidFrameRejected, "pipe rejeita frame acima do limite");
        boolean partialHeaderRejected = false;
        try { new LegacyBridgeChannel(new java.io.ByteArrayInputStream(new byte[] {0, 0}), new java.io.ByteArrayOutputStream()).receive(); }
        catch (java.io.IOException expected) { partialHeaderRejected = true; }
        check(partialHeaderRejected, "pipe rejeita cabeçalho parcialmente recebido");

        System.out.println("Bootstrap LaunchWrapper 1.8.9");
        ClassWriter fixtureWriter = new ClassWriter(0);
        fixtureWriter.visit(Opcodes.V1_8, Opcodes.ACC_PUBLIC, "net/minecraft/client/main/Main",
                null, "java/lang/Object", null);
        MethodVisitor mainMethod = fixtureWriter.visitMethod(
                Opcodes.ACC_PUBLIC | Opcodes.ACC_STATIC, "main", "([Ljava/lang/String;)V", null, null);
        mainMethod.visitCode();
        mainMethod.visitInsn(Opcodes.RETURN);
        mainMethod.visitMaxs(0, 1);
        mainMethod.visitEnd();
        fixtureWriter.visitEnd();
        byte[] originalMain = fixtureWriter.toByteArray();
        byte[] transformedMain = new LegacyBootstrapTransformer().transform(
                "net.minecraft.client.main.Main", "net.minecraft.client.main.Main", originalMain);
        ClassNode transformedNode = new ClassNode();
        new ClassReader(transformedMain).accept(transformedNode, 0);
        boolean bootstrapInjected = false;
        for (MethodNode method : transformedNode.methods) {
            if ("main".equals(method.name) && "([Ljava/lang/String;)V".equals(method.desc)) {
                for (org.objectweb.asm.tree.AbstractInsnNode insn = method.instructions.getFirst();
                     insn != null; insn = insn.getNext()) {
                    if (insn instanceof MethodInsnNode) {
                        MethodInsnNode call = (MethodInsnNode) insn;
                        if (call.getOpcode() == Opcodes.INVOKESTATIC
                                && "com/lunarhavenx/legacy/LegacyClientBootstrap".equals(call.owner)
                                && "onGameStart".equals(call.name)) bootstrapInjected = true;
                    }
                }
            }
        }
        check(bootstrapInjected, "transformer injeta bootstrap no main do Minecraft");
        byte[] untouched = new LegacyBootstrapTransformer().transform("other.Class", "other.Class", originalMain);
        check(untouched == originalMain, "transformer não altera classes fora do alvo");
        ClassWriter guiFixture = new ClassWriter(0);
        guiFixture.visit(Opcodes.V1_8, Opcodes.ACC_PUBLIC, "avo", null, "java/lang/Object", null);
        MethodVisitor overlay = guiFixture.visitMethod(Opcodes.ACC_PUBLIC, "a", "(F)V", null, null);
        overlay.visitCode();
        overlay.visitInsn(Opcodes.RETURN);
        overlay.visitMaxs(0, 2);
        overlay.visitEnd();
        guiFixture.visitEnd();
        byte[] transformedGui = new LegacyBootstrapTransformer().transform(
                "avo", "net.minecraft.client.gui.GuiIngame", guiFixture.toByteArray());
        ClassNode guiNode = new ClassNode();
        new ClassReader(transformedGui).accept(guiNode, 0);
        boolean hudHookInjected = false;
        for (MethodNode method : guiNode.methods) {
            if ("a".equals(method.name) && "(F)V".equals(method.desc)) {
                for (org.objectweb.asm.tree.AbstractInsnNode insn = method.instructions.getFirst();
                     insn != null; insn = insn.getNext()) {
                    if (insn instanceof MethodInsnNode) {
                        MethodInsnNode call = (MethodInsnNode) insn;
                        if (call.getOpcode() == Opcodes.INVOKESTATIC
                                && "com/lunarhavenx/legacy/LegacyHudRenderer".equals(call.owner)
                                && "render".equals(call.name)
                                && "(Ljava/lang/Object;F)V".equals(call.desc)) hudHookInjected = true;
                    }
                }
            }
        }
        check(hudHookInjected, "transformer injeta HUD no overlay do Minecraft 1.8.9");

        ClassWriter inputFixture = new ClassWriter(0);
        inputFixture.visit(Opcodes.V1_8, Opcodes.ACC_PUBLIC, "ave", null, "java/lang/Object", null);
        for (String methodName : new String[] {"aw", "ax"}) {
            MethodVisitor click = inputFixture.visitMethod(Opcodes.ACC_PUBLIC, methodName, "()V", null, null);
            click.visitCode();
            click.visitInsn(Opcodes.RETURN);
            click.visitMaxs(0, 1);
            click.visitEnd();
        }
        inputFixture.visitEnd();
        byte[] transformedInput = new LegacyBootstrapTransformer().transform(
                "ave", "net.minecraft.client.Minecraft", inputFixture.toByteArray());
        ClassNode inputNode = new ClassNode();
        new ClassReader(transformedInput).accept(inputNode, 0);
        int clickHooks = 0;
        int editorGuards = 0;
        int earlyReturns = 0;
        int guardFrames = 0;
        for (MethodNode method : inputNode.methods) {
            for (org.objectweb.asm.tree.AbstractInsnNode insn = method.instructions.getFirst();
                 insn != null; insn = insn.getNext()) {
                if (insn instanceof MethodInsnNode) {
                    MethodInsnNode call = (MethodInsnNode) insn;
                    if (call.getOpcode() == Opcodes.INVOKESTATIC
                            && "com/lunarhavenx/legacy/LegacyClientBootstrap".equals(call.owner)
                            && "onMouseClick".equals(call.name)) clickHooks++;
                    if (call.getOpcode() == Opcodes.INVOKESTATIC
                            && "com/lunarhavenx/legacy/LegacyHudRenderer".equals(call.owner)
                            && "isEditorOpen".equals(call.name)) editorGuards++;
                }
                if (insn instanceof org.objectweb.asm.tree.FrameNode) guardFrames++;
                if (insn.getOpcode() == Opcodes.RETURN) earlyReturns++;
            }
        }
        eq(clickHooks, 2, "transformer captura cliques esquerdo e direito sem automatizá-los");
        eq(editorGuards, 2, "transformer consulta editor antes dos cliques vanilla");
        eq(earlyReturns, 4, "cada método mantém retorno original e saída antecipada do editor");
        eq(guardFrames, 2, "transformer preserva stack map frames nas saídas antecipadas");


        System.out.println("HUD legado 1.8.9 / layout e persistência");
        LegacyHudLayout legacyLayout = new LegacyHudLayout();
        legacyLayout.setScale(180);
        legacyLayout.setOpacity(5);
        legacyLayout.setPosition("fps", 24, 36);
        eq(legacyLayout.getScale(), 150, "escala HUD legado limitada");
        eq(legacyLayout.getOpacity(), 10, "opacidade HUD legado limitada");
        eq(legacyLayout.getPosition("fps", 8, 8).getX(), 24, "posição individual X");
        eq(legacyLayout.getPosition("cps", 8, 20).getY(), 20, "posição padrão de widget ausente");
        LegacyHudLayoutStore legacyStore = new LegacyHudLayoutStore(tmp.resolve("legacy-game"));
        legacyStore.save(legacyLayout);
        LegacyHudLayout legacyLoaded = legacyStore.load();
        eq(legacyLoaded.getPosition("fps", 0, 0).getY(), 36, "posição de widget persistida");
        eq(legacyLoaded.getScale(), 150, "escala legado persistida");
        eq(legacyLoaded.getOpacity(), 10, "opacidade legado persistida");
        legacyLoaded.setEnabled(false);
        legacyStore.save(legacyLoaded);
        check(!legacyStore.load().isEnabled(), "HUD legado ativado/desativado persistido");
        boolean invalidWidgetRejected = false;
        try { legacyLayout.setPosition("../config", 1, 1); }
        catch (IllegalArgumentException expected) { invalidWidgetRejected = true; }
        check(invalidWidgetRejected, "ID de widget inválido rejeitado");
        LegacyHudEditorController editor = new LegacyHudEditorController();
        check(editor.beginDrag(legacyLayout, "fps", 30, 42, 50, 10),
                "editor seleciona widget pelo clique");
        check(editor.isDragging() && "fps".equals(editor.getDraggingWidget()),
                "editor mantém o widget selecionado");
        check(editor.dragTo(legacyLayout, 1000, 1000, 320, 180, 50, 10),
                "editor move widget durante o arrasto");
        eq(legacyLayout.getPosition("fps", 0, 0).getX(), 270,
                "arrasto limita posição horizontal à tela");
        eq(legacyLayout.getPosition("fps", 0, 0).getY(), 170,
                "arrasto limita posição vertical à tela");
        editor.endDrag();
        check(!editor.isDragging(), "editor encerra arrasto ao soltar");

        System.out.println("Config");
        LauncherConfig c = new LauncherConfig(tmp);
        c.ramMb = 4096; c.msClientId = "abc"; c.minecraftVersion = "1.21.1"; c.save();
        LauncherConfig c2 = LauncherConfig.load(tmp);
        eq(c2.ramMb, 4096, "config persiste RAM");
        eq(c2.minecraftVersion, "1.21.1", "config persiste versão do Minecraft");

        System.out.println("LHX Client Core PvP");
        PvpMetrics metrics = new PvpMetrics();
        metrics.recordClick(PvpMetrics.MouseButton.LEFT, 100L);
        metrics.recordClick(PvpMetrics.MouseButton.LEFT, 450L);
        metrics.recordClick(PvpMetrics.MouseButton.RIGHT, 500L);
        metrics.setFps(144);
        metrics.setPingMs(38);
        metrics.setKeyPressed(PvpMetrics.Key.FORWARD, true);
        PvpMetrics.Snapshot snapshot = metrics.snapshot(999L);
        eq(snapshot.leftCps(), 2, "CPS esquerdo janela de 1 segundo");
        eq(snapshot.rightCps(), 1, "CPS direito");
        eq(snapshot.fps(), 144, "FPS recebido do adaptador");
        eq(snapshot.pingMs(), 38, "ping recebido do adaptador");
        check(snapshot.pressedKeys().contains(PvpMetrics.Key.FORWARD), "tecla pressionada registrada");
        eq(metrics.snapshot(1450L).leftCps(), 0, "CPS expira após 1 segundo");
        metrics.setPingMs(-20);
        eq(metrics.snapshot(1450L).pingMs(), -1, "ping desconhecido normalizado");

        metrics.recordClick(PvpMetrics.MouseButton.LEFT, 1450L);
        eq(metrics.snapshot(2449L).leftCps(), 1, "CPS permanece dentro da janela de 1 segundo");
        eq(metrics.snapshot(2450L).leftCps(), 0, "CPS expira exatamente no limite de 1 segundo");
        metrics.recordClick(null, 2500L);
        metrics.recordClick(PvpMetrics.MouseButton.RIGHT, -1L);
        eq(metrics.snapshot(2500L).rightCps(), 0, "eventos de clique inválidos são ignorados");
        metrics.setFps(-50);
        eq(metrics.snapshot(2500L).fps(), 0, "FPS negativo é normalizado sem alterar o jogo");
        metrics.setPingMs(700000);
        eq(metrics.snapshot(2500L).pingMs(), 600000, "ping é limitado ao intervalo seguro de exibição");
        metrics.setKeyPressed(PvpMetrics.Key.FORWARD, false);
        check(!metrics.snapshot(2500L).pressedKeys().contains(PvpMetrics.Key.FORWARD),
                "soltar tecla remove somente o estado visual da tecla");
        boolean immutableKeys = false;
        try { snapshot.pressedKeys().add(PvpMetrics.Key.JUMP); }
        catch (UnsupportedOperationException expected) { immutableKeys = true; }
        check(immutableKeys, "snapshot não permite alterar externamente o estado das teclas");

        HudModuleRegistry hudRegistry = BuiltinHudModules.createRegistry();
        eq(hudRegistry.size(), 8, "oito módulos PvP nativos registrados");
        check(hudRegistry.get("cps") != null, "módulo CPS disponível");
        boolean duplicateModuleRejected = false;
        try { hudRegistry.register(hudRegistry.get("cps")); }
        catch (IllegalArgumentException e) { duplicateModuleRejected = true; }
        check(duplicateModuleRejected, "IDs duplicados de HUD rejeitados");

        ClientSettings clientSettings = new ClientSettings();
        clientSettings.setHudScale(180);
        clientSettings.setHudOpacity(5);
        clientSettings.setAccentColor("#12abef");
        clientSettings.setModuleEnabled("cps", false);
        eq(clientSettings.getHudScale(), 150, "escala limitada");
        eq(clientSettings.getHudOpacity(), 10, "opacidade limitada");
        eq(clientSettings.getAccentColor(), "#12ABEF", "cor normalizada");
        check(!clientSettings.isModuleEnabled(hudRegistry.get("cps")), "módulo pode ser desativado");
        ClientSettingsStore settingsStore = new ClientSettingsStore(tmp.resolve("lhx-client"));
        settingsStore.save(clientSettings);
        ClientSettings loadedClientSettings = settingsStore.load();
        eq(loadedClientSettings.getHudScale(), 150, "escala persistida");
        eq(loadedClientSettings.getAccentColor(), "#12ABEF", "cor persistida");
        check(!loadedClientSettings.isModuleEnabled(hudRegistry.get("cps")), "estado do módulo persistido");

        System.out.println("\n" + passed + " ok, " + failures + " falhas");
        System.exit(failures == 0 ? 0 : 1);
    }
}
