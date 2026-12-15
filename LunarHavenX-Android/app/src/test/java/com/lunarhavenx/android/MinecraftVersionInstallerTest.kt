package com.lunarhavenx.android

import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.ByteArrayInputStream
import java.io.File
import java.io.InputStream
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest
import java.util.Collections

/**
 * Regressão do erro "assets/objects/xx/<hash>.part: open failed: ENOENT" visto no celular:
 * o índice de assets repete o mesmo hash em vários nomes e o instalador baixava o mesmo
 * destino em duas threads, que dividiam o mesmo arquivo temporário.
 */
class MinecraftVersionInstallerTest {
    @get:Rule val temp = TemporaryFolder()

    private fun sha1(bytes: ByteArray) =
        MessageDigest.getInstance("SHA-1").digest(bytes).joinToString("") { "%02x".format(it) }

    private class FakeConnection(url: URL, private val body: ByteArray?) : HttpURLConnection(url) {
        override fun connect() = Unit
        override fun disconnect() = Unit
        override fun usingProxy() = false
        override fun getResponseCode() = if (body == null) 404 else 200
        override fun getContentLengthLong() = body?.size?.toLong() ?: -1L
        override fun getInputStream(): InputStream = ByteArrayInputStream(body ?: ByteArray(0))
    }

    @Test fun duplicateAssetHashesAreDownloadedOnceAndInstallSucceeds() {
        val sharedAsset = "som repetido".toByteArray()
        val otherAsset = "outro asset".toByteArray()
        val clientJar = "client-jar".toByteArray()
        val sharedHash = sha1(sharedAsset)
        val otherHash = sha1(otherAsset)

        val objects = JSONObject()
        // 40 nomes lógicos apontando para o mesmo objeto, como acontece no índice real do 1.8.
        for (i in 0 until 40) {
            objects.put("minecraft/sounds/dup$i.ogg", JSONObject().put("hash", sharedHash).put("size", sharedAsset.size))
        }
        objects.put("minecraft/sounds/outro.ogg", JSONObject().put("hash", otherHash).put("size", otherAsset.size))
        val indexBytes = JSONObject().put("objects", objects).toString().toByteArray()

        val metadataUrl = "https://piston-meta.mojang.com/v1/packages/a/1.8.9.json"
        val clientUrl = "https://piston-data.mojang.com/v1/objects/b/client.jar"
        val indexUrl = "https://piston-meta.mojang.com/v1/packages/c/1.8.json"
        val metadataBytes = JSONObject()
            .put("id", "1.8.9")
            .put(
                "downloads",
                JSONObject().put(
                    "client",
                    JSONObject().put("url", clientUrl).put("sha1", sha1(clientJar)).put("size", clientJar.size)
                )
            )
            .put("libraries", JSONArray())
            .put(
                "assetIndex",
                JSONObject().put("id", "1.8").put("url", indexUrl).put("sha1", sha1(indexBytes)).put("size", indexBytes.size)
            )
            .toString().toByteArray()
        val manifestBytes = JSONObject().put(
            "versions",
            JSONArray().put(JSONObject().put("id", "1.8.9").put("url", metadataUrl))
        ).toString().toByteArray()

        val bodies = mapOf(
            MinecraftVersionInstaller.MANIFEST_URL to manifestBytes,
            metadataUrl to metadataBytes,
            clientUrl to clientJar,
            indexUrl to indexBytes,
            "https://resources.download.minecraft.net/${sharedHash.substring(0, 2)}/$sharedHash" to sharedAsset,
            "https://resources.download.minecraft.net/${otherHash.substring(0, 2)}/$otherHash" to otherAsset
        )
        val requests = Collections.synchronizedList(mutableListOf<String>())
        val installer = MinecraftVersionInstaller { url ->
            requests += url.toString()
            FakeConnection(url, bodies[url.toString()])
        }

        val gameDir = temp.newFolder("minecraft")
        val result = installer.install("1.8.9", gameDir)

        val sharedFile = File(gameDir, "assets/objects/${sharedHash.substring(0, 2)}/$sharedHash")
        assertTrue(sharedFile.isFile)
        assertEquals(sharedHash, sha1(sharedFile.readBytes()))
        assertTrue(result.clientJar.isFile)
        // O objeto repetido 40 vezes no índice precisa ser pedido uma única vez.
        assertEquals(1, requests.count { it.endsWith("/$sharedHash") })
        // Nenhum .part pode sobrar.
        val leftovers = gameDir.walkTopDown().filter { it.isFile && it.name.endsWith(".part") }.toList()
        assertTrue("sobraram arquivos .part: $leftovers", leftovers.isEmpty())
    }
}
