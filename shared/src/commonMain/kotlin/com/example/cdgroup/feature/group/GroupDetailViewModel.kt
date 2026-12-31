package com.example.cdgroup.feature.group

import androidx.compose.runtime.Immutable
import androidx.lifecycle.viewModelScope
import com.example.cdgroup.data.SessionViewModel
import com.example.cdgroup.feature.common.GroupRules
import com.example.cdgroup.feature.common.GroupCurrency
import com.example.cdgroup.feature.common.firstCurrencySymbol
import com.example.cdgroup.platform.Photo
import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.auth.auth
import io.github.jan.supabase.postgrest.exception.PostgrestRestException
import io.github.jan.supabase.postgrest.from
import io.github.jan.supabase.postgrest.postgrest
import io.github.jan.supabase.storage.storage
import kotlinx.collections.immutable.PersistentList
import kotlinx.collections.immutable.PersistentMap
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.persistentMapOf
import kotlinx.collections.immutable.toPersistentList
import kotlinx.collections.immutable.toPersistentMap
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.Transient
import kotlin.time.Instant
import kotlin.uuid.ExperimentalUuidApi
import kotlin.uuid.Uuid
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import kotlinx.serialization.json.putJsonObject

@Serializable
@Immutable
data class GroupMember(
    @SerialName("user_id") val userId: String,
    @SerialName("full_name") val fullName: String? = null,
    val username: String? = null,
    @SerialName("is_teacher") val isTeacher: Boolean = false,
    @SerialName("avatar_path") val avatarPath: String? = null,
    @Transient val avatar: Photo? = null
)

@Serializable
private data class RankedBunBalance(
    @SerialName("student_id") val studentId: String,
    val place: Int,
    val balance: Int? = null
)

@Immutable
data class HomeworkStreaks(
    val scores: PersistentMap<String, Int>,
    val places: PersistentMap<String, Int>,
    val suggestions: PersistentList<HomeworkStreakSuggestion> = persistentListOf()
)

@Serializable
@Immutable
data class HomeworkStreakSuggestion(
    val id: String,
    @SerialName("student_id") val studentId: String
)

@Serializable
private data class RankedStreak(
    @SerialName("student_id") val studentId: String,
    val place: Int,
    val score: Int? = null
)

enum class GroupHomeworkSource { Manual, Discord, Unavailable }

@Immutable
data class HomeworkPublication(val id: String, val content: String, val deadline: Instant?)

@Immutable
data class HomeworkStreakSubmission(
    val id: String,
    val marks: PersistentMap<String, Boolean>,
    val suggestionIds: PersistentList<String>
)

@Immutable
data class GroupDetailState(
    val groupId: String? = null,
    val loading: Boolean = true,
    val saving: Boolean = false,
    val group: Group? = null,
    val draft: GroupDraft? = null,
    val members: PersistentList<GroupMember> = persistentListOf(),
    val removingMember: Boolean = false,
    val removeMemberError: String? = null,
    val bunBalances: PersistentMap<String, Int>? = null,
    val bunPlaces: PersistentMap<String, Int> = persistentMapOf(),
    val loadingBuns: Boolean = false,
    val bunLoadFailed: Boolean = false,
    val updatingBuns: Boolean = false,
    val bunUpdateError: String? = null,
    val pendingBunAdjustments: PersistentMap<String, PendingBunAdjustment> = persistentMapOf(),
    val streaks: HomeworkStreaks? = null,
    val streakBusy: Boolean = false,
    val pendingStreakSubmission: HomeworkStreakSubmission? = null,
    val streakError: String? = null,
    val homeworkSource: GroupHomeworkSource? = null,
    val publishingHomework: Boolean = false,
    val pendingPublication: HomeworkPublication? = null,
    val homeworkPublishError: Boolean = false,
    val error: String? = null
) {
    val editing: Boolean get() = draft != null
    val name: String get() = draft?.name ?: group?.name.orEmpty()
    val description: String get() = draft?.description ?: group?.description.orEmpty()
    val avatar: Photo? get() = if (draft != null) draft.avatar else group?.avatar
    val cover: Photo? get() = if (draft != null) draft.cover else group?.cover
    val badgeColor: String? get() = group?.badgeColor
    val emoji: String get() = draft?.emoji ?: group?.emoji ?: GroupCurrency.defaultEmoji
    val currencyName: String get() = draft?.currencyName ?: group?.currencyName ?: GroupCurrency.defaultName

    internal fun isReadyFor(groupId: String): Boolean =
        this.groupId == groupId && !loading && (editing || name.isNotEmpty())
}

