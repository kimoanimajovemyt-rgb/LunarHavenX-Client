package com.lunarhavenx.android

import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private val MobileCyan = Color(0xFF39D9FF)
private val MobilePanel = Color(0xFF081632)
private val MobilePanelLight = Color(0xFF10254B)
private val MobileMuted = Color(0xFFB2C5E8)
private val MobileBlue = Color(0xFF087BFF)

private data class MobileControlSettings(
    val layout: String = "Clássico",
    val joystickSize: Float = 116f,
    val buttonSize: Float = 56f,
    val opacity: Float = 0.82f,
    val sensitivityX: Float = 1.0f,
    val sensitivityY: Float = 1.0f,
    val fov: Float = 90f,
    val invertY: Boolean = false,
    val jump: Boolean = true,
    val sneak: Boolean = true,
    val sprint: Boolean = true,
    val attack: Boolean = true,
    val use: Boolean = true
) {
    fun save(context: Context) {
        context.getSharedPreferences("lhx_mobile_controls", Context.MODE_PRIVATE).edit()
            .putString("layout", layout)
            .putFloat("joystick_size", joystickSize)
            .putFloat("button_size", buttonSize)
            .putFloat("opacity", opacity)
            .putFloat("sensitivity_x", sensitivityX)
            .putFloat("sensitivity_y", sensitivityY)
            .putFloat("fov", fov)
            .putBoolean("invert_y", invertY)
            .putBoolean("jump", jump)
            .putBoolean("sneak", sneak)
            .putBoolean("sprint", sprint)
            .putBoolean("attack", attack)
            .putBoolean("use", use)
            .apply()
    }

    companion object {
        fun load(context: Context): MobileControlSettings {
            val p = context.getSharedPreferences("lhx_mobile_controls", Context.MODE_PRIVATE)
            return MobileControlSettings(
                layout = p.getString("layout", "Clássico") ?: "Clássico",
                joystickSize = p.getFloat("joystick_size", 116f).coerceIn(80f, 160f),
                buttonSize = p.getFloat("button_size", 56f).coerceIn(44f, 76f),
                opacity = p.getFloat("opacity", 0.82f).coerceIn(0.25f, 1f),
                sensitivityX = p.getFloat("sensitivity_x", 1f).coerceIn(0.2f, 2.5f),
                sensitivityY = p.getFloat("sensitivity_y", 1f).coerceIn(0.2f, 2.5f),
                fov = p.getFloat("fov", 90f).coerceIn(70f, 110f),
                invertY = p.getBoolean("invert_y", false),
                jump = p.getBoolean("jump", true),
                sneak = p.getBoolean("sneak", true),
                sprint = p.getBoolean("sprint", true),
                attack = p.getBoolean("attack", true),
                use = p.getBoolean("use", true)
            )
        }
    }
}

