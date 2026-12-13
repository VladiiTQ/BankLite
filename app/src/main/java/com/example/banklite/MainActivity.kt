package com.example.banklite

import android.content.Context
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Base64

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme {
                Surface(modifier = Modifier.fillMaxSize()) {
                    BankLiteLoginScreen()
                }
            }
        }
    }
}

@Composable
fun BankLiteLoginScreen() {
    val context = LocalContext.current
    var usuario by remember { mutableStateOf("cliente.vip@banklite.mx") }
    var password by remember { mutableStateOf("Clave$2026#!") }
    var mensajeEstado by remember { mutableStateOf("Esperando inicio de sesión...") }
    var hashGenerado by remember { mutableStateOf("Sin generar") }
    var sesionCifradaInfo by remember { mutableStateOf("Sin datos almacenados") }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(18.dp)
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(
            text = "BankLite - Acceso Seguro",
            fontSize = 22.sp,
            fontWeight = FontWeight.Bold
        )

        OutlinedTextField(
            value = usuario,
            onValueChange = { usuario = it },
            label = { Text("Correo electrónico") },
            modifier = Modifier.fillMaxWidth(),
            singleLine = true
        )

        OutlinedTextField(
            value = password,
            onValueChange = { password = it },
            label = { Text("Contraseña (con caracteres especiales)") },
            visualTransformation = PasswordVisualTransformation(),
            modifier = Modifier.fillMaxWidth(),
            singleLine = true
        )

        OutlinedButton(
            onClick = {
                mensajeEstado = iniciarSesionConFalloLegacy(usuario, password)
            },
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(text = "1. Simular Login Legacy (Punto de Breakpoint)")
        }

        Button(
            onClick = {
                val resultado = iniciarSesionSeguroRefactorizado(context, usuario, password)
                mensajeEstado = resultado.mensaje
                hashGenerado = resultado.hashPassword
                sesionCifradaInfo = resultado.datosCifrados
            },
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(text = "2. Iniciar Sesión Seguro (SHA-256 + AES-256)")
        }

        Card(modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(text = "Estado de Autenticación", fontWeight = FontWeight.Bold)
                Text(text = mensajeEstado, fontSize = 14.sp)

                Text(
                    text = "Hash SHA-256 de Contraseña",
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(top = 6.dp)
                )
                Text(text = hashGenerado, fontSize = 12.sp)

                Text(
                    text = "Almacenamiento Cifrado de Sesión",
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(top = 6.dp)
                )
                Text(text = sesionCifradaInfo, fontSize = 12.sp)
            }
        }
    }
}

// FUNCION LEGACY CON FALLO (Usar aqui el Breakpoint en la linea del mapa)
fun iniciarSesionConFalloLegacy(usuario: String, password: String): String {
    val caracteresPermitidos: Map<Char, String>? = if (password.any { !it.isLetterOrDigit() }) {
        null
    } else {
        mapOf('a' to "OK")
    }
    // PUNTO DE INTERRUPCION (BREAKPOINT): NullPointerException al desreferenciar !!
    val longitudValidada = caracteresPermitidos!!.size
    return "Acceso legacy ($longitudValidada)"
}

data class ResultadoSeguridad(
    val mensaje: String,
    val hashPassword: String,
    val datosCifrados: String
)

// FUNCION REFACTORIZADA Y SEGURA
fun iniciarSesionSeguroRefactorizado(
    context: Context,
    usuario: String,
    password: String
): ResultadoSeguridad {
    val usuarioLimpio = usuario.trim()
    if (usuarioLimpio.isEmpty() || password.length < 8) {
        return ResultadoSeguridad(
            mensaje = "Error: Usuario vacío o contraseña menor a 8 caracteres.",
            hashPassword = "No generado",
            datosCifrados = "Operación bloqueada"
        )
    }

    val salt = ByteArray(16)
    SecureRandom().nextBytes(salt)
    val digest = MessageDigest.getInstance("SHA-256")
    digest.update(salt)
    val hashBytes = digest.digest(password.toByteArray(Charsets.UTF_8))
    val hashBase64 = Base64.getEncoder().encodeToString(hashBytes)
    val saltBase64 = Base64.getEncoder().encodeToString(salt)

    val masterKey = MasterKey.Builder(context)
        .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
        .build()

    val encryptedPrefs = EncryptedSharedPreferences.create(
        context,
        "banklite_secure_session",
        masterKey,
        EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
        EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
    )

    val tokenSesion = "TKN-${System.currentTimeMillis()}-${saltBase64.take(8)}"
    encryptedPrefs.edit()
        .putString("usuario_activo", usuarioLimpio)
        .putString("password_hash", hashBase64)
        .putString("token_sesion", tokenSesion)
        .apply()

    val usuarioRecuperado = encryptedPrefs.getString("usuario_activo", "") ?: ""

    return ResultadoSeguridad(
        mensaje = "Sesión iniciada correctamente para $usuarioRecuperado con caracteres especiales validados.",
        hashPassword = "SHA-256: $hashBase64",
        datosCifrados = "EncryptedSharedPreferences (AES256_GCM) | Token: $tokenSesion"
    )
}
