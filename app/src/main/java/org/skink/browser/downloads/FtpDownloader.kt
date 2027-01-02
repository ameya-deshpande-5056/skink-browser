package org.skink.browser.downloads

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.isActive
import java.io.BufferedInputStream
import java.io.BufferedReader
import java.io.BufferedWriter
import java.io.File
import java.io.FileOutputStream
import java.io.InputStreamReader
import java.io.OutputStreamWriter
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.Socket
import java.net.URI
import java.net.URLDecoder

/**
 * Minimal passive-mode FTP downloader (RFC 959 / RFC 2428) supporting
 * anonymous or user/pass auth, binary mode (TYPE I), SIZE, REST resume,
 * SSRF public-IP validation, and atomic .part staging.
 */
object FtpDownloader {

    private const val DEFAULT_PORT = 21
    private val PASV_REGEX = Regex("\\((\\d+),(\\d+),(\\d+),(\\d+),(\\d+),(\\d+)\\)")
    private val EPSV_REGEX = Regex("\\(\\|\\|\\|(\\d+)\\|\\)")

    suspend fun download(
        request: DownloadRequest,
        targetFile: File,
        onProgress: (completedBytes: Long, totalBytes: Long) -> Unit = { _, _ -> }
    ): File {
        val uri = URI(request.url)
        require(uri.scheme.equals("ftp", ignoreCase = true)) { "Not an FTP URL: ${request.url}" }
        val host = uri.host ?: error("Missing FTP host")
        val port = if (uri.port > 0) uri.port else DEFAULT_PORT
        val rawPath = uri.rawPath?.takeIf { it.isNotEmpty() } ?: error("Missing FTP file path")
        val path = URLDecoder.decode(rawPath, "UTF-8")

        val userInfoParts = uri.rawUserInfo?.split(":", limit = 2)
        val user = request.username.ifBlank {
            userInfoParts?.getOrNull(0)?.let { URLDecoder.decode(it, "UTF-8") } ?: "anonymous"
        }
        val pass = request.password.ifBlank {
            userInfoParts?.getOrNull(1)?.let { URLDecoder.decode(it, "UTF-8") } ?: "anonymous@"
        }

        // FTP commands are line based. A CR, LF or NUL in the decoded values would inject extra commands.
        require(isSafeFtpArgument(user)) { "FTP user contains an invalid character" }
        require(isSafeFtpArgument(pass)) { "FTP password contains an invalid character" }
        require(isSafeFtpArgument(path)) { "FTP path contains an invalid character" }

        val addrs = InetAddress.getAllByName(host).toList()
        val connectAddr = if (request.allowPrivateNetworkRedirects) {
            addrs.firstOrNull()
        } else {
            addrs.firstOrNull { !NetworkSecurity.isPrivateOrLoopbackAddress(it) }
        } ?: error("Blocked private/loopback FTP host: $host")

        val connectTimeoutMs = request.connectTimeoutSeconds.coerceAtLeast(1) * 1000
        val readTimeoutMs = request.lowSpeedTimeoutSeconds.coerceAtLeast(5) * 1000

        targetFile.parentFile?.mkdirs()
        val partFile = File(targetFile.parentFile, "${targetFile.name}.part")

        Socket().use { control ->
            control.connect(InetSocketAddress(connectAddr, port), connectTimeoutMs)
            control.soTimeout = readTimeoutMs
            val reader = BufferedReader(InputStreamReader(control.getInputStream(), Charsets.UTF_8))
            val writer = BufferedWriter(OutputStreamWriter(control.getOutputStream(), Charsets.UTF_8))

            expectCode(readResponse(reader), setOf(220), "FTP greeting")
            val userResp = sendCommand(writer, reader, "USER $user")
            if (userResp.first == 331) {
                expectCode(sendCommand(writer, reader, "PASS $pass"), setOf(230), "FTP login")
            } else {
                expectCode(userResp, setOf(230), "FTP login")
            }

            expectCode(sendCommand(writer, reader, "TYPE I"), setOf(200), "TYPE I")

            val sizeResp = sendCommand(writer, reader, "SIZE $path")
            val totalBytes = if (sizeResp.first == 213) {
                sizeResp.second.trim().toLongOrNull() ?: -1L
            } else {
                -1L
            }

            val dataEndpoint = openPassiveEndpoint(writer, reader, connectAddr, request.allowPrivateNetworkRedirects)

            var resumeOffset = if (partFile.exists() && partFile.length() > 0L) partFile.length() else 0L
            if (resumeOffset > 0L && totalBytes > 0L && resumeOffset >= totalBytes) {
                if (partFile.renameTo(targetFile)) return targetFile
                resumeOffset = 0L
            }
            if (resumeOffset > 0L) {
                val restResp = sendCommand(writer, reader, "REST $resumeOffset")
                if (restResp.first != 350) {
                    resumeOffset = 0L
                }
            }

            Socket().use { dataSocket ->
                dataSocket.connect(InetSocketAddress(dataEndpoint.first, dataEndpoint.second), connectTimeoutMs)
                dataSocket.soTimeout = readTimeoutMs

                val retrResp = sendCommand(writer, reader, "RETR $path")
                expectCode(retrResp, setOf(125, 150), "RETR")

                var downloaded = resumeOffset
                BufferedInputStream(dataSocket.getInputStream(), 65536).use { input ->
                    FileOutputStream(partFile, resumeOffset > 0L).use { output ->
                        val buf = ByteArray(65536)
                        while (true) {
                            if (!currentCoroutineContext().isActive) {
                                throw CancellationException("FTP download cancelled")
                            }
                            val n = input.read(buf)
                            if (n < 0) break
                            output.write(buf, 0, n)
                            downloaded += n
                            onProgress(downloaded, totalBytes)
                        }
                        output.fd.sync()
                    }
                }
            }

            expectCode(readResponse(reader), setOf(226, 250), "FTP transfer complete")
            try {
                sendCommand(writer, reader, "QUIT")
            } catch (_: Throwable) {
            }
        }

        if (targetFile.exists()) targetFile.delete()
        check(partFile.renameTo(targetFile)) { "Failed to finalize FTP download to ${targetFile.name}" }
        return targetFile
    }

