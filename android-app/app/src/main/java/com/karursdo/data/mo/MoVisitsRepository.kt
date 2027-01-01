package com.karursdo.data.mo

import com.karursdo.data.db.MoBeatDao
import com.karursdo.data.db.MoProgrammeDao
import com.karursdo.data.db.UserAccountDao
import com.karursdo.data.repo.MoBeatSeed
import com.karursdo.data.repo.SessionManager
import com.karursdo.data.repo.UserDataRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject
import javax.inject.Singleton

/** One live [MoVisits.State], shared by Home and the Mail Overseer screens. Null until first read. */
@Singleton
class MoVisitsRepository @Inject constructor(
    beatDao: MoBeatDao,
    programmeDao: MoProgrammeDao,
    accountDao: UserAccountDao,
    private val userRepo: UserDataRepository,
    private val session: SessionManager
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    val state: StateFlow<MoVisits.State?> = combine(
        beatDao.byBeat(MoBeatSeed.MO_I),
        beatDao.byBeat(MoBeatSeed.MO_II),
        programmeDao.allActive(),
        userRepo.globalPrefsFlow("mo_"),
        accountDao.all()
    ) { i, ii, progs, prefs, users ->
        MoVisits.state(i + ii, progs, prefs.associate { it.key to it.value }, users.associate { it.username to it.displayName })
    }.stateIn(scope, SharingStarted.WhileSubscribed(5000), null)

    suspend fun saveFix(st: MoVisits.State, p: MoVisits.Period, beatI: String, beatII: String) =
        userRepo.setGlobalPref(
            MoVisits.FIX_PREFIX + p.id,
            MoVisits.encode(
                MoVisits.Fix(beatI, beatII, MoVisits.MOS.associateWith { st.name(it) }, session.authorName().orEmpty())
            )
        )
}
