package com.pikaa.ai.ui.backup

import android.content.ContentResolver
import android.net.Uri
import android.provider.OpenableColumns
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.pikaa.ai.data.backup.BackupCryptoEngine
import com.pikaa.ai.data.backup.BackupInspectionResult
import com.pikaa.ai.data.backup.BackupRestoreManager
import com.pikaa.ai.data.backup.LockedBackupEnvelope
import com.pikaa.ai.data.backup.ParsedBackupArchive
import com.pikaa.ai.domain.model.BackupArchiveSummary
import com.pikaa.ai.domain.model.BackupCategory
import com.pikaa.ai.domain.model.BackupEncryptionMode
import com.pikaa.ai.domain.model.BackupException
import com.pikaa.ai.domain.model.BackupExportSummary
import com.pikaa.ai.domain.model.BackupLocalInventory
import com.pikaa.ai.domain.model.BackupProgressState
import com.pikaa.ai.domain.model.BackupRestoreReport
import com.pikaa.ai.domain.model.DuplicateHandlingPolicy
import com.pikaa.ai.domain.model.PassphraseStrength
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class BackupCenterTab {
    EXPORT,
    RESTORE
}

data class BackupRestoreUiState(
    val activeTab: BackupCenterTab = BackupCenterTab.EXPORT,
    val isLoadingInventory: Boolean = true,
    val inventory: BackupLocalInventory = BackupLocalInventory(),

    // Export controls
    val selectedExportCategories: Set<BackupCategory> = BackupCategory.entries.toSet(),
    val encryptionMode: BackupEncryptionMode = BackupEncryptionMode.ENCRYPTED_AES_GCM,
    val exportPassphrase: String = "",
    val exportConfirmPassphrase: String = "",
    val exportPassphraseStrength: PassphraseStrength = PassphraseStrength.EMPTY,
    val lastExportSummary: BackupExportSummary? = null,

    // Restore controls
    val selectedFileName: String? = null,
    val lockedEnvelope: LockedBackupEnvelope? = null,
    val unlockPassphrase: String = "",
    val inspectedSummary: BackupArchiveSummary? = null,
    val selectedRestoreCategories: Set<BackupCategory> = emptySet(),
    val duplicatePolicy: DuplicateHandlingPolicy = DuplicateHandlingPolicy.SKIP_DUPLICATES,
    val lastRestoreReport: BackupRestoreReport? = null,

    // Shared progress & error feedback
    val progress: BackupProgressState? = null,
    val errorMessage: String? = null,
    val statusBanner: String? = null
) {
    val isBusy: Boolean get() = progress != null

    val exportPassphraseValid: Boolean
        get() = encryptionMode == BackupEncryptionMode.STANDARD_JSON ||
            (exportPassphrase.length >= BackupCryptoEngine.MIN_PASSPHRASE_LENGTH &&
                exportPassphrase == exportConfirmPassphrase)

    val canStartExport: Boolean
        get() = !isBusy && selectedExportCategories.isNotEmpty() && exportPassphraseValid

    val canStartRestore: Boolean
        get() = !isBusy && inspectedSummary != null && selectedRestoreCategories.isNotEmpty()
}