    private fun openPassiveEndpoint(
        writer: BufferedWriter,
        reader: BufferedReader,
        controlAddr: InetAddress,
        allowPrivate: Boolean
    ): Pair<InetAddress, Int> {
        val pasv = sendCommand(writer, reader, "PASV")
        if (pasv.first == 227) {
            val m = PASV_REGEX.find(pasv.second)
                ?: error("Invalid PASV response: ${pasv.second}")
            val ip = "${m.groupValues[1]}.${m.groupValues[2]}.${m.groupValues[3]}.${m.groupValues[4]}"
            val port = m.groupValues[5].toInt() * 256 + m.groupValues[6].toInt()
            val addr = InetAddress.getByName(ip)
            if (!allowPrivate && NetworkSecurity.isPrivateOrLoopbackAddress(addr)) {
                error("Blocked private/loopback PASV address: $ip")
            }
            // Data connections use the control connection address (as curl does by default).
            // A server-supplied PASV address must not open a connection to a third-party host.
            return controlAddr to port
        }
        val epsv = sendCommand(writer, reader, "EPSV")
        if (epsv.first == 229) {
            val m = EPSV_REGEX.find(epsv.second)
                ?: error("Invalid EPSV response: ${epsv.second}")
            return controlAddr to m.groupValues[1].toInt()
        }
        error("FTP passive mode failed (PASV=${pasv.first}, EPSV=${epsv.first})")
    }

    private fun sendCommand(
        writer: BufferedWriter,
        reader: BufferedReader,
        cmd: String
    ): Pair<Int, String> {
        writer.write(cmd)
        writer.write("\r\n")
        writer.flush()
        return readResponse(reader)
    }

    private fun readResponse(reader: BufferedReader): Pair<Int, String> {
        val first = reader.readLine() ?: error("Unexpected EOF from FTP server")
        if (first.length < 3) error("Malformed FTP response: $first")
        val code = first.substring(0, 3).toIntOrNull() ?: error("Invalid FTP status code: $first")
        val sb = StringBuilder(first.drop(4))
        if (first.length >= 4 && first[3] == '-') {
            while (true) {
                val line = reader.readLine() ?: error("Unexpected EOF in multiline FTP response")
                sb.append('\n').append(line)
                if (line.length >= 4 && line.startsWith(first.substring(0, 3)) && line[3] == ' ') {
                    break
                }
            }
        }
        return code to sb.toString()
    }

    private fun expectCode(resp: Pair<Int, String>, expected: Set<Int>, step: String) {
        if (resp.first !in expected) {
            error("$step failed: ${resp.first} ${resp.second}")
        }
    }

    /** Rejects control characters that would split an FTP command line. */
    internal fun isSafeFtpArgument(value: String): Boolean =
        value.none { it == '\r' || it == '\n' || it == '\u0000' }
}
