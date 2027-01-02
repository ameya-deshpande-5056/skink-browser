package org.skink.browser.downloads

import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.BufferedReader
import java.io.File
import java.io.InputStreamReader
import java.io.OutputStreamWriter
import java.net.InetAddress
import java.net.ServerSocket
import java.nio.file.Files
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.concurrent.thread

class FtpDownloaderTest {

    private fun startFakeFtpServer(
        payload: ByteArray,
        pasvIpOctets: String = "127,0,0,1"
    ): Pair<Int, () -> Unit> {
        val controlServer = ServerSocket(0, 1, InetAddress.getByName("127.0.0.1"))
        val running = AtomicBoolean(true)
        val t = thread(isDaemon = true) {
            while (running.get()) {
                val client = runCatching { controlServer.accept() }.getOrNull() ?: break
                thread(isDaemon = true) {
                    client.use { sock ->
                        val reader = BufferedReader(InputStreamReader(sock.getInputStream()))
                        val writer = OutputStreamWriter(sock.getOutputStream())
                        fun reply(msg: String) {
                            writer.write("$msg\r\n")
                            writer.flush()
                        }
                        reply("220 Skink Fake FTP")
                        var restOffset = 0
                        var dataServer: ServerSocket? = null
                        while (true) {
                            val line = reader.readLine() ?: break
                            val upper = line.uppercase()
                            when {
                                upper.startsWith("USER ") -> reply("331 User ok, need pass")
                                upper.startsWith("PASS ") -> reply("230 Logged in")
                                upper == "TYPE I" -> reply("200 Binary mode")
                                upper.startsWith("SIZE ") -> reply("213 ${payload.size}")
                                upper == "PASV" -> {
                                    dataServer?.close()
                                    val ds = ServerSocket(0, 1, InetAddress.getByName("127.0.0.1"))
                                    dataServer = ds
                                    val p = ds.localPort
                                    reply("227 Entering Passive Mode ($pasvIpOctets,${p / 256},${p % 256})")
                                }
                                upper.startsWith("REST ") -> {
                                    restOffset = line.substringAfter(" ").trim().toIntOrNull() ?: 0
                                    reply("350 Restarting at $restOffset")
                                }
                                upper.startsWith("RETR ") -> {
                                    reply("150 Opening data connection")
                                    dataServer?.accept()?.use { ds ->
                                        ds.getOutputStream().use { out ->
                                            out.write(payload, restOffset, payload.size - restOffset)
                                            out.flush()
                                        }
                                    }
                                    dataServer?.close()
                                    reply("226 Transfer complete")
                                }
                                upper == "QUIT" -> {
                                    reply("221 Bye")
                                    break
                                }
                                else -> reply("502 Command not implemented")
                            }
                        }
                    }
                }
            }
        }
        return controlServer.localPort to {
            running.set(false)
            try {
                controlServer.close()
            } catch (_: Throwable) {
            }
            t.interrupt()
        }
    }

    @Test
    fun ftpDownloader_downloadsFullFileAndResumesFromPart() = runBlocking {
        val payload = ByteArray(128 * 1024) { (it % 251).toByte() }
        val (port, stop) = startFakeFtpServer(payload)
        val tmpDir = Files.createTempDirectory("skink_ftp_test").toFile()
        try {
            val target = File(tmpDir, "test.bin")
            val req = DownloadRequest(
                url = "ftp://127.0.0.1:$port/pub/test.bin",
                allowPrivateNetworkRedirects = true
            )
            val result = FtpDownloader.download(req, target)
            assertTrue(result.exists())
            assertArrayEquals(payload, result.readBytes())

            // Resume test: pre-populate .part with first 32 KiB
            target.delete()
            val part = File(tmpDir, "test.bin.part")
            part.writeBytes(payload.copyOfRange(0, 32 * 1024))
            val resumed = FtpDownloader.download(req, target)
            assertEquals(payload.size.toLong(), resumed.length())
            assertArrayEquals(payload, resumed.readBytes())
        } finally {
            stop()
            tmpDir.deleteRecursively()
        }
    }

    @Test
    fun ftpDownloader_rejectsControlCharactersInCredentialsAndPath() {
        assertFalse(FtpDownloader.isSafeFtpArgument("user\r\nDELE file"))
        assertFalse(FtpDownloader.isSafeFtpArgument("pass\nQUIT"))
        assertFalse(FtpDownloader.isSafeFtpArgument("path\u0000name"))
        assertTrue(FtpDownloader.isSafeFtpArgument("/pub/file name.bin"))
        val tmpDir = Files.createTempDirectory("skink_ftp_crlf").toFile()
        try {
            val error = runCatching {
                runBlocking {
                    FtpDownloader.download(
                        DownloadRequest(
                            url = "ftp://127.0.0.1:2121/pub/%0D%0ADELE%20victim.bin",
                            allowPrivateNetworkRedirects = true
                        ),
                        File(tmpDir, "injected.bin")
                    )
                }
            }.exceptionOrNull()
            assertTrue("Expected control character rejection", error is IllegalArgumentException)
        } finally {
            tmpDir.deleteRecursively()
        }
    }

    @Test
    fun ftpDownloader_usesControlAddressForDataConnectionWhenPasvIpDiffers() = runBlocking {
        val payload = ByteArray(64 * 1024) { (it % 211).toByte() }
        val (port, stop) = startFakeFtpServer(payload, pasvIpOctets = "10,0,0,9")
        val tmpDir = Files.createTempDirectory("skink_ftp_pasv").toFile()
        try {
            val target = File(tmpDir, "pasv.bin")
            val result = FtpDownloader.download(
                DownloadRequest(
                    url = "ftp://127.0.0.1:$port/pub/pasv.bin",
                    allowPrivateNetworkRedirects = true
                ),
                target
            )
            assertArrayEquals(payload, result.readBytes())
        } finally {
            stop()
            tmpDir.deleteRecursively()
        }
    }

    @Test(expected = IllegalStateException::class)
    fun ftpDownloader_blocksPrivateIpByDefault(): Unit = runBlocking {
        val tmpDir = Files.createTempDirectory("skink_ftp_ssrf").toFile()
        try {
            val target = File(tmpDir, "blocked.bin")
            FtpDownloader.download(
                DownloadRequest(url = "ftp://127.0.0.1:2121/secret.bin", allowPrivateNetworkRedirects = false),
                target
            )
            Unit
        } finally {
            tmpDir.deleteRecursively()
        }
    }
}
