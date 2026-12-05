#!/usr/bin/env python3
"""Apply LunarHavenX Android branding and remove upstream signing material in CI."""
from pathlib import Path
import re
import sys
import shutil

if len(sys.argv) != 2:
    raise SystemExit("Uso: prepare_upstream.py <caminho-do-submodulo>")
root = Path(sys.argv[1]).resolve()
props = root / "ZalithLauncher" / "gradle.properties"
gradle = root / "ZalithLauncher" / "build.gradle.kts"
main_screen = root / "ZalithLauncher" / "src/main/java/com/movtery/zalithlauncher/ui/screens/main/MainScreen.kt"
for path in (props, gradle, main_screen):
    if not path.is_file():
        raise SystemExit(f"Arquivo upstream esperado ausente: {path}")

branding = {
    "launcher_name": "LunarHavenX",
    "launcher_app_name": "LunarHavenX",
    "launcher_short_name": "LHX",
    "url_home": "https://github.com/kimoanimajovemyt-rgb/LunarHavenX-Client",
}
lines = props.read_text(encoding="utf-8").splitlines()
seen = set()
updated = []
for line in lines:
    key = line.split("=", 1)[0].strip() if "=" in line and not line.lstrip().startswith("#") else ""
    if key in ("default_store_password", "default_key_password"):
        continue
    if key in branding:
        updated.append(f"{key}={branding[key]}")
        seen.add(key)
    else:
        updated.append(line)
missing = set(branding) - seen
if missing:
    raise SystemExit("Propriedades de marca não encontradas: " + ", ".join(sorted(missing)))
props.write_text("\n".join(updated) + "\n", encoding="utf-8")

text = gradle.read_text(encoding="utf-8")
# Produce one APK per CPU architecture instead of a single APK bundling all
# native Rust libraries. All four upstream-supported ABIs remain available.
abi_splits = """    splits {
        abi {
            isEnable = true
            reset()
            include("arm64-v8a", "armeabi-v7a", "x86", "x86_64")
            isUniversalApk = false
        }
    }

"""
if text.count("    splits {") != 0:
    raise SystemExit("Configuração de splits ABI já existe; revisão manual necessária")
if text.count("android {") != 1:
    raise SystemExit("Bloco android upstream mudou; revisão manual necessária")
text = text.replace("android {", "android {\n" + abi_splits, 1)
compile_sdk_37 = """    compileSdk {
        version = release(37) {
            minorApiLevel = 2
        }
    }
"""
if text.count(compile_sdk_37) != 1:
    raise SystemExit("Configuração compileSdk 37 mudou; revisão manual necessária")
# Use API 37.0 (the published SDK platform package) to satisfy AndroidX AAR metadata.
# targetSdk and minSdk remain unchanged; this only raises compileSdk.
compile_sdk_37_target = """    compileSdk = 37
"""
text = text.replace(compile_sdk_37, compile_sdk_37_target, 1)
for key in ("defaultStorePassword", "defaultKeyPassword"):
    pattern = rf"(?m)^val {key} = .*\n"
    text, count = re.subn(pattern, "", text)
    if count != 1:
        raise SystemExit(f"Esperava uma declaração {key}; encontrei {count}")
debug_block = '''        create("debugBuild") {
            storeFile = file("zalith_launcher_debug.jks")
            storePassword = defaultStorePassword
            keyAlias = "movtery_zalith_debug"
            keyPassword = defaultKeyPassword
        }
'''
if text.count(debug_block) != 1:
    raise SystemExit("Configuração debug upstream mudou; revisão manual necessária")
text = text.replace(debug_block, "")
line = '            signingConfig = signingConfigs.getByName("debugBuild")\n'
if text.count(line) != 1:
    raise SystemExit("Assinatura debug upstream mudou; revisão manual necessária")
text = text.replace(line, "")
line = '        applicationId = zalithPackageName\n'
if text.count(line) != 1:
    raise SystemExit("applicationId upstream mudou; revisão manual necessária")
text = text.replace(line, '        applicationId = "com.lunarhavenx.launcher.android"\n')
line = '        applicationIdSuffix = ".v2"\n'
if text.count(line) != 1:
    raise SystemExit("applicationIdSuffix upstream mudou; revisão manual necessária")
text = text.replace(line, "", 1)
gradle.write_text(text, encoding="utf-8")

for name in ("zalith_launcher.jks", "zalith_launcher_debug.jks"):
    key_file = root / "ZalithLauncher" / name
    if key_file.exists():
        key_file.unlink()

screen = main_screen.read_text(encoding="utf-8")
marker = '''            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
'''
notice = '''            Text(
                text = "LunarHavenX — Unofficial Modified Versions",
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 4.dp),
                style = MaterialTheme.typography.labelSmall
            )

'''
if screen.count(marker) != 1:
    raise SystemExit("Ponto de inserção da identificação legal mudou; revisão manual necessária")
if "LunarHavenX — Unofficial Modified Versions" in screen:
    raise SystemExit("Identificação legal já aplicada; evite duplicar")
screen = screen.replace(marker, notice + marker, 1)

# A lightweight brand loading overlay is shown while launcher tasks are active.
screen = screen.replace(
    "var taskRunning by remember { mutableStateOf(true) }",
    "var taskRunning by remember { mutableStateOf(false) }",
    1,
)
screen = screen.replace("taskRunning = noTasks", "taskRunning = !noTasks", 1)
surface_start = """    Surface(
        modifier = Modifier.fillMaxSize(),
        color = backgroundColor,
        contentColor = onBackgroundColor()
    ) {"""
if screen.count(surface_start) != 1:
    raise SystemExit("Estrutura Surface da tela principal mudou; revisão manual necessária")
