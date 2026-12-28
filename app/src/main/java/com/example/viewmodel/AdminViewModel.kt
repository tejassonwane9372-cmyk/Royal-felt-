package com.example.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.AccountStatus
import com.example.data.AdminRepository
import com.example.data.DisputeTicket
import com.example.data.FraudAlert
import com.example.data.KycSubmission
import com.example.data.UserProfile
import com.example.data.WalletTransaction
import com.example.data.extractFirestoreRootError
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class AdminViewModel(
    private val adminRepo: AdminRepository
) : ViewModel() {

    private val _notice = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val notice: SharedFlow<String> = _notice.asSharedFlow()

    val isAuthorized: Boolean = adminRepo.isCurrentUserAdmin()

    val users: StateFlow<List<UserProfile>> = adminRepo.observeAllUsers()
        .catch { err -> extractFirestoreRootError(err) ?: throw err; emit(emptyList()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val kycSubmissions: StateFlow<List<KycSubmission>> = adminRepo.observeAllKyc()
        .catch { err -> extractFirestoreRootError(err) ?: throw err; emit(emptyList()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val disputes: StateFlow<List<DisputeTicket>> = adminRepo.observeAllDisputes()
        .catch { err -> extractFirestoreRootError(err) ?: throw err; emit(emptyList()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val fraudAlerts: StateFlow<List<FraudAlert>> = adminRepo.observeAllFraudAlerts()
        .catch { err -> extractFirestoreRootError(err) ?: throw err; emit(emptyList()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val transactions: StateFlow<List<WalletTransaction>> = adminRepo.observeAllTransactions()
        .catch { err -> extractFirestoreRootError(err) ?: throw err; emit(emptyList()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    fun reviewKyc(userId: String, approve: Boolean, note: String) {
        viewModelScope.launch {
            adminRepo.reviewKyc(userId, approve, note)
                .onSuccess { _notice.tryEmit(if (approve) "KYC approved." else "KYC rejected.") }
                .onFailure { _notice.tryEmit(it.localizedMessage ?: "Review failed") }
        }
    }

    fun setAccountStatus(userId: String, status: AccountStatus) {
        viewModelScope.launch {
            adminRepo.updateAccountStatus(userId, status)
                .onSuccess { _notice.tryEmit("Account set to ${status.label}") }
                .onFailure { _notice.tryEmit(it.localizedMessage ?: "Update failed") }
        }
    }

    fun resolveDispute(dispute: DisputeTicket, refund: Boolean, note: String) {
        val target = users.value.firstOrNull { it.userId == dispute.userId }
        viewModelScope.launch {
            adminRepo.resolveDispute(dispute, refund, note, target)
                .onSuccess { _notice.tryEmit(if (refund) "Dispute resolved & refunded." else "Dispute rejected.") }
                .onFailure { _notice.tryEmit(it.localizedMessage ?: "Resolution failed") }
        }
    }

    fun updateFraudAlert(alertId: String, status: String) {
        viewModelScope.launch {
            adminRepo.updateFraudAlertStatus(alertId, status)
                .onSuccess { _notice.tryEmit("Alert marked $status") }
                .onFailure { _notice.tryEmit(it.localizedMessage ?: "Failed to update alert") }
        }
    }

    fun updateTransactionStatus(txId: String, status: String) {
        viewModelScope.launch {
            adminRepo.updateTransactionStatus(txId, status)
                .onSuccess { _notice.tryEmit("Payout marked $status") }
                .onFailure { _notice.tryEmit(it.localizedMessage ?: "Failed to update transaction") }
        }
    }
}
