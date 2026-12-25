package io.github.andoryu07.meridiem.data

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.Transaction
import androidx.room.Upsert
import androidx.sqlite.db.SupportSQLiteDatabase
import kotlinx.coroutines.flow.Flow

@Dao
interface MeridiemDao {
    @Transaction
    @Query("SELECT * FROM tasks")
    fun observeAll(): Flow<List<TaskItem>>

    @Transaction
    @Query("SELECT * FROM tasks")
    suspend fun all(): List<TaskItem>

    @Query("SELECT * FROM tasks WHERE done = 0")
    suspend fun open(): List<Task>

    @Transaction
    @Query("SELECT * FROM tasks WHERE id = :id")
    suspend fun item(id: Long): TaskItem?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(task: Task): Long

    @Upsert
    suspend fun upsert(task: Task): Long

    @Query("DELETE FROM tasks WHERE id = :id")
    suspend fun deleteTask(id: Long)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSteps(steps: List<Step>)

    @Query("DELETE FROM steps WHERE taskId = :taskId")
    suspend fun deleteSteps(taskId: Long)

    @Query("UPDATE steps SET done = :done WHERE id = :id")
    suspend fun setStepDone(id: Long, done: Boolean)

    @Query("UPDATE tasks SET snoozeUntil = :until WHERE id = :id")
    suspend fun snooze(id: Long, until: Long?)

    @Query("SELECT * FROM lists ORDER BY position, id")
    fun observeLists(): Flow<List<TaskList>>

    @Query("SELECT * FROM lists ORDER BY position, id")
    suspend fun lists(): List<TaskList>

    @Upsert
    suspend fun upsertList(list: TaskList): Long

    @Query("DELETE FROM lists WHERE id = :id")
    suspend fun deleteList(id: Long)

    @Query("UPDATE tasks SET listId = NULL WHERE listId = :id")
    suspend fun clearList(id: Long)

    @Query("DELETE FROM tasks")
    suspend fun wipeTasks()

    @Query("DELETE FROM steps")
    suspend fun wipeSteps()

    @Query("DELETE FROM lists")
    suspend fun wipeLists()
}

@Database(entities = [Task::class, Step::class, TaskList::class], version = 1, exportSchema = true)
abstract class MeridiemDb : RoomDatabase() {
    abstract fun dao(): MeridiemDao

    companion object {
        fun open(context: Context): MeridiemDb =
            Room.databaseBuilder(context, MeridiemDb::class.java, "meridiem.db")
                .addCallback(object : Callback() {
                    override fun onCreate(db: SupportSQLiteDatabase) {
                        db.execSQL("INSERT INTO lists (name, emoji, position) VALUES ('Personal', '🏡', 0)")
                        db.execSQL("INSERT INTO lists (name, emoji, position) VALUES ('Work', '💼', 1)")
                    }
                })
                .build()
    }
}
