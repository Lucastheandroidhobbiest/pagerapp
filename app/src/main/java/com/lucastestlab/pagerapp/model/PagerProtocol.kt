package com.lucastestlab.pagerapp.model

/**
 * Netværksprotokol (NDJSON over lokal TCP + UDP-opdagelse) og JSON-serialisering til lokal lagring.
 * Ren Kotlin uden eksterne JSON-biblioteker, så den kører identisk på Android og i JVM-enhedstests.
 */
object PagerProtocol {
    const val HUB_TCP_PORT = 8765
    const val DISCOVERY_UDP_PORT = 8766
    const val BEACON_PREFIX = "PAGER_HUB_V1"

    sealed class WireMessage {
        data class Register(
            val deviceId: String,
            val name: String,
            val groupId: String?
        ) : WireMessage()

        data class DirectorySync(
            val hubName: String,
            val groups: List<PagerGroup>,
            val assignedGroupId: String?,
            val assignedName: String?,
            val pendingTasks: List<PagerTask>
        ) : WireMessage()

        data class TaskDispatch(
            val task: PagerTask
        ) : WireMessage()

        data class TaskReactionUpdate(
            val taskId: String,
            val reaction: TaskReaction
        ) : WireMessage()

        data class Ping(val timestamp: Long) : WireMessage()
        data class Pong(val timestamp: Long) : WireMessage()
    }

    fun encodeBeacon(hubName: String, tcpPort: Int): String {
        val safeName = hubName.replace("\n", " ").replace("|", " ").trim()
        return "$BEACON_PREFIX|$tcpPort|$safeName"
    }

    fun decodeBeacon(payload: String, senderHost: String, nowMillis: Long = System.currentTimeMillis()): DiscoveredHub? {
        val parts = payload.trim().split("|", limit = 3)
        if (parts.size < 3 || parts[0] != BEACON_PREFIX) return null
        val port = parts[1].toIntOrNull() ?: return null
        val name = parts[2].ifBlank { "Central Hub" }
        return DiscoveredHub(
            hubName = name,
            host = senderHost,
            port = port,
            lastSeenMillis = nowMillis
        )
    }

    fun encodeWireMessage(message: WireMessage): String {
        val map: Map<String, Any?> = when (message) {
            is WireMessage.Register -> linkedMapOf(
                "type" to "REGISTER",
                "deviceId" to message.deviceId,
                "name" to message.name,
                "groupId" to message.groupId
            )
            is WireMessage.DirectorySync -> linkedMapOf(
                "type" to "DIRECTORY_SYNC",
                "hubName" to message.hubName,
                "groups" to message.groups.map(::groupToMap),
                "assignedGroupId" to message.assignedGroupId,
                "assignedName" to message.assignedName,
                "pendingTasks" to message.pendingTasks.map(::taskToMap)
            )
            is WireMessage.TaskDispatch -> linkedMapOf(
                "type" to "TASK_DISPATCH",
                "task" to taskToMap(message.task)
            )
            is WireMessage.TaskReactionUpdate -> linkedMapOf(
                "type" to "TASK_REACTION",
                "taskId" to message.taskId,
                "reaction" to reactionToMap(message.reaction)
            )
            is WireMessage.Ping -> linkedMapOf(
                "type" to "PING",
                "ts" to message.timestamp
            )
            is WireMessage.Pong -> linkedMapOf(
                "type" to "PONG",
                "ts" to message.timestamp
            )
        }
        return SimpleJson.stringify(map)
    }

