package io.github.andoryu07.meridiem.data

import org.json.JSONArray
import org.json.JSONObject

/** The whole database as one readable JSON file. */
data class Backup(val lists: List<TaskList>, val items: List<TaskItem>) {
    fun toJson(): String = JSONObject()
        .put("app", APP)
        .put("version", 1)
        .put("lists", JSONArray().apply {
            lists.forEach {
                put(JSONObject().put("id", it.id).put("name", it.name).put("emoji", it.emoji).put("position", it.position))
            }
        })
        .put("tasks", JSONArray().apply {
            items.forEach { (t, steps) ->
                put(
                    JSONObject()
                        .put("id", t.id).put("title", t.title).put("notes", t.notes)
                        .putOpt("listId", t.listId).putOpt("day", t.day).putOpt("minute", t.minute)
                        .putOpt("repeat", t.repeat).put("reminders", t.reminders)
                        .put("starred", t.starred).put("done", t.done)
                        .putOpt("completedAt", t.completedAt).put("createdAt", t.createdAt)
                        .put("steps", JSONArray().apply {
                            steps.sortedBy { it.position }.forEach {
                                put(JSONObject().put("title", it.title).put("done", it.done))
                            }
                        }),
                )
            }
        })
        .toString(2)

    companion object {
        private const val APP = "meridiem"

        private fun JSONObject.longOrNull(key: String) = if (isNull(key)) null else getLong(key)
        private fun JSONArray.objects() = (0 until length()).map { getJSONObject(it) }

        /** Throws when [text] isn't a Meridiem backup. */
        fun parse(text: String): Backup {
            val root = JSONObject(text)
            require(root.optString("app") == APP) { "Not a Meridiem backup" }
            val lists = root.getJSONArray("lists").objects().map {
                TaskList(it.getLong("id"), it.getString("name"), it.getString("emoji"), it.optInt("position"))
            }
            val items = root.getJSONArray("tasks").objects().map { o ->
                val id = o.getLong("id")
                TaskItem(
                    Task(
                        id = id,
                        title = o.getString("title"),
                        notes = o.optString("notes"),
                        listId = o.longOrNull("listId"),
                        day = o.longOrNull("day"),
                        minute = o.longOrNull("minute")?.toInt(),
                        repeat = if (o.isNull("repeat")) null else o.getString("repeat"),
                        reminders = o.optString("reminders"),
                        starred = o.optBoolean("starred"),
                        done = o.optBoolean("done"),
                        completedAt = o.longOrNull("completedAt"),
                        createdAt = o.getLong("createdAt"),
                    ),
                    o.getJSONArray("steps").objects().mapIndexed { i, s ->
                        Step(taskId = id, title = s.getString("title"), done = s.optBoolean("done"), position = i)
                    },
                )
            }
            return Backup(lists, items)
        }
    }
}
