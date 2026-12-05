package com.gyan.agentx.database

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface AgentDao {

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(agent: AgentEntity)

    @Update
    suspend fun update(agent: AgentEntity)

    @Delete
    suspend fun delete(agent: AgentEntity)

    @Query("SELECT * FROM agents ORDER BY updatedAt DESC")
    fun getAll(): Flow<List<AgentEntity>>

    @Query("SELECT * FROM agents WHERE id = :id")
    fun getById(id: String): Flow<AgentEntity?>

    @Query("SELECT * FROM agents WHERE id = :id")
    suspend fun getByIdOnce(id: String): AgentEntity?

    @Query("DELETE FROM agents WHERE id = :id")
    suspend fun deleteById(id: String)

    @Query("SELECT COUNT(*) FROM agents")
    fun count(): Flow<Int>
}