    fun decodeWireMessage(line: String): WireMessage? {
        val root = SimpleJson.parseObject(line) ?: return null
        return when (root["type"] as? String) {
            "REGISTER" -> {
                val deviceId = root["deviceId"] as? String ?: return null
                val name = root["name"] as? String ?: ""
                val groupId = root["groupId"] as? String
                WireMessage.Register(deviceId, name, groupId)
            }
            "DIRECTORY_SYNC" -> {
                val hubName = root["hubName"] as? String ?: "Central Hub"
                val groups = (root["groups"] as? List<*>)?.mapNotNull { mapToGroup(it) } ?: emptyList()
                val assignedGroupId = root["assignedGroupId"] as? String
                val assignedName = root["assignedName"] as? String
                val pendingTasks = (root["pendingTasks"] as? List<*>)?.mapNotNull { mapToTask(it) } ?: emptyList()
                WireMessage.DirectorySync(hubName, groups, assignedGroupId, assignedName, pendingTasks)
            }
            "TASK_DISPATCH" -> {
                val task = mapToTask(root["task"]) ?: return null
                WireMessage.TaskDispatch(task)
            }
            "TASK_REACTION" -> {
                val taskId = root["taskId"] as? String ?: return null
                val reaction = mapToReaction(root["reaction"]) ?: return null
                WireMessage.TaskReactionUpdate(taskId, reaction)
            }
            "PING" -> WireMessage.Ping((root["ts"] as? Number)?.toLong() ?: 0L)
            "PONG" -> WireMessage.Pong((root["ts"] as? Number)?.toLong() ?: 0L)
            else -> null
        }
    }

    fun encodeGroups(groups: List<PagerGroup>): String =
        SimpleJson.stringify(groups.map(::groupToMap))

    fun decodeGroups(raw: String): List<PagerGroup> =
        SimpleJson.parseArray(raw)?.mapNotNull { mapToGroup(it) } ?: emptyList()

    fun encodePeople(people: List<PagerPerson>): String =
        SimpleJson.stringify(people.map(::personToMap))

    fun decodePeople(raw: String): List<PagerPerson> =
        SimpleJson.parseArray(raw)?.mapNotNull { mapToPerson(it) } ?: emptyList()

    fun encodeTasks(tasks: List<PagerTask>): String =
        SimpleJson.stringify(tasks.map(::taskToMap))

    fun decodeTasks(raw: String): List<PagerTask> =
        SimpleJson.parseArray(raw)?.mapNotNull { mapToTask(it) } ?: emptyList()

    private fun groupToMap(group: PagerGroup): Map<String, Any?> = linkedMapOf(
        "id" to group.id,
        "name" to group.name
    )

    private fun mapToGroup(value: Any?): PagerGroup? {
        val m = value as? Map<*, *> ?: return null
        val id = m["id"] as? String ?: return null
        val name = m["name"] as? String ?: return null
        return PagerGroup(id = id, name = name)
    }

    private fun personToMap(person: PagerPerson): Map<String, Any?> = linkedMapOf(
        "id" to person.id,
        "name" to person.name,
        "groupId" to person.groupId,
        "lastSeenIp" to person.lastSeenIp
    )

    private fun mapToPerson(value: Any?): PagerPerson? {
        val m = value as? Map<*, *> ?: return null
        val id = m["id"] as? String ?: return null
        val name = m["name"] as? String ?: return null
        val groupId = m["groupId"] as? String
        val lastSeenIp = m["lastSeenIp"] as? String ?: ""
        return PagerPerson(id = id, name = name, groupId = groupId, isOnline = false, lastSeenIp = lastSeenIp)
    }

    private fun targetToMap(target: TaskTarget): Map<String, Any?> = linkedMapOf(
        "type" to target.type.name,
        "id" to target.id,
        "label" to target.label
    )

    private fun mapToTarget(value: Any?): TaskTarget? {
        val m = value as? Map<*, *> ?: return null
        val typeName = m["type"] as? String ?: return null
        val type = runCatching { TargetType.valueOf(typeName) }.getOrNull() ?: return null
        val id = m["id"] as? String ?: return null
        val label = m["label"] as? String ?: ""
        return TaskTarget(type = type, id = id, label = label)
    }

    private fun reactionToMap(reaction: TaskReaction): Map<String, Any?> = linkedMapOf(
        "personId" to reaction.personId,
        "personName" to reaction.personName,
        "status" to reaction.status.name,
        "note" to reaction.note,
        "updatedAtMillis" to reaction.updatedAtMillis
    )

