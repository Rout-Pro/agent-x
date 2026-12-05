package com.gyan.agentx.database

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface TaskRunDao {

    @Insert
    suspend fun insertRun(run: TaskRunEntity)

    @Update
    suspend fun updateRun(run: TaskRunEntity)

    @Query("SELECT * FROM task_runs ORDER BY createdAt DESC")
    fun getAllRuns(): Flow<List<TaskRunEntity>>

    @Query("SELECT * FROM task_runs WHERE id = :id")
    fun getRunById(id: String): Flow<TaskRunEntity?>

    @Query("SELECT * FROM task_runs WHERE id = :id")
    suspend fun getRunByIdOnce(id: String): TaskRunEntity?

    @Query("SELECT COUNT(*) FROM task_runs")
    fun countRuns(): Flow<Int>

    @Query("DELETE FROM task_runs WHERE id = :id")
    suspend fun deleteRunById(id: String)

    @Insert
    suspend fun insertStep(step: TaskStepEntity)

    @Update
    suspend fun updateStep(step: TaskStepEntity)

    @Query("SELECT * FROM task_steps WHERE taskRunId = :runId ORDER BY orderIndex ASC")
    fun getStepsForRun(runId: String): Flow<List<TaskStepEntity>>

    @Query("SELECT * FROM task_steps WHERE taskRunId = :runId ORDER BY orderIndex ASC")
    suspend fun getStepsForRunOnce(runId: String): List<TaskStepEntity>

    @Query("SELECT * FROM task_steps WHERE id = :id")
    suspend fun getStepByIdOnce(id: String): TaskStepEntity?
}