@Composable
fun MobileControlsScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    var settings by remember { mutableStateOf(MobileControlSettings.load(context)) }
    var message by remember { mutableStateOf("As alterações ficam nesta tela até você salvar.") }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("PERFIL DE CONTROLES JAVA MOBILE", color = MobileCyan, fontSize = 17.sp, fontWeight = FontWeight.Bold)
        Text(
            "Personalize a experiência no celular. Este perfil é para Minecraft Java Edition e não usa ponte Bedrock.",
            color = MobileMuted,
            fontSize = 12.sp
        )

        Card(
            Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = MobilePanel)
        ) {
            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("PRÉVIA DO HUD", color = MobileCyan, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                HudPreview(settings)
                Text(
                    "Prévia visual dos tamanhos e da opacidade. Arrastar elementos livremente será uma etapa posterior, ligada ao motor Java.",
                    color = MobileMuted,
                    fontSize = 10.sp
                )
            }
        }

        Card(
            Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = MobilePanel)
        ) {
            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("LAYOUT DOS CONTROLES", color = MobileCyan, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("Clássico", "Dividido", "Compacto").forEach { layout ->
                        Button(
                            onClick = { settings = settings.copy(layout = layout) },
                            modifier = Modifier.weight(1f),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (settings.layout == layout) MobileBlue else MobilePanelLight
                            ),
                            shape = RoundedCornerShape(9.dp)
                        ) {
                            Text(layout, fontSize = 9.sp, maxLines = 1)
                        }
                    }
                }
                SettingSlider("Tamanho do analógico", settings.joystickSize, 80f..160f, " dp") {
                    settings = settings.copy(joystickSize = it)
                }
                SettingSlider("Tamanho dos botões", settings.buttonSize, 44f..76f, " dp") {
                    settings = settings.copy(buttonSize = it)
                }
                SettingSlider("Opacidade do HUD", settings.opacity, 0.25f..1f, "%", multiplier = 100f) {
                    settings = settings.copy(opacity = it)
                }
            }
        }

        Card(
            Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = MobilePanel)
        ) {
            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("CÂMERA E VISÃO", color = MobileCyan, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                SettingSlider("Sensibilidade horizontal", settings.sensitivityX, 0.2f..2.5f, "x") {
                    settings = settings.copy(sensitivityX = it)
                }
                SettingSlider("Sensibilidade vertical", settings.sensitivityY, 0.2f..2.5f, "x") {
                    settings = settings.copy(sensitivityY = it)
                }
                SettingSlider("Campo de visão (FOV)", settings.fov, 70f..110f, "°") {
                    settings = settings.copy(fov = it)
                }
                SettingSwitch("Inverter eixo vertical", settings.invertY) {
                    settings = settings.copy(invertY = it)
                }
            }
        }

        Card(
            Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = MobilePanel)
        ) {
            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                Text("BOTÕES VISÍVEIS", color = MobileCyan, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                SettingSwitch("Pular", settings.jump) { settings = settings.copy(jump = it) }
                SettingSwitch("Agachar", settings.sneak) { settings = settings.copy(sneak = it) }
                SettingSwitch("Correr", settings.sprint) { settings = settings.copy(sprint = it) }
                SettingSwitch("Atacar", settings.attack) { settings = settings.copy(attack = it) }
                SettingSwitch("Usar / interagir", settings.use) { settings = settings.copy(use = it) }
            }
        }

        Text(message, color = MobileMuted, fontSize = 11.sp)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(
                onClick = {
                    settings = MobileControlSettings()
                    message = "Padrões restaurados. Salve para aplicar no próximo carregamento."
                },
                modifier = Modifier.weight(1f),
                colors = ButtonDefaults.buttonColors(containerColor = MobilePanelLight),
                shape = RoundedCornerShape(10.dp)
            ) { Text("Restaurar", fontSize = 11.sp) }
            Button(
                onClick = {
                    settings.save(context)
                    message = "Perfil ${settings.layout} salvo neste dispositivo."
                },
                modifier = Modifier.weight(1f),
                colors = ButtonDefaults.buttonColors(containerColor = MobileBlue),
                shape = RoundedCornerShape(10.dp)
            ) { Text("Salvar perfil", fontSize = 11.sp) }
        }
        Button(
            onClick = onBack,
            modifier = Modifier.fillMaxWidth(),
            colors = ButtonDefaults.buttonColors(containerColor = MobilePanelLight),
            shape = RoundedCornerShape(10.dp)
        ) { Text("Voltar aos controles") }
        Text(
            "Status: configuração e persistência local implementadas. A aplicação dos controles ao jogo depende da integração do motor Minecraft Java.",
            color = Color(0xFFFFD18B),
            fontSize = 10.sp
        )
    }
}

@Composable
private fun SettingSlider(
    label: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    suffix: String,
    multiplier: Float = 1f,
    onValueChange: (Float) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(label, color = Color.White, fontSize = 11.sp)
            Text("%.0f%s".format(value * multiplier, suffix), color = MobileCyan, fontSize = 11.sp)
        }
        Slider(value = value, onValueChange = onValueChange, valueRange = range)
    }
}

@Composable
private fun SettingSwitch(label: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(label, color = Color.White, fontSize = 11.sp, modifier = Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
private fun HudPreview(settings: MobileControlSettings) {
    val alpha = settings.opacity
    val button = settings.buttonSize.dp
    val joystick = settings.joystickSize.dp
    Box(
        Modifier.fillMaxWidth().height(190.dp)
            .background(Color(0xFF182A3C), RoundedCornerShape(12.dp))
            .padding(9.dp)
    ) {
        Text("JAVA • ${settings.layout.uppercase()}", color = Color.White.copy(alpha = 0.65f), fontSize = 8.sp)
        Box(
            Modifier.align(Alignment.BottomStart).size(joystick)
                .background(Color(0xFF087BFF).copy(alpha = alpha * 0.48f), CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Box(
                Modifier.size(joystick * 0.36f)
                    .background(Color(0xFF39D9FF).copy(alpha = alpha), CircleShape)
            )
        }
        Column(
            Modifier.align(Alignment.BottomEnd),
            verticalArrangement = Arrangement.spacedBy(5.dp),
            horizontalAlignment = Alignment.End
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                if (settings.attack) PreviewButton("ATQ", button, alpha)
                if (settings.use) PreviewButton("USAR", button, alpha)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                if (settings.jump) PreviewButton("PULAR", button, alpha)
                if (settings.sneak) PreviewButton("AGACH.", button, alpha)
                if (settings.sprint) PreviewButton("CORRER", button, alpha)
            }
        }
        Text(
            "FOV ${settings.fov.toInt()}°",
            color = Color.White.copy(alpha = 0.7f),
            fontSize = 8.sp,
            modifier = Modifier.align(Alignment.TopEnd)
        )
    }
}

@Composable
private fun PreviewButton(label: String, size: androidx.compose.ui.unit.Dp, alpha: Float) {
    Box(
        Modifier.size(size).background(Color(0xFF087BFF).copy(alpha = alpha * 0.72f), RoundedCornerShape(12.dp)),
        contentAlignment = Alignment.Center
    ) {
        Text(label, color = Color.White, fontSize = 7.sp, fontWeight = FontWeight.Bold)
    }
}
