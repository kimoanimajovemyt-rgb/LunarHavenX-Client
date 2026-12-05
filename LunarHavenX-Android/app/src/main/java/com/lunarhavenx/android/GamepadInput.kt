package com.lunarhavenx.android

import android.view.InputDevice
import android.view.KeyEvent
import android.view.MotionEvent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** Camada de entrada Android, independente do motor do Minecraft. */
class GamepadInputState {
    var deviceName by mutableStateOf("Nenhum controle detectado")
        private set
    var connected by mutableStateOf(false)
        private set
    var pressedButtons by mutableStateOf(setOf<String>())
        private set
    var lastAction by mutableStateOf("Conecte um controle e pressione um botão")
        private set
    var axes by mutableStateOf("Analógicos: aguardando movimento")
        private set

    fun refreshConnectedDevices() {
        val devices = InputDevice.getDeviceIds().map { deviceId -> InputDevice.getDevice(deviceId) }
            .filterNotNull()
            .filter { device -> isController(device) }
        if (devices.isNotEmpty()) {
            connected = true
            deviceName = devices.joinToString(" • ") { it.name }.take(120)
        }
    }

    fun handleKeyEvent(event: KeyEvent): Boolean {
        if (!event.isFromSource(InputDevice.SOURCE_GAMEPAD) &&
            !event.isFromSource(InputDevice.SOURCE_DPAD)) return false
        val name = buttonName(event.keyCode) ?: return false
        connected = true
        InputDevice.getDevice(event.deviceId)?.let { deviceName = it.name }
        val updated = pressedButtons.toMutableSet()
        when (event.action) {
            KeyEvent.ACTION_DOWN -> { updated.add(name); lastAction = "Pressionado: $name" }
            KeyEvent.ACTION_UP -> { updated.remove(name); lastAction = "Liberado: $name" }
            else -> return false
        }
        pressedButtons = updated
        return true
    }

    fun handleMotionEvent(event: MotionEvent): Boolean {
        if (!event.isFromSource(InputDevice.SOURCE_JOYSTICK) ||
            event.action != MotionEvent.ACTION_MOVE) return false
        connected = true
        InputDevice.getDevice(event.deviceId)?.let { deviceName = it.name }
        val x = axis(event, MotionEvent.AXIS_X)
        val y = axis(event, MotionEvent.AXIS_Y)
        val rx = axis(event, MotionEvent.AXIS_Z).takeIf { it != 0f } ?: axis(event, MotionEvent.AXIS_RX)
        val ry = axis(event, MotionEvent.AXIS_RZ).takeIf { it != 0f } ?: axis(event, MotionEvent.AXIS_RY)
        axes = "Analógico esquerdo: X %.2f • Y %.2f\nAnalógico direito: X %.2f • Y %.2f".format(x, y, rx, ry)
        return true
    }

    private fun axis(event: MotionEvent, axis: Int): Float {
        val value = event.getAxisValue(axis)
        return if (kotlin.math.abs(value) < 0.08f) 0f else value
    }

    private fun isController(device: InputDevice): Boolean =
        device.sources and InputDevice.SOURCE_GAMEPAD == InputDevice.SOURCE_GAMEPAD ||
            device.sources and InputDevice.SOURCE_JOYSTICK == InputDevice.SOURCE_JOYSTICK

    private fun buttonName(code: Int): String? = when (code) {
        KeyEvent.KEYCODE_BUTTON_A -> "A / Confirmar"
        KeyEvent.KEYCODE_BUTTON_B -> "B / Voltar"
        KeyEvent.KEYCODE_BUTTON_X -> "X / Inventário"
        KeyEvent.KEYCODE_BUTTON_Y -> "Y / Chat"
        KeyEvent.KEYCODE_BUTTON_L1 -> "L1 / Slot anterior"
        KeyEvent.KEYCODE_BUTTON_R1 -> "R1 / Próximo slot"
        KeyEvent.KEYCODE_BUTTON_L2 -> "L2"
        KeyEvent.KEYCODE_BUTTON_R2 -> "R2"
        KeyEvent.KEYCODE_BUTTON_START -> "Start / Menu"
        KeyEvent.KEYCODE_BUTTON_SELECT -> "Select"
        KeyEvent.KEYCODE_DPAD_UP -> "Direcional / Cima"
        KeyEvent.KEYCODE_DPAD_DOWN -> "Direcional / Baixo"
        KeyEvent.KEYCODE_DPAD_LEFT -> "Direcional / Esquerda"
        KeyEvent.KEYCODE_DPAD_RIGHT -> "Direcional / Direita"
        KeyEvent.KEYCODE_BUTTON_THUMBL -> "L3"
        KeyEvent.KEYCODE_BUTTON_THUMBR -> "R3"
        else -> null
    }
}

@Composable
fun ControllerScreen(state: GamepadInputState, onTouchSettings: () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("CONTROLES E DISPOSITIVOS", color = Color(0xFF39D9FF), fontSize = 17.sp)
        Card(Modifier.fillMaxWidth(), shape = RoundedCornerShape(16.dp),
            border = BorderStroke(1.dp, Color(0xFF164A91)),
            colors = CardDefaults.cardColors(containerColor = Color(0xFF081632))) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(if (state.connected) "CONTROLE RECONHECIDO" else "AGUARDANDO CONTROLE",
                    color = if (state.connected) Color(0xFF39D9FF) else Color(0xFFFFD18B),
                    style = MaterialTheme.typography.titleSmall)
                Text(state.deviceName, color = Color.White)
                Text(state.lastAction, color = Color(0xFFB2C5E8), fontSize = 12.sp)
                Text(state.axes, color = Color(0xFFB2C5E8), fontSize = 12.sp)
                if (state.pressedButtons.isNotEmpty())
                    Text("Ativos: " + state.pressedButtons.joinToString(", "), color = Color(0xFF39D9FF), fontSize = 12.sp)
            }
        }
        Text("MAPEAMENTO INICIAL", color = Color(0xFF39D9FF), fontSize = 13.sp)
        listOf(
            "Analógico esquerdo" to "Movimentação",
            "Analógico direito" to "Câmera / visão",
            "A" to "Confirmar / pular (conforme o jogo)",
            "B" to "Voltar",
            "X" to "Inventário",
            "Y" to "Chat",
            "L1 / R1" to "Trocar item na barra",
            "L2 / R2" to "Ações secundárias (a definir no motor)",
            "Direcional" to "Navegação por menus",
            "Start / Select" to "Menu / ação secundária"
        ).forEach { (button, action) ->
            Row(Modifier.fillMaxWidth().background(Color(0xFF081632), RoundedCornerShape(10.dp)).padding(12.dp),
                horizontalArrangement = Arrangement.SpaceBetween) {
                Text(button, color = Color.White, fontSize = 11.sp)
                Text(action, color = Color(0xFFB2C5E8), fontSize = 10.sp)
            }
        }
        Spacer(Modifier.height(2.dp))
        Button(
            onClick = onTouchSettings,
            modifier = Modifier.fillMaxWidth(),
            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF087BFF)),
            shape = RoundedCornerShape(10.dp)
        ) {
            Text("Configurar controles touch", fontSize = 12.sp)
        }
        Text("Teclado e mouse externos serão encaminhados ao motor quando ele estiver integrado. Este painel valida a entrada reconhecida pelo Android; os comandos ainda não movimentam o Minecraft nesta etapa.",
            color = Color(0xFFFFD18B), fontSize = 11.sp)
    }
}