class GroupDetailViewModel(
    private val client: SupabaseClient,
    private val repository: GroupRepository,
    private val bunAdjustments: BunAdjustmentRepository
) : SessionViewModel() {
    private val mutableState = MutableStateFlow(GroupDetailState())
    val state = combine(mutableState, repository.groups) { ui, groups ->
        ui.copy(group = groups.firstOrNull { it.id == ui.groupId })
    }.stateIn(viewModelScope, SharingStarted.Eagerly, GroupDetailState())
    private var groupLoadVersion = 0
    private val pendingPublications = mutableMapOf<String, HomeworkPublication>()
    private val pendingStreakSubmissions = mutableMapOf<String, HomeworkStreakSubmission>()

    private fun currentState() = mutableState.value.let { ui ->
        ui.copy(group = repository.groups.value.firstOrNull { it.id == ui.groupId })
    }

    fun clearRemoveMemberError() {
        mutableState.value = mutableState.value.copy(removeMemberError = null)
    }

    fun removeMember(studentId: String, onRemoved: () -> Unit) {
        val snapshot = currentState()
        val groupId = snapshot.groupId ?: return
        if (snapshot.removingMember || snapshot.members.none { it.userId == studentId && !it.isTeacher }) return
        mutableState.value = snapshot.copy(group = null, removingMember = true, removeMemberError = null)
        dataScope.launch {
            try {
                client.postgrest.rpc("remove_group_student", buildJsonObject {
                    put("p_group_id", groupId)
                    put("p_student_id", studentId)
                })
                if (mutableState.value.groupId == groupId) {
                    onRemoved()
                    load(groupId)
                }
            } catch (cause: CancellationException) {
                throw cause
            } catch (_: Exception) {
                val current = mutableState.value
                if (current.groupId == groupId) {
                    mutableState.value = current.copy(removingMember = false, removeMemberError = "Не удалось удалить ученика. Попробуй ещё раз")
                }
            }
        }
    }

    fun loadStreaks(groupId: String, includeHomeworkSuggestions: Boolean) =
        updateStreaks(groupId, includeHomeworkSuggestions)

    fun clearHomeworkPublishError() {
        mutableState.value = mutableState.value.copy(homeworkPublishError = false)
    }

    @OptIn(ExperimentalUuidApi::class)
    internal fun publishHomework(groupId: String, text: String, dueAt: Instant?, onPublished: () -> Unit) {
        val snapshot = currentState()
        val content = text.trim()
        if (snapshot.groupId != groupId || snapshot.homeworkSource != GroupHomeworkSource.Manual ||
            snapshot.publishingHomework || content.isEmpty() || content.length > GroupRules.homeworkMaxLength
        ) return

        val publication = pendingPublications.getOrPut(groupId) {
            HomeworkPublication(Uuid.random().toString(), content, dueAt)
        }
        val version = groupLoadVersion
        mutableState.value = snapshot.copy(
            group = null, publishingHomework = true, homeworkPublishError = false, pendingPublication = publication
        )
        dataScope.launch {
            try {
                client.postgrest.rpc("publish_group_homework", buildJsonObject {
                    put("p_group_id", groupId)
                    put("p_publication_id", publication.id)
                    put("p_content", publication.content)
                    put("p_due_at", publication.deadline?.let { JsonPrimitive(it.toString()) } ?: JsonNull)
                })
            } catch (cause: CancellationException) {
                throw cause
            } catch (cause: Exception) {
                if (version == groupLoadVersion) {
                    if ((cause as? PostgrestRestException)?.code in setOf("22023", "42501")) {
                        pendingPublications.remove(groupId)
                    }
                    mutableState.value = mutableState.value.copy(
                        publishingHomework = false, homeworkPublishError = true,
                        pendingPublication = pendingPublications[groupId]
                    )
                }
                return@launch
            }
            if (version == groupLoadVersion) {
                pendingPublications.remove(groupId)
                mutableState.value = mutableState.value.copy(publishingHomework = false, pendingPublication = null)
                onPublished()
            }
        }
    }

    @OptIn(ExperimentalUuidApi::class)
    fun reviewHomework(groupId: String, marks: Map<String, Boolean>, suggestionIds: List<String>, onSaved: () -> Unit) {
        val snapshot = currentState()
        if (!snapshot.isReadyFor(groupId) || snapshot.streakBusy) return
        val submission = pendingStreakSubmissions.getOrPut(groupId) {
            HomeworkStreakSubmission(Uuid.random().toString(), marks.toPersistentMap(), suggestionIds.toPersistentList())
        }
        mutableState.value = snapshot.copy(group = null, pendingStreakSubmission = submission)
        val version = groupLoadVersion
        val clearSubmission = {
            pendingStreakSubmissions.remove(groupId)
            mutableState.value = mutableState.value.copy(pendingStreakSubmission = null)
        }
        updateStreaks(groupId, includeHomeworkSuggestions = true, onRejected = clearSubmission) {
            client.postgrest.rpc("submit_group_homework_with_suggestions", buildJsonObject {
                put("p_group_id", groupId)
                put("p_submission_id", submission.id)
                putJsonObject("p_marks") { submission.marks.forEach { (id, done) -> put(id, done) } }
                putJsonArray("p_attempt_ids") { submission.suggestionIds.forEach { add(JsonPrimitive(it)) } }
            })
            if (version == groupLoadVersion) {
                clearSubmission()
                onSaved()
            }
        }
    }

    fun setStreak(groupId: String, studentId: String, value: Int) = updateStreaks(groupId, includeHomeworkSuggestions = true) {
        client.postgrest.rpc("set_group_homework_streak", buildJsonObject {
            put("p_group_id", groupId)
            put("p_student_id", studentId)
            put("p_value", value)
        })
    }

    private fun updateStreaks(
        groupId: String,
        includeHomeworkSuggestions: Boolean,
        onRejected: () -> Unit = {},
        change: (suspend () -> Unit)? = null
    ) {
        val snapshot = currentState()
        if (!snapshot.isReadyFor(groupId) || snapshot.streakBusy) return
        val version = groupLoadVersion
        mutableState.value = snapshot.copy(group = null, streakBusy = true, streakError = null)
        dataScope.launch {
            var changeSaved = false
            try {
                change?.invoke()
                changeSaved = change != null
                val streaks = coroutineScope {
                    val ranking = async {
                        client.postgrest.rpc("get_group_streak_ranking", buildJsonObject {
                            put("p_group_id", groupId)
                        }).decodeList<RankedStreak>()
                    }
                    val suggestions = if (includeHomeworkSuggestions) {
                        client.postgrest.rpc("get_group_streak_homework_suggestions", buildJsonObject {
                            put("p_group_id", groupId)
                        }).decodeList<HomeworkStreakSuggestion>()
                    } else emptyList()
                    val rows = ranking.await()
                    HomeworkStreaks(
                        scores = rows.mapNotNull { row -> row.score?.let { row.studentId to it } }.toMap().toPersistentMap(),
                        places = rows.associate { it.studentId to it.place }.toPersistentMap(),
                        suggestions = suggestions.toPersistentList()
                    )
                }
                val current = mutableState.value
                if (version == groupLoadVersion) {
                    mutableState.value = current.copy(streaks = streaks, streakBusy = false)
                }
            } catch (cause: CancellationException) {
                throw cause
            } catch (cause: Exception) {
                if (version == groupLoadVersion) {
                    val code = (cause as? PostgrestRestException)?.code
                    if (!changeSaved && code in setOf("PT409", "22023", "42501")) onRejected()
                    mutableState.value = mutableState.value.copy(
                        streakBusy = false,
                        streakError = when {
                            changeSaved -> "Изменение сохранено, но не удалось обновить стрики. Повтори загрузку"
                            code == "PT409" -> "Отметки уже изменились. Обнови стрики перед сохранением."
                            change == null -> "Не удалось загрузить стрики"
                            else -> "Не удалось подтвердить сохранение. Попробуй ещё раз"
                        }
                    )
                }
            }
        }
    }

    private fun pendingBunAdjustments(groupId: String): PersistentMap<String, PendingBunAdjustment> {
        val actor = client.auth.currentUserOrNull()?.id ?: return persistentMapOf()
        return mutableState.value.members.mapNotNull { member ->
            bunAdjustments.pending(actor, groupId, member.userId)?.let { member.userId to it }
        }.toMap().toPersistentMap()
    }

    fun loadBuns(groupId: String) {
        val snapshot = currentState()
        if (!snapshot.isReadyFor(groupId) || snapshot.loadingBuns || snapshot.updatingBuns) return
        val version = groupLoadVersion
        mutableState.value = snapshot.copy(group = null, loadingBuns = true, bunLoadFailed = false)
        dataScope.launch {
            try {
                val ranking = client.postgrest.rpc("get_group_bun_ranking", buildJsonObject {
                    put("p_group_id", groupId)
                }).decodeList<RankedBunBalance>()
                if (version == groupLoadVersion) {
                    mutableState.value = mutableState.value.copy(
                        bunBalances = ranking.mapNotNull { row -> row.balance?.let { row.studentId to it } }
                            .toMap().toPersistentMap(),
                        bunPlaces = ranking.associate { it.studentId to it.place }.toPersistentMap(),
                        loadingBuns = false,
                        pendingBunAdjustments = pendingBunAdjustments(groupId)
                    )
                }
            } catch (cause: CancellationException) {
                throw cause
            } catch (_: Exception) {
                if (version == groupLoadVersion) {
                    mutableState.value = mutableState.value.copy(loadingBuns = false, bunLoadFailed = true)
                }
            }
        }
    }

    internal suspend fun loadBunHistory(groupId: String, studentId: String, before: BunHistoryEntry?): List<BunHistoryEntry> =
        client.postgrest.rpc("get_group_bun_history", buildJsonObject {
            put("p_group_id", groupId)
            put("p_student_id", studentId)
            if (before != null) {
                put("p_before_at", before.createdAt)
                put("p_before_operation", before.operationId)
                put("p_before_actor", before.actorId)
            }
        }).decodeList<BunHistoryEntry>()

    fun clearBunUpdateError() {
        mutableState.value = mutableState.value.copy(bunUpdateError = null)
    }

    fun adjustBuns(studentId: String, delta: Int, reason: String?, onSuccess: () -> Unit) {
        val snapshot = currentState()
        val groupId = snapshot.groupId ?: return
        if (!snapshot.isReadyFor(groupId) || snapshot.loadingBuns || snapshot.updatingBuns || delta == 0) return
        val actor = client.auth.currentUserOrNull()?.id ?: return
        val version = groupLoadVersion
        mutableState.value = snapshot.copy(group = null, updatingBuns = true, bunUpdateError = null)
        dataScope.launch {
            var saved = false
            try {
                val balance = bunAdjustments.adjust(actor, groupId, studentId, delta, reason)
                saved = true
                if (version == groupLoadVersion) {
                    val current = mutableState.value
                    mutableState.value = current.copy(
                        bunBalances = (current.bunBalances ?: persistentMapOf()).put(balance.studentId, balance.balance),
                        pendingBunAdjustments = pendingBunAdjustments(groupId)
                    )
                    onSuccess()
                }
                // The server owns ranking rules, including ties and visibility of balances.
                val ranking = client.postgrest.rpc("get_group_bun_ranking", buildJsonObject {
                    put("p_group_id", groupId)
                }).decodeList<RankedBunBalance>()
                val current = mutableState.value
                if (version == groupLoadVersion) {
                    mutableState.value = current.copy(
                        bunBalances = ranking.mapNotNull { row -> row.balance?.let { row.studentId to it } }
                            .toMap().toPersistentMap(),
                        bunPlaces = ranking.associate { it.studentId to it.place }.toPersistentMap(),
                        updatingBuns = false,
                        bunLoadFailed = false
                    )
                }
            } catch (cause: CancellationException) {
                throw cause
            } catch (_: Exception) {
                val current = mutableState.value
                if (version == groupLoadVersion) {
                    mutableState.value = current.copy(
                        updatingBuns = false,
                        bunLoadFailed = saved,
                        pendingBunAdjustments = runCatching { pendingBunAdjustments(groupId) }
                            .getOrDefault(current.pendingBunAdjustments),
                        bunUpdateError = if (saved) null else "Не удалось подтвердить изменение. Повторите попытку"
                    )
                }
            }
        }
    }

    fun load(groupId: String) {
        val version = ++groupLoadVersion
        cancelRequests()
        mutableState.value = GroupDetailState(
            groupId = groupId, pendingPublication = pendingPublications[groupId],
            pendingStreakSubmission = pendingStreakSubmissions[groupId]
        )
        dataScope.launch {
            try {
                val (members, homeworkSource) = coroutineScope {
                    val group = async { repository.load(groupId) }
                    val source = async { loadHomeworkSource(groupId) }
                    val participants = client.postgrest.rpc(
                        "get_group_participants_with_avatars", buildJsonObject { put("p_group_id", groupId) }
                    ).decodeList<GroupMember>()
                    val downloads = Semaphore(6)
                    val membersWithPhotos = participants.map { member ->
                        async {
                            val photo = member.avatarPath?.let { path ->
                                try {
                                    downloads.withPermit { client.storage["avatars"].downloadAuthenticated(path) }
                                } catch (cause: CancellationException) {
                                    throw cause
                                } catch (_: Exception) {
                                    null
                                }
                            }
                            member.copy(avatar = photo?.let(::Photo))
                        }
                    }.awaitAll().toPersistentList()
                    group.await()
                    membersWithPhotos to source.await()
                }
                if (version == groupLoadVersion) {
                    repository.setParticipantCount(groupId, members.size)
                    mutableState.value = GroupDetailState(
                        groupId = groupId, loading = false, members = members,
                        homeworkSource = homeworkSource, pendingPublication = pendingPublications[groupId],
                        pendingStreakSubmission = pendingStreakSubmissions[groupId]
                    )
                }
            } catch (cause: Throwable) {
                if (cause is CancellationException) throw cause
                if (version == groupLoadVersion) mutableState.value = mutableState.value.copy(
                    loading = false, error = "Не удалось загрузить группу"
                )
            }
        }
    }

    private suspend fun loadHomeworkSource(groupId: String): GroupHomeworkSource = try {
        val discordGroup = client.from("discord_homework_groups").select {
            filter { eq("group_id", groupId) }
        }.decodeList<JsonObject>().isNotEmpty()
        if (discordGroup) GroupHomeworkSource.Discord else GroupHomeworkSource.Manual
    } catch (cause: CancellationException) {
        throw cause
    } catch (_: Exception) {
        GroupHomeworkSource.Unavailable
    }

    fun reset() {
        ++groupLoadVersion
        cancelRequests()
        pendingPublications.clear()
        pendingStreakSubmissions.clear()
        mutableState.value = GroupDetailState()
    }

    fun edit() {
        val current = currentState()
        val group = current.group ?: return
        if (!current.loading && !current.saving) {
            mutableState.value = mutableState.value.copy(draft = current.draft ?: GroupDraft(group), error = null)
        }
    }

    fun cancel() {
        if (!mutableState.value.saving) mutableState.value = mutableState.value.copy(draft = null, error = null)
    }

    private fun updateDraft(change: (GroupDraft) -> GroupDraft) {
        if (mutableState.value.saving) return
        val current = currentState()
        val draft = current.draft ?: current.group?.let(::GroupDraft) ?: return
        mutableState.value = mutableState.value.copy(draft = change(draft), error = null)
    }

    fun setName(value: String) = updateDraft { it.copy(name = value.take(GroupRules.nameMaxLength)) }
    fun setDescription(value: String) = updateDraft { it.copy(description = value.take(GroupRules.descriptionMaxLength)) }
    fun setCurrencyEmoji(value: String) = updateDraft { it.copy(emoji = firstCurrencySymbol(value)) }
    fun setCurrencyName(value: String) = updateDraft { it.copy(currencyName = value.take(GroupCurrency.nameMaxLength)) }
    fun removeAvatar() = updateDraft { it.copy(avatar = null, avatarChanged = false, avatarRemoved = true) }
    fun removeCover() = updateDraft { it.copy(cover = null, coverChanged = false, coverRemoved = true) }

    fun setAvatar(bytes: ByteArray?) {
        if (bytes == null) mutableState.value = mutableState.value.copy(error = "Не удалось открыть фото")
        else updateDraft { it.copy(avatar = Photo(bytes), avatarChanged = true, avatarRemoved = false) }
    }

    fun setCover(bytes: ByteArray?) {
        if (bytes == null) mutableState.value = mutableState.value.copy(error = "Не удалось открыть фото")
        else updateDraft { it.copy(cover = Photo(bytes), coverChanged = true, coverRemoved = false) }
    }

    fun save(onSaved: () -> Unit = {}) {
        val snapshot = mutableState.value
        val id = snapshot.groupId ?: return
        val draft = snapshot.draft ?: return
        if (draft.name.isBlank()) {
            mutableState.value = snapshot.copy(group = null, error = "Введите название группы")
            return
        }
        if (!GroupCurrency.isValid(draft.emoji, draft.currencyName)) {
            mutableState.value = snapshot.copy(error = "Укажите символ и название валюты")
            return
        }
        if (snapshot.saving) return
        mutableState.value = snapshot.copy(group = null, saving = true, error = null)
        dataScope.launch {
            try {
                repository.save(id, draft)
                mutableState.value = mutableState.value.copy(saving = false, draft = null)
                onSaved()
            } catch (cause: CancellationException) {
                throw cause
            } catch (_: Exception) {
                mutableState.value = mutableState.value.copy(saving = false, error = "Не удалось сохранить группу")
            }
        }
    }
}
