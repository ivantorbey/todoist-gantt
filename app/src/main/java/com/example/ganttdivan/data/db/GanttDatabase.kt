package com.example.ganttdivan.data.db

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
import kotlinx.coroutines.flow.Flow

@Dao
interface GanttDao {
    @Query("SELECT * FROM projects ORDER BY childOrder") fun projects(): Flow<List<ProjectEntity>>
    @Query("SELECT * FROM sections") fun sections(): Flow<List<SectionEntity>>
    @Query("SELECT * FROM tasks") fun tasks(): Flow<List<TaskEntity>>
    @Query("SELECT * FROM tasks WHERE id = :id") suspend fun task(id: String): TaskEntity?

    @Upsert suspend fun upsertTask(task: TaskEntity)

    @Query("DELETE FROM projects") suspend fun clearProjects()
    @Query("DELETE FROM sections") suspend fun clearSections()
    @Query("DELETE FROM tasks") suspend fun clearTasks()
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun insertProjects(p: List<ProjectEntity>)
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun insertSections(s: List<SectionEntity>)
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun insertTasks(t: List<TaskEntity>)

    @Transaction
    suspend fun replaceAll(p: List<ProjectEntity>, s: List<SectionEntity>, t: List<TaskEntity>) {
        clearProjects(); clearSections(); clearTasks()
        insertProjects(p); insertSections(s); insertTasks(t)
    }
}

@Database(entities = [ProjectEntity::class, SectionEntity::class, TaskEntity::class], version = 1, exportSchema = false)
abstract class GanttDatabase : RoomDatabase() {
    abstract fun dao(): GanttDao

    companion object {
        fun create(context: Context) =
            Room.databaseBuilder(context, GanttDatabase::class.java, "gantt.db")
                .fallbackToDestructiveMigration(dropAllTables = true)
                .build()
    }
}