    private fun mapToReaction(value: Any?): TaskReaction? {
        val m = value as? Map<*, *> ?: return null
        val personId = m["personId"] as? String ?: return null
        val personName = m["personName"] as? String ?: ""
        val statusName = m["status"] as? String ?: return null
        val status = runCatching { ReactionStatus.valueOf(statusName) }.getOrNull() ?: return null
        val note = m["note"] as? String ?: ""
        val updated = (m["updatedAtMillis"] as? Number)?.toLong() ?: 0L
        return TaskReaction(personId, personName, status, note, updated)
    }

    private fun taskToMap(task: PagerTask): Map<String, Any?> = linkedMapOf(
        "id" to task.id,
        "title" to task.title,
        "description" to task.description,
        "priority" to task.priority.name,
        "targets" to task.targets.map(::targetToMap),
        "createdAtMillis" to task.createdAtMillis,
        "senderName" to task.senderName,
        "reactions" to task.reactions.values.map(::reactionToMap)
    )

    private fun mapToTask(value: Any?): PagerTask? {
        val m = value as? Map<*, *> ?: return null
        val id = m["id"] as? String ?: return null
        val title = m["title"] as? String ?: ""
        val description = m["description"] as? String ?: ""
        val priorityName = m["priority"] as? String ?: TaskPriority.NORMAL.name
        val priority = runCatching { TaskPriority.valueOf(priorityName) }.getOrDefault(TaskPriority.NORMAL)
        val targets = (m["targets"] as? List<*>)?.mapNotNull { mapToTarget(it) } ?: emptyList()
        val createdAtMillis = (m["createdAtMillis"] as? Number)?.toLong() ?: 0L
        val senderName = m["senderName"] as? String ?: "Central Hub"
        val reactionsList = (m["reactions"] as? List<*>)?.mapNotNull { mapToReaction(it) } ?: emptyList()
        val reactionsMap = reactionsList.associateBy { it.personId }
        return PagerTask(
            id = id,
            title = title,
            description = description,
            priority = priority,
            targets = targets,
            createdAtMillis = createdAtMillis,
            senderName = senderName,
            reactions = reactionsMap
        )
    }
}

/**
 * Kompakt, selvstændig JSON-parser og serializer uden eksterne afhængigheder.
 */
object SimpleJson {

    fun stringify(value: Any?): String {
        val sb = StringBuilder()
        writeValue(value, sb)
        return sb.toString()
    }

    private fun writeValue(value: Any?, sb: StringBuilder) {
        when (value) {
            null -> sb.append("null")
            is Boolean -> sb.append(value)
            is Number -> sb.append(value)
            is String -> writeString(value, sb)
            is Map<*, *> -> {
                sb.append('{')
                var first = true
                for ((k, v) in value) {
                    if (!first) sb.append(',')
                    first = false
                    writeString(k.toString(), sb)
                    sb.append(':')
                    writeValue(v, sb)
                }
                sb.append('}')
            }
            is Iterable<*> -> {
                sb.append('[')
                var first = true
                for (item in value) {
                    if (!first) sb.append(',')
                    first = false
                    writeValue(item, sb)
                }
                sb.append(']')
            }
            else -> writeString(value.toString(), sb)
        }
    }

    private fun writeString(s: String, sb: StringBuilder) {
        sb.append('"')
        for (ch in s) {
            when (ch) {
                '"' -> sb.append("\\\"")
                '\\' -> sb.append("\\\\")
                '\b' -> sb.append("\\b")
                '\u000C' -> sb.append("\\f")
                '\n' -> sb.append("\\n")
                '\r' -> sb.append("\\r")
                '\t' -> sb.append("\\t")
                else -> {
                    if (ch.code < 0x20) {
                        sb.append(String.format("\\u%04x", ch.code))
                    } else {
                        sb.append(ch)
                    }
                }
            }
        }
        sb.append('"')
    }

    @Suppress("UNCHECKED_CAST")
    fun parseObject(input: String): Map<String, Any?>? {
        if (input.isBlank()) return null
        return runCatching { Parser(input).parseRoot() as? Map<String, Any?> }.getOrNull()
    }

    fun parseArray(input: String): List<Any?>? {
        if (input.isBlank()) return null
        return runCatching { Parser(input).parseRoot() as? List<Any?> }.getOrNull()
    }

