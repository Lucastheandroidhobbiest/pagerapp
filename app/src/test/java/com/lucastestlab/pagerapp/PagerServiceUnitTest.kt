package com.lucastestlab.pagerapp

import com.lucastestlab.pagerapp.model.PagerAlertSettings
import com.lucastestlab.pagerapp.model.PagerGroup
import com.lucastestlab.pagerapp.model.PagerPerson
import com.lucastestlab.pagerapp.model.PagerProtocol
import com.lucastestlab.pagerapp.model.PagerTask
import com.lucastestlab.pagerapp.model.ReactionStatus
import com.lucastestlab.pagerapp.model.TargetType
import com.lucastestlab.pagerapp.model.TaskPriority
import com.lucastestlab.pagerapp.model.TaskReaction
import com.lucastestlab.pagerapp.model.TaskTarget
import com.lucastestlab.pagerapp.network.ClientConnectionState
import com.lucastestlab.pagerapp.network.PagerClient
import com.lucastestlab.pagerapp.network.PagerHubServer
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicReference

class PagerServiceUnitTest {

    @Test
    fun alertSettingsDefaultToQuietDevelopmentMode() {
        val defaults = PagerAlertSettings()
        assertFalse("Sound must be OFF by default during development", defaults.soundEnabled)
        assertFalse("Vibration must be OFF by default during development", defaults.vibrationEnabled)
        assertTrue("Visual flash must be ON by default", defaults.visualFlashEnabled)
        assertTrue("isQuietDevMode should be true when sound is off", defaults.isQuietDevMode)
    }

    @Test
    fun beaconEncodeDecodeRoundtrip() {
        val encoded = PagerProtocol.encodeBeacon("Lucas Tablet Hub", 8765)
        val decoded = PagerProtocol.decodeBeacon(encoded, "192.168.1.135", 123456L)
        assertNotNull(decoded)
        assertEquals("Lucas Tablet Hub", decoded!!.hubName)
        assertEquals("192.168.1.135", decoded.host)
        assertEquals(8765, decoded.port)
        assertEquals(123456L, decoded.lastSeenMillis)
    }

    @Test
    fun wireProtocolPreservesDanishCharactersAndMultilineTasks() {
        val task = PagerTask(
            id = "task-42",
            title = "Køkken-service på 1. sal",
            description = "Hent \"kaffe\" & kage\nHusk også æøå ÆØÅ!",
            priority = TaskPriority.URGENT,
            targets = listOf(
                TaskTarget(TargetType.GROUP, "grp-1", "Gruppe: Service"),
                TaskTarget(TargetType.PERSON, "dev-7", "Lucas")
            ),
            createdAtMillis = 1700000000000L,
            senderName = "Tablet Hub",
            reactions = mapOf(
                "dev-7" to TaskReaction("dev-7", "Lucas", ReactionStatus.IN_PROGRESS, "Er på vej!", 1700000005000L)
            )
        )

        val encoded = PagerProtocol.encodeWireMessage(PagerProtocol.WireMessage.TaskDispatch(task))
        val decoded = PagerProtocol.decodeWireMessage(encoded) as? PagerProtocol.WireMessage.TaskDispatch
        assertNotNull(decoded)
        assertEquals(task, decoded!!.task)
    }

    @Test
    fun taskRecipientMatchingWorksForGroupPersonAndAll() {
        val groupTask = PagerTask(
            id = "t1",
            title = "Til holdet",
            description = "",
            targets = listOf(TaskTarget(TargetType.GROUP, "g1", "Hold A"))
        )
        assertTrue(groupTask.matchesRecipient("p1", "g1"))
        assertFalse(groupTask.matchesRecipient("p2", "g2"))
        assertFalse(groupTask.matchesRecipient("p3", null))

        val singlePersonTask = PagerTask(
            id = "t2",
            title = "Kun til Lucas",
            description = "",
            targets = listOf(TaskTarget(TargetType.PERSON, "p-lucas", "Lucas"))
        )
        assertTrue(singlePersonTask.matchesRecipient("p-lucas", "g1"))
        assertFalse(singlePersonTask.matchesRecipient("p-other", "g1"))

        val broadcastTask = PagerTask(
            id = "t3",
            title = "Til alle",
            description = "",
            targets = listOf(TaskTarget(TargetType.ALL, "ALL", "Alle enheder"))
        )
        assertTrue(broadcastTask.matchesRecipient("any-id", null))
    }

