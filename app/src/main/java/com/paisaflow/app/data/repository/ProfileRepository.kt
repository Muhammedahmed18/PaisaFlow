package com.paisaflow.app.data.repository

import com.paisaflow.app.data.db.ProfileDao
import com.paisaflow.app.data.db.ProfileEntity
import java.time.Clock
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class ProfileRepository(
    private val dao: ProfileDao,
    private val clock: Clock,
) {
    fun observeOpeningBalancePaisa(): Flow<Long> =
        dao.observe().map { it?.openingBalancePaisa ?: 0L }

    suspend fun setOpeningBalancePaisa(amountPaisa: Long) {
        require(amountPaisa >= 0) { "Opening balance cannot be negative" }
        dao.upsert(ProfileEntity(openingBalancePaisa = amountPaisa, updatedAt = clock.millis()))
    }
}
