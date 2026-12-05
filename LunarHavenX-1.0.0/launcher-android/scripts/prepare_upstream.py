#!/usr/bin/env python3
"""Apply LunarHavenX Android branding and remove upstream signing material in CI."""
from pathlib import Path
import re
import sys
import shutil
import json

if len(sys.argv) != 2:
    raise SystemExit("Uso: prepare_upstream.py <caminho-do-submodulo>")
root = Path(sys.argv[1]).resolve()
props = root / "ZalithLauncher" / "gradle.properties"
gradle = root / "ZalithLauncher" / "build.gradle.kts"
main_screen = root / "ZalithLauncher" / "src/main/java/com/movtery/zalithlauncher/ui/screens/main/MainScreen.kt"
settings = root / "settings.gradle.kts"
root_gradle_props = root / "gradle.properties"
for path in (props, gradle, main_screen, settings, root_gradle_props):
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
# The pinned upstream already implements ABI splits through -Darch=<abi>.
# Validate that this mechanism remains present; do not inject a second splits block.
if text.count("    splits {") != 1 or "System.getProperty(\"arch\", \"all\")" not in text:
    raise SystemExit("Configuração de ABI do upstream mudou; revisão manual necessária")
if text.count("android {") != 1:
    raise SystemExit("Bloco android upstream mudou; revisão manual necessária")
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

# CI installs both required JDK toolchains directly, so Foojay's settings
# plugin is unnecessary and would add another external plugin resolution.
settings_text = settings.read_text(encoding="utf-8")
foojay_block = '''plugins {
    id("org.gradle.toolchains.foojay-resolver-convention") version("1.0.0")
}

'''
if settings_text.count(foojay_block) != 1:
    raise SystemExit("Bloco Foojay upstream mudou; revisão manual necessária")
settings_text = settings_text.replace(foojay_block, "", 1)
settings.write_text(settings_text, encoding="utf-8")

toolchain_property = "org.gradle.java.installations.fromEnv=JAVA_HOME_8_X64,JAVA_HOME_17_X64"
gradle_props_text = root_gradle_props.read_text(encoding="utf-8")
gradle_props_lines = [
    line for line in gradle_props_text.splitlines()
    if not line.strip().startswith("org.gradle.java.installations.fromEnv=")
]
gradle_props_lines.append(toolchain_property)
root_gradle_props.write_text("\n".join(gradle_props_lines) + "\n", encoding="utf-8")

for name in ("zalith_launcher.jks", "zalith_launcher_debug.jks"):
    key_file = root / "ZalithLauncher" / name
    if key_file.exists():
        key_file.unlink()

# Bedrock-inspired touch preset for fresh Android installs. It uses the
# upstream control engine and key events; no Minecraft Bedrock assets are copied.
layout_file = root / "ZalithLauncher" / "src/main/assets/default_layout.json"
if not layout_file.is_file():
    raise SystemExit(f"Layout padrão upstream ausente: {layout_file}")
layout = json.loads(layout_file.read_text(encoding="utf-8"))
layout["info"]["name"]["default"] = "LunarHavenX Bedrock Touch"
layout["info"]["description"]["default"] = (
    "Preset touch inspirado no esquema mobile: joystick esquerdo, atacar, usar, "
    "pular, agachar e correr. Modificado pelo LunarHavenX; baseado no layout upstream."
)
button_labels = {
    "90dd63546ff14a92be": "Atacar",
    "96e156843d754adda4": "Usar",
    "53bea7b9f6974f6b9a": "Agachar",
    "ece30bbe48204713ae": "Pular",
    "7cbfd1caa467471fb4": "Correr",
}
found = set()
for layer in layout.get("layers", []):
    for button in layer.get("normalButtons", []):
        button_id = button.get("uuid")
        if button_id in button_labels:
            button.setdefault("text", {})["default"] = button_labels[button_id]
            if button_id == "7cbfd1caa467471fb4":
                button["isToggleable"] = True
            found.add(button_id)
if found != set(button_labels):
    raise SystemExit(
        "Layout touch upstream mudou; botões ausentes: "
        + ", ".join(sorted(set(button_labels) - found))
    )
layout_file.write_text(
    json.dumps(layout, ensure_ascii=False, indent=4) + "\n",
    encoding="utf-8",
)

# Install the Android Storage Access Framework bridge for secure .lhxpack imports.
bridge_source = root.parent / "bridge" / "LunarHavenXPackageImporter.kt"
if not bridge_source.is_file():
    raise SystemExit(f"Importador Android ausente: {bridge_source}")
bridge_target = root / "ZalithLauncher" / "src/main/java/com/lunarhavenx/android/LunarHavenXPackageImporter.kt"
bridge_target.parent.mkdir(parents=True, exist_ok=True)
shutil.copy2(bridge_source, bridge_target)