class BackupRestoreViewModel(
    private val manager: BackupRestoreManager
) : ViewModel() {

    private val _uiState = MutableStateFlow(BackupRestoreUiState())
    val uiState: StateFlow<BackupRestoreUiState> = _uiState.asStateFlow()

    // Kept outside Compose state snapshot to avoid unnecessary recompositions on large archives
    private var verifiedArchive: ParsedBackupArchive? = null
    private var activeJob: Job? = null

    init {
        refreshInventory()
    }

    fun refreshInventory() {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoadingInventory = true) }
            runCatching { manager.loadLocalInventory() }
                .onSuccess { inv ->
                    _uiState.update {
                        it.copy(isLoadingInventory = false, inventory = inv)
                    }
                }
                .onFailure {
                    _uiState.update { it.copy(isLoadingInventory = false) }
                }
        }
    }

    fun selectTab(tab: BackupCenterTab) {
        _uiState.update { it.copy(activeTab = tab, errorMessage = null) }
    }

    fun toggleExportCategory(category: BackupCategory) {
        _uiState.update { state ->
            val updated = state.selectedExportCategories.toMutableSet()
            if (!updated.add(category)) {
                updated.remove(category)
            }
            state.copy(selectedExportCategories = updated, errorMessage = null)
        }
    }

    fun selectAllExportCategories(selectAll: Boolean) {
        _uiState.update {
            it.copy(
                selectedExportCategories = if (selectAll) BackupCategory.entries.toSet() else emptySet(),
                errorMessage = null
            )
        }
    }

    fun setEncryptionMode(mode: BackupEncryptionMode) {
        _uiState.update {
            it.copy(encryptionMode = mode, errorMessage = null)
        }
    }

    fun updateExportPassphrase(value: String) {
        val bounded = value.take(128)
        _uiState.update {
            it.copy(
                exportPassphrase = bounded,
                exportPassphraseStrength = manager.evaluatePassphraseStrength(bounded),
                errorMessage = null
            )
        }
    }

    fun updateExportConfirmPassphrase(value: String) {
        _uiState.update {
            it.copy(exportConfirmPassphrase = value.take(128), errorMessage = null)
        }
    }

    fun suggestedExportFileName(): String =
        manager.suggestedFileName(_uiState.value.encryptionMode)

    fun exportToUri(contentResolver: ContentResolver, uri: Uri) {
        val snapshot = _uiState.value
        if (!snapshot.canStartExport) {
            _uiState.update {
                it.copy(
                    errorMessage = if (snapshot.selectedExportCategories.isEmpty()) {
                        "Select at least one data category to back up."
                    } else {
                        "Enter and confirm a passphrase of at least ${BackupCryptoEngine.MIN_PASSPHRASE_LENGTH} characters."
                    }
                )
            }
            return
        }

        activeJob?.cancel()
        val passphraseChars = if (snapshot.encryptionMode == BackupEncryptionMode.ENCRYPTED_AES_GCM) {
            snapshot.exportPassphrase.toCharArray()
        } else {
            null
        }
        val fileName = resolveDisplayName(contentResolver, uri) ?: suggestedExportFileName()

        activeJob = viewModelScope.launch {
            val thisJob = currentCoroutineContext()[Job]
            _uiState.update {
                it.copy(
                    errorMessage = null,
                    statusBanner = null,
                    lastExportSummary = null,
                    progress = BackupProgressState("Starting backup…", 0.05f)
                )
            }
            try {
                val outStream = contentResolver.openOutputStream(uri)
                    ?: throw IllegalStateException("Android could not open the selected file destination.")
                val summary = outStream.use { stream ->
                    manager.exportBackupToStream(
                        outputStream = stream,
                        fileName = fileName,
                        selectedCategories = snapshot.selectedExportCategories,
                        encryptionMode = snapshot.encryptionMode,
                        passphrase = passphraseChars,
                        onProgress = { progress ->
                            _uiState.update { it.copy(progress = progress) }
                        }
                    )
                }
                _uiState.update {
                    it.copy(
                        progress = null,
                        lastExportSummary = summary,
                        // Clear sensitive passphrase buffers from UI memory once exported
                        exportPassphrase = "",
                        exportConfirmPassphrase = "",
                        exportPassphraseStrength = PassphraseStrength.EMPTY,
                        statusBanner = if (summary.isEncrypted) {
                            "Encrypted backup saved safely as ${summary.fileName}."
                        } else {
                            "Backup saved as ${summary.fileName}."
                        }
                    )
                }
            } catch (cancel: CancellationException) {
                if (activeJob == thisJob) {
                    _uiState.update { it.copy(progress = null) }
                }
                throw cancel
            } catch (err: BackupException) {
                _uiState.update { it.copy(progress = null, errorMessage = err.message) }
            } catch (err: Exception) {
                _uiState.update {
                    it.copy(
                        progress = null,
                        errorMessage = err.message ?: "Backup export failed. Please try another save location."
                    )
                }
            } finally {
                passphraseChars?.fill('\u0000')
            }
        }
    }

    fun inspectImportUri(contentResolver: ContentResolver, uri: Uri) {
        activeJob?.cancel()
        verifiedArchive = null
        val fileName = resolveDisplayName(contentResolver, uri) ?: "Selected backup"

        activeJob = viewModelScope.launch {
            val thisJob = currentCoroutineContext()[Job]
            _uiState.update {
                it.copy(
                    activeTab = BackupCenterTab.RESTORE,
                    selectedFileName = fileName,
                    lockedEnvelope = null,
                    unlockPassphrase = "",
                    inspectedSummary = null,
                    selectedRestoreCategories = emptySet(),
                    lastRestoreReport = null,
                    errorMessage = null,
                    statusBanner = null,
                    progress = BackupProgressState("Opening backup file…", 0.10f)
                )
            }
            try {
                val inputStream = contentResolver.openInputStream(uri)
                    ?: throw IllegalStateException("Android could not read the selected backup file.")
                val result = inputStream.use { stream ->
                    manager.inspectBackupStream(
                        inputStream = stream,
                        onProgress = { progress ->
                            _uiState.update { it.copy(progress = progress) }
                        }
                    )
                }
                when (result) {
                    is BackupInspectionResult.NeedsPassphrase -> {
                        _uiState.update {
                            it.copy(
                                progress = null,
                                lockedEnvelope = result.lockedEnvelope,
                                statusBanner = "Encrypted backup detected. Enter your passphrase to inspect & restore."
                            )
                        }
                    }
                    is BackupInspectionResult.Ready -> {
                        verifiedArchive = result.archive
                        _uiState.update {
                            it.copy(
                                progress = null,
                                inspectedSummary = result.summary,
                                selectedRestoreCategories = result.summary.availableCategories,
                                statusBanner = "Backup validated cleanly. Select categories below to restore."
                            )
                        }
                    }
                }
            } catch (cancel: CancellationException) {
                if (activeJob == thisJob) {
                    _uiState.update { it.copy(progress = null) }
                }
                throw cancel
            } catch (err: BackupException) {
                _uiState.update { it.copy(progress = null, errorMessage = err.message) }
            } catch (err: Exception) {
                _uiState.update {
                    it.copy(
                        progress = null,
                        errorMessage = err.message ?: "Unable to read the selected backup file."
                    )
                }
            }
        }
    }

    fun updateUnlockPassphrase(value: String) {
        _uiState.update { it.copy(unlockPassphrase = value.take(128), errorMessage = null) }
    }

    fun unlockSelectedBackup() {
        val locked = _uiState.value.lockedEnvelope ?: return
        val passChars = _uiState.value.unlockPassphrase.toCharArray()
        if (passChars.isEmpty()) {
            _uiState.update { it.copy(errorMessage = "Enter your backup passphrase to unlock this file.") }
            return
        }

        activeJob?.cancel()
        activeJob = viewModelScope.launch {
            val thisJob = currentCoroutineContext()[Job]
            _uiState.update {
                it.copy(
                    errorMessage = null,
                    progress = BackupProgressState("Decrypting archive…", 0.25f)
                )
            }
            try {
                val ready = manager.unlockEncryptedBackup(
                    locked = locked,
                    passphrase = passChars,
                    onProgress = { progress ->
                        _uiState.update { it.copy(progress = progress) }
                    }
                )
                verifiedArchive = ready.archive
                _uiState.update {
                    it.copy(
                        progress = null,
                        lockedEnvelope = null,
                        unlockPassphrase = "",
                        inspectedSummary = ready.summary,
                        selectedRestoreCategories = ready.summary.availableCategories,
                        statusBanner = "AES-256 backup unlocked & verified. Choose categories to restore."
                    )
                }
            } catch (cancel: CancellationException) {
                if (activeJob == thisJob) {
                    _uiState.update { it.copy(progress = null) }
                }
                throw cancel
            } catch (err: BackupException) {
                _uiState.update { it.copy(progress = null, errorMessage = err.message) }
            } catch (err: Exception) {
                _uiState.update {
                    it.copy(
                        progress = null,
                        errorMessage = err.message ?: "Failed to decrypt backup file."
                    )
                }
            } finally {
                passChars.fill('\u0000')
            }
        }
    }

    fun toggleRestoreCategory(category: BackupCategory) {
        _uiState.update { state ->
            val available = state.inspectedSummary?.availableCategories ?: return@update state
            if (category !in available) return@update state
            val updated = state.selectedRestoreCategories.toMutableSet()
            if (!updated.add(category)) {
                updated.remove(category)
            }
            state.copy(selectedRestoreCategories = updated, errorMessage = null)
        }
    }

    fun selectAllRestoreCategories(selectAll: Boolean) {
        _uiState.update { state ->
            val available = state.inspectedSummary?.availableCategories ?: emptySet()
            state.copy(
                selectedRestoreCategories = if (selectAll) available else emptySet(),
                errorMessage = null
            )
        }
    }

    fun setDuplicatePolicy(policy: DuplicateHandlingPolicy) {
        _uiState.update { it.copy(duplicatePolicy = policy) }
    }

    fun executeSelectiveRestore() {
        val archive = verifiedArchive ?: return
        val selected = _uiState.value.selectedRestoreCategories
        val policy = _uiState.value.duplicatePolicy
        if (selected.isEmpty()) {
            _uiState.update { it.copy(errorMessage = "Select at least one category to restore.") }
            return
        }

        activeJob?.cancel()
        activeJob = viewModelScope.launch {
            val thisJob = currentCoroutineContext()[Job]
            _uiState.update {
                it.copy(
                    errorMessage = null,
                    statusBanner = null,
                    lastRestoreReport = null,
                    progress = BackupProgressState("Preparing restore…", 0.08f)
                )
            }
            try {
                val report = manager.restoreSelectedCategories(
                    archive = archive,
                    selectedCategories = selected,
                    duplicatePolicy = policy,
                    onProgress = { progress ->
                        _uiState.update { it.copy(progress = progress) }
                    }
                )
                _uiState.update {
                    it.copy(
                        progress = null,
                        lastRestoreReport = report,
                        statusBanner = buildString {
                            append("Restore complete: ${report.totalRestored} restored")
                            if (report.totalUpdated > 0) append(", ${report.totalUpdated} updated")
                            if (report.totalSkippedDuplicates > 0) append(", ${report.totalSkippedDuplicates} duplicates skipped")
                            append(".")
                        }
                    )
                }
                refreshInventory()
            } catch (cancel: CancellationException) {
                if (activeJob == thisJob) {
                    _uiState.update { it.copy(progress = null) }
                }
                throw cancel
            } catch (err: BackupException) {
                _uiState.update { it.copy(progress = null, errorMessage = err.message) }
            } catch (err: Exception) {
                _uiState.update {
                    it.copy(
                        progress = null,
                        errorMessage = err.message ?: "Restore failed safely without partial changes."
                    )
                }
            }
        }
    }

    fun resetImportSelection() {
        verifiedArchive = null
        _uiState.update {
            it.copy(
                selectedFileName = null,
                lockedEnvelope = null,
                unlockPassphrase = "",
                inspectedSummary = null,
                selectedRestoreCategories = emptySet(),
                lastRestoreReport = null,
                errorMessage = null,
                statusBanner = null
            )
        }
    }

    fun clearFeedback() {
        _uiState.update { it.copy(errorMessage = null, statusBanner = null) }
    }

    private fun resolveDisplayName(contentResolver: ContentResolver, uri: Uri): String? =
        runCatching {
            contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (idx >= 0) cursor.getString(idx) else null
                } else {
                    null
                }
            }
        }.getOrNull()?.takeIf { it.isNotBlank() }
            ?: uri.lastPathSegment?.substringAfterLast('/')?.takeIf { it.isNotBlank() }

    companion object {
        fun factory(manager: BackupRestoreManager): ViewModelProvider.Factory =
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    return BackupRestoreViewModel(manager) as T
                }
            }
    }
}
