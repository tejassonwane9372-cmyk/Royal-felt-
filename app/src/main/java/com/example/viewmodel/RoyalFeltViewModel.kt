package com.example.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.DisputeTicket
import com.example.data.GameRoom
import com.example.data.GameType
import com.example.data.KycSubmission
import com.example.data.LeaderboardEntry
import com.example.data.MatchRecord
import com.example.data.MultiplayerRepository
import com.example.data.PaymentGateway
import com.example.data.ReferralEntry
import com.example.data.RoomEvent
import com.example.data.RoyalFeltRepository
import com.example.data.TransactionType
import com.example.data.UiState
import com.example.data.UserProfile
import com.example.data.WalletTransaction
import com.example.data.extractFirestoreRootError
import com.example.data.formatCurrency
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@OptIn(ExperimentalCoroutinesApi::class)
class RoyalFeltViewModel(
    private val repo: RoyalFeltRepository,
    private val multiplayerRepo: MultiplayerRepository,
    val currentUserId: String,
    val isAdminUser: Boolean
) : ViewModel() {

    private val _toastMessage = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val toastMessage: SharedFlow<String> = _toastMessage.asSharedFlow()

    private val _isBusy = MutableStateFlow(false)
    val isBusy: StateFlow<Boolean> = _isBusy.asStateFlow()

    private val _activeRoomId = MutableStateFlow<String?>(null)
    val activeRoomId: StateFlow<String?> = _activeRoomId.asStateFlow()

    init {
        viewModelScope.launch {
            repo.ensureUserProfile().onFailure { err ->
                _toastMessage.tryEmit(err.localizedMessage ?: "Failed to initialize profile")
            }
        }
    }

    val profileState: StateFlow<UiState<UserProfile?>> = repo.observeUserProfile(currentUserId)
        .map<UserProfile?, UiState<UserProfile?>> { UiState.Success(it) }
        .catch { err ->
            val root = extractFirestoreRootError(err) ?: throw err
            emit(UiState.Error(root.localizedMessage ?: "Failed to load profile"))
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), UiState.Loading)

    val transactionsState: StateFlow<UiState<List<WalletTransaction>>> = repo.observeTransactions(currentUserId)
        .map<List<WalletTransaction>, UiState<List<WalletTransaction>>> { UiState.Success(it) }
        .catch { err ->
            val root = extractFirestoreRootError(err) ?: throw err
            emit(UiState.Error(root.localizedMessage ?: "Failed to load transactions"))
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), UiState.Loading)

    val matchesState: StateFlow<UiState<List<MatchRecord>>> = repo.observeMatches(currentUserId)
        .map<List<MatchRecord>, UiState<List<MatchRecord>>> { UiState.Success(it) }
        .catch { err ->
            val root = extractFirestoreRootError(err) ?: throw err
            emit(UiState.Error(root.localizedMessage ?: "Failed to load match history"))
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), UiState.Loading)

    val referralsState: StateFlow<List<ReferralEntry>> = repo.observeReferrals(currentUserId)
        .catch { err ->
            extractFirestoreRootError(err) ?: throw err
            emit(emptyList())
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptyList())

    val kycState: StateFlow<KycSubmission?> = repo.observeKyc(currentUserId)
        .catch { err ->
            extractFirestoreRootError(err) ?: throw err
            emit(null)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), null)

    val disputesState: StateFlow<List<DisputeTicket>> = repo.observeDisputes(currentUserId)
        .catch { err ->
            extractFirestoreRootError(err) ?: throw err
            emit(emptyList())
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptyList())

    val roomsState: StateFlow<UiState<List<GameRoom>>> = multiplayerRepo.observeActiveRooms()
        .map<List<GameRoom>, UiState<List<GameRoom>>> { UiState.Success(it) }
        .catch { err ->
            val root = extractFirestoreRootError(err) ?: throw err
            emit(UiState.Error(root.localizedMessage ?: "Failed to load live tables"))
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), UiState.Loading)

    val leaderboardState: StateFlow<UiState<List<LeaderboardEntry>>> = repo.observeLeaderboard()
        .map<List<LeaderboardEntry>, UiState<List<LeaderboardEntry>>> { UiState.Success(it) }
        .catch { err ->
            val root = extractFirestoreRootError(err) ?: throw err
            emit(UiState.Error(root.localizedMessage ?: "Failed to load leaderboard"))
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), UiState.Loading)

    val activeRoomEvents: StateFlow<List<RoomEvent>> = _activeRoomId
        .flatMapLatest { roomId ->
            if (roomId.isNullOrBlank()) flowOf(emptyList())
            else multiplayerRepo.observeRoomEvents(roomId).catch { err ->
                extractFirestoreRootError(err) ?: throw err
                emit(emptyList())
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptyList())

    val currentProfile: UserProfile?
        get() = (profileState.value as? UiState.Success)?.data

    fun selectActiveRoom(roomId: String?) {
        _activeRoomId.value = roomId
    }

    fun deposit(amountCents: Long, gateway: PaymentGateway, channelLabel: String = gateway.label) {
        val profile = currentProfile ?: run {
            _toastMessage.tryEmit("Profile is still loading. Try again.")
            return
        }
        viewModelScope.launch {
            _isBusy.value = true
            repo.depositSandbox(profile, amountCents, gateway, channelLabel)
                .onSuccess { ref -> _toastMessage.tryEmit("Added ${amountCents.formatCurrency()} via $channelLabel • Ref $ref") }
                .onFailure { err -> _toastMessage.tryEmit(err.localizedMessage ?: "Deposit failed") }
            _isBusy.value = false
        }
    }

    fun recordPendingUpiDeposit(
        amountCents: Long,
        channelLabel: String,
        referenceId: String,
        upiStatus: String
    ) {
        val profile = currentProfile ?: run {
            _toastMessage.tryEmit("Profile is still loading. Try again.")
            return
        }
        viewModelScope.launch {
            _isBusy.value = true
            repo.recordPendingUpiDeposit(profile, amountCents, channelLabel, referenceId, upiStatus)
                .onSuccess { ref ->
                    _toastMessage.tryEmit(
                        "UPI response logged (Ref $ref). Awaiting server verification before real ₹ balance is credited."
                    )
                }
                .onFailure { err -> _toastMessage.tryEmit(err.localizedMessage ?: "Failed to record UPI transaction") }
            _isBusy.value = false
        }
    }

    fun withdraw(amountCents: Long, gateway: PaymentGateway, destinationHandle: String, channelLabel: String = gateway.label) {
        val profile = currentProfile ?: run {
            _toastMessage.tryEmit("Profile is still loading.")
            return
        }
        val oneHourAgoSec = (System.currentTimeMillis() / 1000L) - 3600L
        val recentCount = (transactionsState.value as? UiState.Success)?.data?.count {
            it.type == TransactionType.WITHDRAWAL.name && (it.createdAt?.seconds ?: 0L) >= oneHourAgoSec
        } ?: 0

        viewModelScope.launch {
            _isBusy.value = true
            repo.withdrawSandbox(profile, amountCents, gateway, destinationHandle, recentCount, channelLabel)
                .onSuccess { msg -> _toastMessage.tryEmit(msg) }
                .onFailure { err -> _toastMessage.tryEmit(err.localizedMessage ?: "Withdrawal failed") }
            _isBusy.value = false
        }
    }

    fun recordMatch(
        gameType: GameType,
        entryFeeCents: Long,
        payoutCents: Long,
        result: String,
        opponentSummary: String,
        scoreDetail: String,
        durationSeconds: Long,
        room: GameRoom? = null
    ) {
        val profile = currentProfile ?: return
        viewModelScope.launch {
            repo.recordMatchResult(
                profile = profile,
                gameType = gameType,
                entryFeeCents = entryFeeCents,
                payoutCents = payoutCents,
                result = result,
                opponentSummary = opponentSummary,
                scoreDetail = scoreDetail,
                durationSeconds = durationSeconds,
                roomId = room?.id
            ).onFailure { err ->
                _toastMessage.tryEmit(err.localizedMessage ?: "Unable to sync match result")
            }
            if (room != null && room.status != "FINISHED") {
                multiplayerRepo.finishRoom(
                    room = room,
                    profile = profile,
                    won = result == "WIN",
                    summary = "${profile.displayName}: $scoreDetail ($result)"
                )
            }
        }
    }

    fun createMultiplayerRoom(
        gameType: GameType,
        title: String,
        stakeCents: Long,
        maxPlayers: Long,
        isPrivate: Boolean = false,
        onCreated: (String) -> Unit
    ) {
        val profile = currentProfile ?: return
        viewModelScope.launch {
            _isBusy.value = true
            multiplayerRepo.createRoom(profile, gameType, title, stakeCents, maxPlayers, isPrivate)
                .onSuccess { roomId ->
                    _activeRoomId.value = roomId
                    _toastMessage.tryEmit(
                        if (isPrivate) "Private ${gameType.displayName} room created! Share the invite code."
                        else "Live ${gameType.displayName} table opened!"
                    )
                    onCreated(roomId)
                }
                .onFailure { err -> _toastMessage.tryEmit(err.localizedMessage ?: "Failed to create table") }
            _isBusy.value = false
        }
    }

    fun joinRoomByCode(inviteCode: String, onJoined: (GameRoom) -> Unit) {
        val profile = currentProfile ?: return
        viewModelScope.launch {
            _isBusy.value = true
            multiplayerRepo.joinRoomByInviteCode(inviteCode, profile)
                .onSuccess { room ->
                    _activeRoomId.value = room.id
                    _toastMessage.tryEmit("Joined private room: ${room.title}")
                    onJoined(room)
                }
                .onFailure { err -> _toastMessage.tryEmit(err.localizedMessage ?: "Invite code not found") }
            _isBusy.value = false
        }
    }

    fun joinMultiplayerRoom(room: GameRoom, onJoined: () -> Unit) {
        val profile = currentProfile ?: return
        viewModelScope.launch {
            _isBusy.value = true
            multiplayerRepo.joinRoom(room, profile)
                .onSuccess {
                    _activeRoomId.value = room.id
                    onJoined()
                }
                .onFailure { err -> _toastMessage.tryEmit(err.localizedMessage ?: "Could not join table") }
            _isBusy.value = false
        }
    }

    fun postRoomAction(room: GameRoom?, actionType: String, message: String, potDeltaCents: Long = 0L) {
        val profile = currentProfile ?: return
        val target = room ?: return
        viewModelScope.launch {
            multiplayerRepo.postRoomAction(target, profile, actionType, message, potDeltaCents)
        }
    }

    fun submitKyc(
        fullName: String,
        documentType: String,
        documentLast4: String,
        country: String,
        dateOfBirth: String,
        documentHint: String
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            repo.submitKyc(
                fullName = fullName,
                documentType = documentType,
                documentLast4 = documentLast4,
                country = country,
                dateOfBirth = dateOfBirth,
                documentHint = documentHint,
                existingSubmission = kycState.value
            ).onSuccess {
                _toastMessage.tryEmit("KYC submitted for admin review.")
            }.onFailure { err ->
                _toastMessage.tryEmit(err.localizedMessage ?: "Failed to submit KYC")
            }
            _isBusy.value = false
        }
    }

    fun applyReferralCode(code: String) {
        val profile = currentProfile ?: return
        viewModelScope.launch {
            _isBusy.value = true
            repo.applyReferralCode(profile, code)
                .onSuccess { msg -> _toastMessage.tryEmit(msg) }
                .onFailure { err -> _toastMessage.tryEmit(err.localizedMessage ?: "Could not apply referral code") }
            _isBusy.value = false
        }
    }

    fun claimDailyBonus() {
        val profile = currentProfile ?: return
        viewModelScope.launch {
            _isBusy.value = true
            repo.claimDailyBonus(profile)
                .onSuccess { msg -> _toastMessage.tryEmit(msg) }
                .onFailure { err -> _toastMessage.tryEmit(err.localizedMessage ?: "Bonus unavailable") }
            _isBusy.value = false
        }
    }

    fun submitDispute(match: MatchRecord, reason: String, description: String) {
        val profile = currentProfile ?: return
        viewModelScope.launch {
            _isBusy.value = true
            repo.submitDispute(profile, match, reason, description)
                .onSuccess { _toastMessage.tryEmit("Dispute ticket opened for admin review.") }
                .onFailure { err -> _toastMessage.tryEmit(err.localizedMessage ?: "Failed to open dispute") }
            _isBusy.value = false
        }
    }

    fun updateProfileDetails(displayName: String, phoneNumber: String) {
        viewModelScope.launch {
            _isBusy.value = true
            repo.updateProfileDetails(displayName, phoneNumber)
                .onSuccess {
                    currentProfile?.let { p ->
                        repo.syncLeaderboardEntry(p.copy(displayName = displayName.trim()))
                    }
                    _toastMessage.tryEmit("Profile details saved!")
                }
                .onFailure { err -> _toastMessage.tryEmit(err.localizedMessage ?: "Failed to update profile") }
            _isBusy.value = false
        }
    }

    fun deleteAccount(onDeleted: () -> Unit) {
        viewModelScope.launch {
            _isBusy.value = true
            repo.deleteAccountAndData()
                .onSuccess {
                    _toastMessage.tryEmit("Account and personal data deleted.")
                    onDeleted()
                }
                .onFailure { err ->
                    _toastMessage.tryEmit(err.localizedMessage ?: "Could not delete account.")
                }
            _isBusy.value = false
        }
    }

    fun showNotice(message: String) {
        _toastMessage.tryEmit(message)
    }

    private companion object {
        const val STOP_TIMEOUT_MS = 5000L
    }
}