screen = main_screen.read_text(encoding="utf-8")
kotlin_import_anchor = "import androidx.activity.compose.LocalOnBackPressedDispatcherOwner"
kotlin_imports = """import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.platform.LocalContext
import com.lunarhavenx.android.LunarHavenXPackageImporter
import com.movtery.zalithlauncher.game.path.getGameHome
import com.movtery.zalithlauncher.game.version.installed.VersionsManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
"""
if screen.count(kotlin_import_anchor) != 1:
    raise SystemExit("Import-base do MainScreen não encontrado; revisão manual necessária")
screen = screen.replace(kotlin_import_anchor, kotlin_import_anchor + chr(10) + kotlin_imports, 1)

callback_marker = "    //监控当前是否有任务正在进行\n"
callback = """    val context = LocalContext.current
    val importScope = rememberCoroutineScope()
    val packagePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            importScope.launch {
                runCatching {
                    withContext(Dispatchers.IO) {
                        LunarHavenXPackageImporter.importFromSaf(
                            resolver = context.contentResolver,
                            uri = uri,
                            gameHome = File(getGameHome())
                        )
                    }
                }.onSuccess { result ->
                    VersionsManager.refresh("LunarHavenX.importPackage")
                    Toast.makeText(
                        context,
                        "Importação de " + result.name + " (" + result.minecraftVersion + "): " + result.files + " arquivos adicionados; " + result.skippedFiles + " ignorados para preservar arquivos existentes.",
                        Toast.LENGTH_LONG
                    ).show()
                }.onFailure { error ->
                    Toast.makeText(
                        context,
                        "Não foi possível importar: " + (error.message ?: "arquivo inválido"),
                        Toast.LENGTH_LONG
                    ).show()
                }
            }
        }
    }

"""
if screen.count(callback_marker) != 1:
    raise SystemExit("Ponto de inserção do importador mudou; revisão manual necessária")
screen = screen.replace(callback_marker, callback + callback_marker, 1)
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
# Detect only our own injected markers. The upstream screen does not contain
# the LunarHavenX brand before this script runs, so checking for the brand
# name itself here would reject every clean upstream checkout.
if (
    "CLIENT  •  MINECRAFT VERSION HUB" in screen
    or "R.drawable.lhx_banner" in screen
):
    raise SystemExit("Banner LunarHavenX já aplicado; evitando duplicação")
import_button = """            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 4.dp)
                    .clip(MaterialTheme.shapes.medium)
                    .clickable { packagePicker.launch(arrayOf("*/*")) },
                color = MaterialTheme.colorScheme.primaryContainer,
                contentColor = MaterialTheme.colorScheme.onPrimaryContainer
            ) {
                Text(
                    text = "Importar instalação do PC (.lhxpack)",
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                    style = MaterialTheme.typography.labelLarge
                )
            }

"""
topbar_anchor = """            TopBar(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(40.dp),"""
if screen.count(topbar_anchor) != 1:
    raise SystemExit("Ponto do cabeçalho principal mudou; revisão manual necessária")
screen = screen.replace(topbar_anchor, brand_banner + import_button + topbar_anchor, 1)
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
    '<adaptive-icon xmlns:android="http://schemas.android.com/apk/res/android">\n'
    '    <background><color android:color="#080D28"/></background>\n'
    '    <foreground><inset android:drawable="@drawable/lhx_icon" android:inset="12%"/></foreground>\n'
    '</adaptive-icon>\n',
    encoding="utf-8",
)
(adaptive / "ic_launcher_round.xml").write_text(
    '<adaptive-icon xmlns:android="http://schemas.android.com/apk/res/android">\n'
    '    <background><color android:color="#080D28"/></background>\n'
    '    <foreground><inset android:drawable="@drawable/lhx_icon" android:inset="12%"/></foreground>\n'
    '</adaptive-icon>\n',
    encoding="utf-8",
)
# The banner is part of the same Compose header used on Android.
# Preserve the in-memory screen: it already contains the LunarHavenX header.
# Re-reading the source here would discard that insertion before banner injection.

screen = screen.replace(
    'import androidx.compose.foundation.clickable',
    'import androidx.compose.foundation.Image\nimport androidx.compose.foundation.clickable',
    1,
)
screen = screen.replace(
    'import androidx.compose.ui.graphics.Color',
    'import androidx.compose.ui.graphics.Color\nimport androidx.compose.ui.layout.ContentScale',
    1,
)
banner_anchor = '            Surface(\n                modifier = Modifier\n                    .fillMaxWidth()\n                    .padding(horizontal = 12.dp, vertical = 6.dp),'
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
