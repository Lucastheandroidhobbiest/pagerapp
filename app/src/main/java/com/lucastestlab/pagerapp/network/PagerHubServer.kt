package com.lucastestlab.pagerapp.network

import com.lucastestlab.pagerapp.model.PagerProtocol
import com.lucastestlab.pagerapp.model.PagerTask
import com.lucastestlab.pagerapp.model.TaskReaction
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.io.BufferedReader
import java.io.BufferedWriter
import java.io.InputStreamReader
import java.io.OutputStreamWriter
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetSocketAddress
import java.net.ServerSocket
import java.net.Socket
import java.nio.charset.StandardCharsets
import java.util.concurrent.ConcurrentHashMap

/**
 * Lokal TCP Hub-server + UDP-opdagelsesbeacon til Tabletten (Central Hub).
 * Bruger NDJSON (én JSON-besked pr. linje) over lokalt Wi-Fi med 0 kr. i drift.
 */
class PagerHubServer(
    private val requestedPort: Int = PagerProtocol.HUB_TCP_PORT,
    private val discoveryPort: Int = PagerProtocol.DISCOVERY_UDP_PORT,
    private val enableUdpBeacon: Boolean = true,
    private val hubNameProvider: () -> String,
    private val onClientRegistered: (deviceId: String, name: String, groupId: String?, remoteIp: String) -> Unit,
    private val onClientDisconnected: (deviceId: String) -> Unit,
    private val onReactionReceived: (taskId: String, reaction: TaskReaction) -> Unit,
    private val directorySyncProvider: (deviceId: String) -> PagerProtocol.WireMessage.DirectorySync
) {
    private class ClientSession(
        val socket: Socket,
        val writer: BufferedWriter,
        @Volatile var deviceId: String = "",
        @Volatile var name: String = "",
        @Volatile var groupId: String? = null
    ) {
        private val writeLock = Any()

        fun sendLine(line: String): Boolean {
            return synchronized(writeLock) {
                runCatching {
                    writer.write(line)
                    writer.newLine()
                    writer.flush()
                    true
                }.getOrDefault(false)
            }
        }

        fun closeQuietly() {
            runCatching { socket.close() }
        }
    }

    private var serverSocket: ServerSocket? = null
    private var acceptJob: Job? = null
    private var beaconJob: Job? = null
    private val sessionsByDeviceId = ConcurrentHashMap<String, ClientSession>()
    private val allSockets: MutableSet<Socket> =
        java.util.Collections.newSetFromMap(ConcurrentHashMap<Socket, Boolean>())

    @Volatile
    var actualPort: Int = requestedPort
        private set

    @Volatile
    var isRunning: Boolean = false
        private set

    fun start(scope: CoroutineScope): Int {
        if (isRunning) return actualPort
        val socket = ServerSocket().apply {
            reuseAddress = true
            bind(InetSocketAddress(requestedPort))
        }
        serverSocket = socket
        actualPort = socket.localPort
        isRunning = true

        acceptJob = scope.launch(Dispatchers.IO) {
            while (isActive && isRunning) {
                val clientSocket = runCatching { socket.accept() }.getOrNull() ?: break
                allSockets.add(clientSocket)
                launch(Dispatchers.IO) {
                    handleClient(clientSocket)
                }
            }
        }

        if (enableUdpBeacon) {
            beaconJob = scope.launch(Dispatchers.IO) {
                var udpSocket: DatagramSocket? = null
                try {
                    udpSocket = DatagramSocket().apply { broadcast = true }
                    while (isActive && isRunning) {
                        val payload = PagerProtocol.encodeBeacon(
                            hubName = hubNameProvider().ifBlank { "Central Hub" },
                            tcpPort = actualPort
                        ).toByteArray(StandardCharsets.UTF_8)
                        for (addr in LocalNetworkUtils.getBroadcastAddresses()) {
                            runCatching {
                                val packet = DatagramPacket(payload, payload.size, addr, discoveryPort)
                                udpSocket.send(packet)
                            }
                        }
                        delay(2000L)
                    }
                } catch (_: Exception) {
                } finally {
                    runCatching { udpSocket?.close() }
                }
            }
        }

        return actualPort
    }

    private fun handleClient(socket: Socket) {
        val remoteIp = socket.inetAddress?.hostAddress ?: ""
        var session: ClientSession? = null
        try {
            socket.tcpNoDelay = true
            val reader = BufferedReader(InputStreamReader(socket.getInputStream(), StandardCharsets.UTF_8))
            val writer = BufferedWriter(OutputStreamWriter(socket.getOutputStream(), StandardCharsets.UTF_8))
            val currentSession = ClientSession(socket = socket, writer = writer)
            session = currentSession

            while (isRunning && !socket.isClosed) {
                val line = reader.readLine() ?: break
                val msg = PagerProtocol.decodeWireMessage(line) ?: continue
                when (msg) {
                    is PagerProtocol.WireMessage.Register -> {
                        val previous = sessionsByDeviceId.put(msg.deviceId, currentSession)
                        if (previous != null && previous !== currentSession) {
                            previous.closeQuietly()
                        }
                        currentSession.deviceId = msg.deviceId
                        currentSession.name = msg.name
                        currentSession.groupId = msg.groupId
                        onClientRegistered(msg.deviceId, msg.name, msg.groupId, remoteIp)

                        // Send opdateret katalog og ventende opgaver med det samme
                        val sync = directorySyncProvider(msg.deviceId)
                        currentSession.groupId = sync.assignedGroupId
                        if (!sync.assignedName.isNullOrBlank()) {
                            currentSession.name = sync.assignedName
                        }
                        currentSession.sendLine(PagerProtocol.encodeWireMessage(sync))
                    }
                    is PagerProtocol.WireMessage.TaskReactionUpdate -> {
                        onReactionReceived(msg.taskId, msg.reaction)
                    }
                    is PagerProtocol.WireMessage.Ping -> {
                        currentSession.sendLine(
                            PagerProtocol.encodeWireMessage(PagerProtocol.WireMessage.Pong(msg.timestamp))
                        )
                    }
                    is PagerProtocol.WireMessage.Pong,
                    is PagerProtocol.WireMessage.DirectorySync,
                    is PagerProtocol.WireMessage.TaskDispatch -> Unit
                }
            }
        } catch (_: Exception) {
        } finally {
            allSockets.remove(socket)
            val id = session?.deviceId.orEmpty()
            if (id.isNotEmpty() && sessionsByDeviceId[id] === session) {
                sessionsByDeviceId.remove(id)
                onClientDisconnected(id)
            }
            runCatching { socket.close() }
        }
    }

    fun updateClientMetadata(deviceId: String, name: String?, groupId: String?) {
        val session = sessionsByDeviceId[deviceId] ?: return
        if (!name.isNullOrBlank()) session.name = name
        session.groupId = groupId
    }

    fun broadcastDirectorySync() {
        for ((deviceId, session) in sessionsByDeviceId) {
            val sync = directorySyncProvider(deviceId)
            session.groupId = sync.assignedGroupId
            if (!sync.assignedName.isNullOrBlank()) {
                session.name = sync.assignedName
            }
            session.sendLine(PagerProtocol.encodeWireMessage(sync))
        }
    }

    /**
     * Sender opgaven ud til alle aktuelt forbundne pagere, som matcher opgavens modtagere.
     * Returnerer antallet af online pagere, som modtog opgaven øjeblikkeligt.
     */
    fun dispatchTask(task: PagerTask): Int {
        val encoded = PagerProtocol.encodeWireMessage(PagerProtocol.WireMessage.TaskDispatch(task))
        var deliveredCount = 0
        for ((deviceId, session) in sessionsByDeviceId) {
            if (task.matchesRecipient(deviceId, session.groupId)) {
                if (session.sendLine(encoded)) {
                    deliveredCount++
                }
            }
        }
        return deliveredCount
    }

    fun stop() {
        isRunning = false
        acceptJob?.cancel()
        beaconJob?.cancel()
        acceptJob = null
        beaconJob = null
        for (session in sessionsByDeviceId.values) {
            session.closeQuietly()
        }
        sessionsByDeviceId.clear()
        for (socket in allSockets) {
            runCatching { socket.close() }
        }
        allSockets.clear()
        runCatching { serverSocket?.close() }
        serverSocket = null
    }
}
