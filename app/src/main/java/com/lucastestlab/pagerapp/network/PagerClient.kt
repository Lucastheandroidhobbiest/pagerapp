package com.lucastestlab.pagerapp.network

import com.lucastestlab.pagerapp.model.DiscoveredHub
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
import java.net.Socket
import java.nio.charset.StandardCharsets

enum class ClientConnectionState {
    DISCONNECTED,
    CONNECTING,
    CONNECTED
}

/**
 * Lokal Wi-Fi Pager-klient til Telefonen.
 * Lytter efter Hub-beacons på UDP (automatisk opdagelse) og holder en stabil TCP-forbindelse
 * med automatisk genforbindelse til Tabletten.
 */
class PagerClient(
    private val discoveryPort: Int = PagerProtocol.DISCOVERY_UDP_PORT,
    private val registrationProvider: () -> PagerProtocol.WireMessage.Register,
    private val onHubDiscovered: (DiscoveredHub) -> Unit,
    private val onConnectionStateChanged: (ClientConnectionState, String?) -> Unit,
    private val onDirectorySynced: (PagerProtocol.WireMessage.DirectorySync) -> Unit,
    private val onTaskReceived: (PagerTask) -> Unit
) {
    private var discoveryJob: Job? = null
    private var discoverySocket: DatagramSocket? = null

    private var connectionJob: Job? = null
    private var pingJob: Job? = null
    private var activeSocket: Socket? = null
    private var activeWriter: BufferedWriter? = null
    private val writeLock = Any()

    @Volatile
    private var targetHost: String? = null

    @Volatile
    private var targetPort: Int = PagerProtocol.HUB_TCP_PORT

    @Volatile
    private var shouldStayConnected: Boolean = false

    fun startDiscovery(scope: CoroutineScope) {
        if (discoveryJob?.isActive == true) return
        discoveryJob = scope.launch(Dispatchers.IO) {
            try {
                val socket = DatagramSocket(null).apply {
                    reuseAddress = true
                    broadcast = true
                    bind(InetSocketAddress(discoveryPort))
                    soTimeout = 2000
                }
                discoverySocket = socket
                val buffer = ByteArray(1024)
                while (isActive) {
                    val packet = DatagramPacket(buffer, buffer.size)
                    val received = runCatching {
                        socket.receive(packet)
                        true
                    }.getOrDefault(false)
                    if (received) {
                        val payload = String(packet.data, 0, packet.length, StandardCharsets.UTF_8)
                        val senderIp = packet.address?.hostAddress ?: continue
                        val hub = PagerProtocol.decodeBeacon(payload, senderIp)
                        if (hub != null) {
                            onHubDiscovered(hub)
                        }
                    }
                }
            } catch (_: Exception) {
            } finally {
                runCatching { discoverySocket?.close() }
                discoverySocket = null
            }
        }
    }

    fun stopDiscovery() {
        discoveryJob?.cancel()
        discoveryJob = null
        runCatching { discoverySocket?.close() }
        discoverySocket = null
    }

    fun connect(host: String, port: Int = PagerProtocol.HUB_TCP_PORT, scope: CoroutineScope) {
        val cleanHost = host.trim()
        if (cleanHost.isEmpty()) return
        if (shouldStayConnected && targetHost == cleanHost && targetPort == port && connectionJob?.isActive == true) {
            return
        }

        disconnectInternal(notify = false)
        targetHost = cleanHost
        targetPort = port
        shouldStayConnected = true

        connectionJob = scope.launch(Dispatchers.IO) {
            while (isActive && shouldStayConnected) {
                onConnectionStateChanged(ClientConnectionState.CONNECTING, "$cleanHost:$port")
                var socket: Socket? = null
                try {
                    socket = Socket().apply {
                        tcpNoDelay = true
                        connect(InetSocketAddress(cleanHost, port), 4000)
                    }
                    activeSocket = socket
                    val reader = BufferedReader(InputStreamReader(socket.getInputStream(), StandardCharsets.UTF_8))
                    val writer = BufferedWriter(OutputStreamWriter(socket.getOutputStream(), StandardCharsets.UTF_8))
                    synchronized(writeLock) {
                        activeWriter = writer
                    }

                    onConnectionStateChanged(ClientConnectionState.CONNECTED, "$cleanHost:$port")

                    // Registrer denne enhed hos Hubben med det samme
                    sendWireMessage(registrationProvider())

                    pingJob?.cancel()
                    pingJob = launch(Dispatchers.IO) {
                        while (isActive && shouldStayConnected && socket.isConnected && !socket.isClosed) {
                            delay(8000L)
                            if (!sendWireMessage(PagerProtocol.WireMessage.Ping(System.currentTimeMillis()))) {
                                break
                            }
                        }
                    }

                    while (isActive && shouldStayConnected && !socket.isClosed) {
                        val line = reader.readLine() ?: break
                        val msg = PagerProtocol.decodeWireMessage(line) ?: continue
                        when (msg) {
                            is PagerProtocol.WireMessage.DirectorySync -> onDirectorySynced(msg)
                            is PagerProtocol.WireMessage.TaskDispatch -> onTaskReceived(msg.task)
                            is PagerProtocol.WireMessage.Ping -> sendWireMessage(
                                PagerProtocol.WireMessage.Pong(msg.timestamp)
                            )
                            is PagerProtocol.WireMessage.Pong,
                            is PagerProtocol.WireMessage.Register,
                            is PagerProtocol.WireMessage.TaskReactionUpdate -> Unit
                        }
                    }
                } catch (_: Exception) {
                } finally {
                    pingJob?.cancel()
                    pingJob = null
                    synchronized(writeLock) {
                        activeWriter = null
                    }
                    runCatching { socket?.close() }
                    activeSocket = null
                }

                if (shouldStayConnected) {
                    onConnectionStateChanged(ClientConnectionState.DISCONNECTED, "Genforbinder til $cleanHost...")
                    delay(3000L)
                }
            }
        }
    }

    fun sendRegistrationUpdate(scope: CoroutineScope) {
        scope.launch(Dispatchers.IO) {
            sendWireMessage(registrationProvider())
        }
    }

    fun sendReaction(taskId: String, reaction: TaskReaction, scope: CoroutineScope) {
        scope.launch(Dispatchers.IO) {
            sendWireMessage(PagerProtocol.WireMessage.TaskReactionUpdate(taskId, reaction))
        }
    }

    private fun sendWireMessage(message: PagerProtocol.WireMessage): Boolean {
        val line = PagerProtocol.encodeWireMessage(message)
        return synchronized(writeLock) {
            val writer = activeWriter ?: return false
            runCatching {
                writer.write(line)
                writer.newLine()
                writer.flush()
                true
            }.getOrDefault(false)
        }
    }

    fun disconnect() {
        disconnectInternal(notify = true)
    }

    private fun disconnectInternal(notify: Boolean) {
        shouldStayConnected = false
        targetHost = null
        pingJob?.cancel()
        pingJob = null
        connectionJob?.cancel()
        connectionJob = null
        synchronized(writeLock) {
            activeWriter = null
        }
        runCatching { activeSocket?.close() }
        activeSocket = null
        if (notify) {
            onConnectionStateChanged(ClientConnectionState.DISCONNECTED, null)
        }
    }

    fun shutdown() {
        disconnect()
        stopDiscovery()
    }
}