    @Test
    fun hubServerAndPagerClientExchangeTasksAndReactionsOverLocalTcp() {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        val group = PagerGroup(id = "grp-service", name = "Service")

        val registeredLatch = CountDownLatch(1)
        val syncedLatch = CountDownLatch(1)
        val taskReceivedLatch = CountDownLatch(1)
        val reactionReceivedLatch = CountDownLatch(1)

        val receivedTaskRef = AtomicReference<PagerTask?>()
        val receivedReactionRef = AtomicReference<TaskReaction?>()
        val syncedGroupsRef = AtomicReference<List<PagerGroup>>(emptyList())

        val server = PagerHubServer(
            requestedPort = 0,
            enableUdpBeacon = false,
            hubNameProvider = { "Test Hub" },
            onClientRegistered = { deviceId, name, groupId, _ ->
                if (deviceId == "phone-1" && name == "Lucas" && groupId == "grp-service") {
                    registeredLatch.countDown()
                }
            },
            onClientDisconnected = {},
            onReactionReceived = { _, reaction ->
                receivedReactionRef.set(reaction)
                reactionReceivedLatch.countDown()
            },
            directorySyncProvider = {
                PagerProtocol.WireMessage.DirectorySync(
                    hubName = "Test Hub",
                    groups = listOf(group),
                    assignedGroupId = "grp-service",
                    assignedName = "Lucas",
                    pendingTasks = emptyList()
                )
            }
        )

        val client = PagerClient(
            registrationProvider = {
                PagerProtocol.WireMessage.Register(
                    deviceId = "phone-1",
                    name = "Lucas",
                    groupId = "grp-service"
                )
            },
            onHubDiscovered = {},
            onConnectionStateChanged = { _: ClientConnectionState, _: String? -> },
            onDirectorySynced = { sync ->
                syncedGroupsRef.set(sync.groups)
                syncedLatch.countDown()
            },
            onTaskReceived = { task ->
                receivedTaskRef.set(task)
                taskReceivedLatch.countDown()
            }
        )

        try {
            val port = server.start(scope)
            assertTrue("Hub server should bind to a valid port", port > 0)

            client.connect("127.0.0.1", port, scope)

            assertTrue("Client should register on Hub", registeredLatch.await(5, TimeUnit.SECONDS))
            assertTrue("Client should receive DirectorySync", syncedLatch.await(5, TimeUnit.SECONDS))
            assertEquals(listOf(group), syncedGroupsRef.get())

            // Dispatch a task targeting the client's group
            val dispatchedTask = PagerTask(
                id = "live-task-1",
                title = "Tjek kaffemaskinen",
                description = "Fyld vand på maskinen",
                priority = TaskPriority.NORMAL,
                targets = listOf(TaskTarget(TargetType.GROUP, "grp-service", "Gruppe: Service"))
            )
            val reached = server.dispatchTask(dispatchedTask)
            assertEquals(1, reached)

            assertTrue("Phone client should receive dispatched task", taskReceivedLatch.await(5, TimeUnit.SECONDS))
            assertEquals("Tjek kaffemaskinen", receivedTaskRef.get()?.title)

            // Dispatch a task targeting a different person (should not reach phone-1)
            val otherTask = PagerTask(
                id = "live-task-other",
                title = "Til en anden",
                description = "",
                targets = listOf(TaskTarget(TargetType.PERSON, "phone-999", "Anden"))
            )
            assertEquals(0, server.dispatchTask(otherTask))

            // Send reaction back from Phone to Hub
            val reaction = TaskReaction(
                personId = "phone-1",
                personName = "Lucas",
                status = ReactionStatus.DONE,
                note = "Klaret!"
            )
            client.sendReaction(dispatchedTask.id, reaction, scope)

            assertTrue("Hub should receive reaction from Phone", reactionReceivedLatch.await(5, TimeUnit.SECONDS))
            assertEquals(ReactionStatus.DONE, receivedReactionRef.get()?.status)
            assertEquals("Klaret!", receivedReactionRef.get()?.note)
        } finally {
            client.shutdown()
            server.stop()
            scope.cancel()
        }
    }

    @Test
    fun storageJsonCodecsPreservePeopleGroupsAndTasks() {
        val groups = listOf(PagerGroup("g1", "Hold A"), PagerGroup("g2", "Teknik"))
        val people = listOf(PagerPerson("p1", "Lucas", "g1", isOnline = true, lastSeenIp = "192.168.1.228"))
        val decodedGroups = PagerProtocol.decodeGroups(PagerProtocol.encodeGroups(groups))
        val decodedPeople = PagerProtocol.decodePeople(PagerProtocol.encodePeople(people))

        assertEquals(groups, decodedGroups)
        assertEquals(1, decodedPeople.size)
        assertEquals("Lucas", decodedPeople[0].name)
        assertEquals("g1", decodedPeople[0].groupId)
        assertFalse("Persisted people always reload as offline until reconnected", decodedPeople[0].isOnline)
    }
}
