package com.example.data.local.dao

import androidx.paging.PagingSource
import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import com.example.data.local.AnimalStatus
import com.example.data.local.Species
import com.example.data.local.entities.AiRecordEntity
import com.example.data.local.entities.AnimalEntity
import com.example.data.local.entities.CalvingRecordEntity
import com.example.data.local.entities.CustomGroupEntity
import com.example.data.local.entities.HeatRecordEntity
import com.example.data.local.entities.PregnancyLossRecordEntity
import com.example.data.local.entities.PregnancyTestEntity
import com.example.data.local.entities.TransitionMonitoringLogEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface HerdBreedingDao {
    // Animals + Paging + FTS4 Search
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAnimal(animal: AnimalEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAnimals(animals: List<AnimalEntity>)

    @Query("SELECT * FROM animals WHERE farmerId = :farmerId AND isDeleted = 0 AND status NOT IN ('SOLD','DECEASED','TRANSFERRED') ORDER BY healthScore ASC, name ASC")
    fun observeActiveAnimals(farmerId: String): Flow<List<AnimalEntity>>

    @Query("SELECT * FROM animals WHERE farmerId = :farmerId AND isDeleted = 0 AND status IN ('SOLD','DECEASED','TRANSFERRED') ORDER BY statusChangedDateMs DESC")
    fun observeArchivedAnimals(farmerId: String): Flow<List<AnimalEntity>>

    @Query("SELECT * FROM animals WHERE farmerId = :farmerId AND isDeleted = 0 ORDER BY name ASC")
    suspend fun getAllAnimalsOnce(farmerId: String): List<AnimalEntity>

    @Query("SELECT * FROM animals WHERE animalId = :animalId LIMIT 1")
    fun observeAnimal(animalId: String): Flow<AnimalEntity?>

    @Query("SELECT * FROM animals WHERE animalId = :animalId LIMIT 1")
    suspend fun getAnimal(animalId: String): AnimalEntity?

    @Query("SELECT * FROM animals WHERE farmerId = :farmerId AND isDeleted = 0 AND (earTag = :tag OR previousTagsJson LIKE '%' || :tag || '%') LIMIT 1")
    suspend fun findAnimalByAnyTag(farmerId: String, tag: String): AnimalEntity?

    @Query("SELECT * FROM animals WHERE farmerId = :farmerId AND isDeleted = 0 AND status NOT IN ('SOLD','DECEASED','TRANSFERRED') ORDER BY name ASC")
    fun pagingActiveAnimals(farmerId: String): PagingSource<Int, AnimalEntity>

    @Query(
        """
        SELECT animals.* FROM animals
        JOIN animals_fts ON animals.rowid = animals_fts.rowid
        WHERE animals.farmerId = :farmerId AND animals.isDeleted = 0 AND animals_fts MATCH :ftsQuery
        LIMIT 80
        """
    )
    suspend fun searchAnimalsFts(farmerId: String, ftsQuery: String): List<AnimalEntity>

    @Query("SELECT COUNT(*) FROM animals WHERE farmerId = :farmerId AND isDeleted = 0 AND status NOT IN ('SOLD','DECEASED','TRANSFERRED')")
    fun observeActiveHerdCount(farmerId: String): Flow<Int>

    @Query("SELECT * FROM animals WHERE farmerId = :farmerId AND damId = :damId AND isDeleted = 0")
    fun observeOffspring(farmerId: String, damId: String): Flow<List<AnimalEntity>>

    // Custom Groups
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertCustomGroup(group: CustomGroupEntity)

    @Query("SELECT * FROM custom_groups WHERE farmerId = :farmerId AND isDeleted = 0 ORDER BY tier ASC, name ASC")
    fun observeCustomGroups(farmerId: String): Flow<List<CustomGroupEntity>>

    @Query("DELETE FROM custom_groups WHERE groupId = :groupId")
    suspend fun deleteCustomGroup(groupId: String)

    @Query("UPDATE animals SET customGroupId = :newGroupId WHERE farmerId = :farmerId AND customGroupId = :oldGroupId")
    suspend fun reassignAnimalsGroup(farmerId: String, oldGroupId: String, newGroupId: String?)

    // Heat Records
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertHeatRecord(record: HeatRecordEntity)

    @Query("SELECT * FROM heat_records WHERE farmerId = :farmerId AND isDeleted = 0 ORDER BY heatDetectedAt DESC")
    fun observeHeatRecords(farmerId: String): Flow<List<HeatRecordEntity>>

    @Query("SELECT * FROM heat_records WHERE farmerId = :farmerId AND animalId = :animalId AND isDeleted = 0 ORDER BY heatDetectedAt DESC")
    fun observeHeatsForAnimal(farmerId: String, animalId: String): Flow<List<HeatRecordEntity>>

    // AI Records
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAiRecord(record: AiRecordEntity)

    @Query("SELECT * FROM ai_records WHERE farmerId = :farmerId AND isDeleted = 0 ORDER BY aiTimestamp DESC")
    fun observeAiRecords(farmerId: String): Flow<List<AiRecordEntity>>

    @Query("SELECT * FROM ai_records WHERE farmerId = :farmerId AND animalId = :animalId AND isDeleted = 0 ORDER BY aiTimestamp DESC")
    fun observeAiForAnimal(farmerId: String, animalId: String): Flow<List<AiRecordEntity>>

    @Query("SELECT * FROM ai_records WHERE farmerId = :farmerId AND animalId = :animalId AND pdResult = 'PENDING' AND isDeleted = 0 ORDER BY aiTimestamp DESC LIMIT 1")
    suspend fun getLatestPendingAi(farmerId: String, animalId: String): AiRecordEntity?

    // Pregnancy Tests
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertPregnancyTest(test: PregnancyTestEntity)

    @Query("SELECT * FROM pregnancy_tests WHERE farmerId = :farmerId AND isDeleted = 0 ORDER BY testDate DESC")
    fun observePregnancyTests(farmerId: String): Flow<List<PregnancyTestEntity>>

    // Calving Records
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertCalvingRecord(record: CalvingRecordEntity)

    @Query("SELECT * FROM calving_records WHERE farmerId = :farmerId AND isDeleted = 0 ORDER BY calvingDate DESC")
    fun observeCalvings(farmerId: String): Flow<List<CalvingRecordEntity>>

    // Close-Up V11.10 Transition Monitoring
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertTransitionLog(log: TransitionMonitoringLogEntity)

    @Query("SELECT * FROM transition_monitoring_logs WHERE farmerId = :farmerId AND isDeleted = 0 ORDER BY loggedAt DESC")
    fun observeTransitionLogs(farmerId: String): Flow<List<TransitionMonitoringLogEntity>>

    // PLM v3.4.0 Pregnancy Loss
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertPregnancyLoss(record: PregnancyLossRecordEntity)

    @Query("SELECT * FROM pregnancy_loss_records WHERE farmerId = :farmerId AND isDeleted = 0 ORDER BY lossDate DESC")
    fun observePregnancyLosses(farmerId: String): Flow<List<PregnancyLossRecordEntity>>

    @Query("SELECT COUNT(*) FROM pregnancy_loss_records WHERE farmerId = :farmerId AND isDeleted = 0 AND lossDate >= :sinceEpochMs")
    fun observeLossCountSince(farmerId: String, sinceEpochMs: Long): Flow<Int>

    // Cascading Soft Delete & Debug Purge
    @Query("UPDATE animals SET isDeleted = :deleted, deletedAt = :deletedAt WHERE animalId = :animalId")
    suspend fun setAnimalSoftDeleted(animalId: String, deleted: Boolean, deletedAt: Long?)

    @Query("DELETE FROM animals WHERE farmerId = :farmerId AND isMockData = 1")
    suspend fun deleteMockAnimals(farmerId: String)

    @Query("DELETE FROM heat_records WHERE farmerId = :farmerId AND isMockData = 1")
    suspend fun deleteMockHeats(farmerId: String)

    @Query("DELETE FROM ai_records WHERE farmerId = :farmerId AND isMockData = 1")
    suspend fun deleteMockAis(farmerId: String)

    @Query("DELETE FROM pregnancy_tests WHERE farmerId = :farmerId AND isMockData = 1")
    suspend fun deleteMockPds(farmerId: String)

    @Query("DELETE FROM calving_records WHERE farmerId = :farmerId AND isMockData = 1")
    suspend fun deleteMockCalvings(farmerId: String)

    @Query("DELETE FROM transition_monitoring_logs WHERE farmerId = :farmerId AND isMockData = 1")
    suspend fun deleteMockTransitionLogs(farmerId: String)

    @Query("DELETE FROM pregnancy_loss_records WHERE farmerId = :farmerId AND isMockData = 1")
    suspend fun deleteMockLosses(farmerId: String)
}