    private class Parser(private val src: String) {
        private var pos = 0

        fun parseRoot(): Any? {
            skipWhitespace()
            val result = parseValue()
            skipWhitespace()
            return result
        }

        private fun parseValue(): Any? {
            skipWhitespace()
            if (pos >= src.length) error("Unexpected EOF")
            return when (src[pos]) {
                '{' -> parseObject()
                '[' -> parseArray()
                '"' -> parseString()
                't' -> parseLiteral("true", true)
                'f' -> parseLiteral("false", false)
                'n' -> parseLiteral("null", null)
                '-', in '0'..'9' -> parseNumber()
                else -> error("Unexpected char '${src[pos]}' at $pos")
            }
        }

        private fun parseObject(): Map<String, Any?> {
            pos++ // '{'
            val map = linkedMapOf<String, Any?>()
            skipWhitespace()
            if (pos < src.length && src[pos] == '}') {
                pos++
                return map
            }
            while (pos < src.length) {
                skipWhitespace()
                val key = parseString()
                skipWhitespace()
                requireChar(':')
                val value = parseValue()
                map[key] = value
                skipWhitespace()
                if (pos < src.length && src[pos] == ',') {
                    pos++
                } else if (pos < src.length && src[pos] == '}') {
                    pos++
                    return map
                } else {
                    error("Expected ',' or '}' at $pos")
                }
            }
            error("Unterminated object")
        }

        private fun parseArray(): List<Any?> {
            pos++ // '['
            val list = mutableListOf<Any?>()
            skipWhitespace()
            if (pos < src.length && src[pos] == ']') {
                pos++
                return list
            }
            while (pos < src.length) {
                list.add(parseValue())
                skipWhitespace()
                if (pos < src.length && src[pos] == ',') {
                    pos++
                } else if (pos < src.length && src[pos] == ']') {
                    pos++
                    return list
                } else {
                    error("Expected ',' or ']' at $pos")
                }
            }
            error("Unterminated array")
        }

        private fun parseString(): String {
            requireChar('"')
            val sb = StringBuilder()
            while (pos < src.length) {
                val ch = src[pos++]
                when (ch) {
                    '"' -> return sb.toString()
                    '\\' -> {
                        if (pos >= src.length) error("Unterminated escape")
                        when (val esc = src[pos++]) {
                            '"' -> sb.append('"')
                            '\\' -> sb.append('\\')
                            '/' -> sb.append('/')
                            'b' -> sb.append('\b')
                            'f' -> sb.append('\u000C')
                            'n' -> sb.append('\n')
                            'r' -> sb.append('\r')
                            't' -> sb.append('\t')
                            'u' -> {
                                val hex = src.substring(pos, pos + 4)
                                pos += 4
                                sb.append(hex.toInt(16).toChar())
                            }
                            else -> sb.append(esc)
                        }
                    }
                    else -> sb.append(ch)
                }
            }
            error("Unterminated string")
        }

        private fun parseNumber(): Number {
            val start = pos
            if (src[pos] == '-') pos++
            while (pos < src.length && src[pos].isDigit()) pos++
            var isFloat = false
            if (pos < src.length && src[pos] == '.') {
                isFloat = true
                pos++
                while (pos < src.length && src[pos].isDigit()) pos++
            }
            if (pos < src.length && (src[pos] == 'e' || src[pos] == 'E')) {
                isFloat = true
                pos++
                if (pos < src.length && (src[pos] == '+' || src[pos] == '-')) pos++
                while (pos < src.length && src[pos].isDigit()) pos++
            }
            val token = src.substring(start, pos)
            return if (isFloat) token.toDouble() else token.toLong()
        }

        private fun parseLiteral(literal: String, value: Any?): Any? {
            if (!src.startsWith(literal, pos)) error("Expected $literal at $pos")
            pos += literal.length
            return value
        }

        private fun requireChar(expected: Char) {
            if (pos >= src.length || src[pos] != expected) error("Expected '$expected' at $pos")
            pos++
        }

        private fun skipWhitespace() {
            while (pos < src.length && src[pos].isWhitespace()) pos++
        }
    }
}