screen = screen.replace(
    surface_start,
    """    Box(modifier = Modifier.fillMaxSize()) {
    Surface(
        modifier = Modifier.fillMaxSize(),
        color = backgroundColor,
        contentColor = onBackgroundColor()
    ) {""",
    1,
)
surface_end = """        }
    }
}

@Composable
private fun <E: TitledNavKey> TopBar("""
overlay_end = """        }
    }
    if (taskRunning) {
        Surface(
            modifier = Modifier.fillMaxSize(),
            color = Color(0xE8070B24)
        ) {
            Column(
                modifier = Modifier.fillMaxSize().padding(28.dp),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = "LUNARHAVENX",
                    style = MaterialTheme.typography.headlineMedium,
                    color = Color(0xFF55D8FF)
                )
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = "Preparando sua versão do Minecraft…",
                    style = MaterialTheme.typography.titleMedium,
                    color = Color.White
                )
                Spacer(modifier = Modifier.height(18.dp))
                LinearProgressIndicator(
                    modifier = Modifier.fillMaxWidth(0.72f),
                    color = Color(0xFF55D8FF)
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "LunarHavenX Client • carregamento otimizado",
                    style = MaterialTheme.typography.labelSmall,
                    color = Color(0xFFB9C9E8)
                )
            }
        }
    }
    }
}

@Composable
private fun <E: TitledNavKey> TopBar("""
if screen.count(surface_end) != 1:
    raise SystemExit("Final da tela principal mudou; overlay não foi inserido")
screen = screen.replace(surface_end, overlay_end, 1)
# Keep the same brand hierarchy as the desktop launcher: logo mark, name and subtitle.
# Compose-native banner adapts to phone/tablet widths without copying Swing widgets.
brand_banner = """            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                shape = MaterialTheme.shapes.large,
                color = Color(0xFF080D28),
                contentColor = Color.White
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "∞",
                        style = MaterialTheme.typography.headlineLarge,
                        color = Color(0xFF55D8FF)
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Column {
                        Text(
                            text = "LUNARHAVENX",
                            style = MaterialTheme.typography.titleMedium,
                            color = Color.White
                        )
                        Text(
                            text = "CLIENT  •  MINECRAFT VERSION HUB",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color(0xFF55D8FF)
                        )
                    }
                }
            }

"""
if "LUNARHAVENX" not in screen or "brand_banner" in screen:
    raise SystemExit("Tela principal já foi personalizada ou estrutura inesperada")
topbar_anchor = """            TopBar(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(40.dp),"""
if screen.count(topbar_anchor) != 1:
    raise SystemExit("Ponto do cabeçalho principal mudou; revisão manual necessária")
screen = screen.replace(topbar_anchor, brand_banner + topbar_anchor, 1)
# Reuse the exact original LunarHavenX PC icon and banner assets on Android.
# The source artwork is generated for this project (not copied from the upstream launcher).
desktop_assets = root.parent.parent / "launcher-desktop" / "src/main/resources/assets"
icon_source = desktop_assets / "icon.png"
banner_source = desktop_assets / "launcher_bg.jpg"
if not icon_source.is_file() or not banner_source.is_file():
    raise SystemExit("Arte do PC ausente: icon.png ou launcher_bg.jpg")
res = root / "ZalithLauncher" / "src/main/res"
drawable = res / "drawable-nodpi"
drawable.mkdir(parents=True, exist_ok=True)
shutil.copy2(icon_source, drawable / "lhx_icon.png")
shutil.copy2(banner_source, drawable / "lhx_banner.jpg")
adaptive = res / "mipmap-anydpi-v26"
adaptive.mkdir(parents=True, exist_ok=True)
(adaptive / "ic_launcher.xml").write_text(
    '<adaptive-icon xmlns:android="http://schemas.android.com/apk/res/android">\\n'
    '    <background><color android:color="#080D28"/></background>\\n'
    '    <foreground><inset android:drawable="@drawable/lhx_icon" android:inset="12%"/></foreground>\\n'
    '</adaptive-icon>\\n',
    encoding="utf-8",
)
(adaptive / "ic_launcher_round.xml").write_text(
    '<adaptive-icon xmlns:android="http://schemas.android.com/apk/res/android">\\n'
    '    <background><color android:color="#080D28"/></background>\\n'
    '    <foreground><inset android:drawable="@drawable/lhx_icon" android:inset="12%"/></foreground>\\n'
    '</adaptive-icon>\\n',
    encoding="utf-8",
)
# The banner is part of the same Compose header used on Android.
screen = main_screen.read_text(encoding="utf-8")
screen = screen.replace(
    'import androidx.compose.ui.graphics.Color',
    'import androidx.compose.ui.graphics.Color\\nimport androidx.compose.ui.res.painterResource\\nimport androidx.compose.ui.layout.ContentScale',
    1,
)
banner_anchor = '            Surface(\\n                modifier = Modifier\\n                    .fillMaxWidth()\\n                    .padding(horizontal = 12.dp, vertical = 6.dp),'
if screen.count(banner_anchor) != 1:
    raise SystemExit("Cabeçalho LunarHavenX não encontrado para inserir banner oficial")
banner_widget = '''            Image(
                painter = painterResource(id = R.drawable.lhx_banner),
                contentDescription = "Banner LunarHavenX Client",
                modifier = Modifier
                    .fillMaxWidth()
                    .height(132.dp)
                    .padding(horizontal = 12.dp, vertical = 4.dp),
                contentScale = ContentScale.Crop
            )
'''
screen = screen.replace(banner_anchor, banner_widget + banner_anchor, 1)
main_screen.write_text(screen, encoding="utf-8")
print("Preparação Android concluída: marca aplicada, assinatura upstream removida, sem chaves de release.")
