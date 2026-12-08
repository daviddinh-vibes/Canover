/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

package org.mozilla.fenix.settings.backup

import android.content.DialogInterface
import android.net.Uri
import android.text.InputType
import android.view.View
import android.widget.CheckBox
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import androidx.preference.Preference
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.mozilla.fenix.R
import org.mozilla.fenix.ext.components
import org.mozilla.fenix.utils.getAppNightMode
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private const val BACKUP_MIME_TYPE = "application/octet-stream"
private val OPEN_MIME_TYPES = arrayOf(BACKUP_MIME_TYPE, "*/*")
private const val DIALOG_SPACING_DP = 16

/**
 * Coordinates the Extra Settings backup & restore preferences, SAF document pickers,
 * explicit file-access consent dialogs, optional encryption passphrase prompts, and IO work.
 */
internal class CanoverBackupUiCoordinator(
    private val fragment: Fragment,
    private val repositoryFactory: () -> CanoverBackupRepository = {
        CanoverBackupRepository(fragment.requireContext())
    },
    private val onRestoreCompleted: () -> Unit = {
        val activity = fragment.activity
        if (activity != null) {
            val appComponents = activity.applicationContext.components
            val targetNightMode = appComponents.settings.getAppNightMode()
            androidx.appcompat.app.AppCompatDelegate.setDefaultNightMode(targetNightMode)
            appComponents.core.engine.settings.preferredColorScheme =
                appComponents.core.getPreferredColorScheme()
            activity.recreate()
        }
    },
) {
    private val createBackupLauncher =
        fragment.registerForActivityResult(ActivityResultContracts.CreateDocument(BACKUP_MIME_TYPE)) { uri ->
            if (uri != null && fragment.isAdded) {
                showExportPassphraseDialog(uri)
            }
        }

    private val openBackupLauncher =
        fragment.registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
            if (uri != null) {
                inspectAndRestore(uri)
            }
        }

    /** Attaches click handlers for export and restore preferences inside [fragment]. */
    fun bindPreferences(
        exportPreference: Preference,
        restorePreference: Preference,
    ) {
        exportPreference.setOnPreferenceClickListener {
            showExportConsentDialog()
            true
        }
        restorePreference.setOnPreferenceClickListener {
            showRestoreConsentDialog()
            true
        }
    }

    /** Clears transient passphrase buffers when the hosting fragment is destroyed. */
    fun clearPendingSecrets() = Unit

    private fun showExportConsentDialog() {
        MaterialAlertDialogBuilder(fragment.requireContext())
            .setTitle(R.string.backup_export_dialog_title)
            .setMessage(R.string.backup_export_consent_message)
            .setNegativeButton(android.R.string.cancel, null)
            .setPositiveButton(R.string.backup_export_choose_file) { _, _ ->
                createBackupLauncher.launch(suggestedBackupFileName())
            }
            .show()
    }

    private fun showExportPassphraseDialog(uri: Uri) {
        val context = fragment.requireContext()
        val density = context.resources.displayMetrics.density
        val pad = (DIALOG_SPACING_DP * density).toInt()

        val encryptCheckbox = CheckBox(context).apply {
            text = context.getString(R.string.backup_export_encrypt_checkbox)
            isChecked = true
        }
        val warningView = TextView(context).apply {
            text = context.getString(R.string.backup_export_unencrypted_warning)
            visibility = View.GONE
        }
        val passphraseInput = createPassphraseField(context, R.string.backup_passphrase_hint)
        val confirmInput = createPassphraseField(context, R.string.backup_passphrase_confirm_hint)

        encryptCheckbox.setOnCheckedChangeListener { _, isChecked ->
            passphraseInput.visibility = if (isChecked) View.VISIBLE else View.GONE
            confirmInput.visibility = if (isChecked) View.VISIBLE else View.GONE
            warningView.visibility = if (isChecked) View.GONE else View.VISIBLE
            passphraseInput.error = null
            confirmInput.error = null
            if (!isChecked) {
                passphraseInput.setText("")
                confirmInput.setText("")
            }
        }

        val container = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(pad, pad / 2, pad, 0)
            addView(encryptCheckbox)
            addView(warningView)
            addView(passphraseInput)
            addView(confirmInput)
        }

        val dialog = MaterialAlertDialogBuilder(context)
            .setTitle(R.string.backup_export_dialog_title)
            .setView(container)
            .setNegativeButton(android.R.string.cancel, null)
            .setPositiveButton(android.R.string.ok, null)
            .create()

        dialog.setOnShowListener {
            dialog.getButton(DialogInterface.BUTTON_POSITIVE).setOnClickListener {
                val passphrase = validateExportPassphrase(encryptCheckbox, passphraseInput, confirmInput)
                    ?: if (!encryptCheckbox.isChecked) CharArray(0) else return@setOnClickListener
                dialog.dismiss()
                performExport(uri, passphrase.takeIf { it.isNotEmpty() })
            }
        }
        dialog.show()
    }

    private fun validateExportPassphrase(
        encryptCheckbox: CheckBox,
        passphraseInput: EditText,
        confirmInput: EditText,
    ): CharArray? {
        if (!encryptCheckbox.isChecked) return null
        val first = passphraseInput.text?.toString().orEmpty()
        val second = confirmInput.text?.toString().orEmpty()
        if (first.isEmpty()) {
            passphraseInput.error = fragment.getString(R.string.backup_passphrase_required)
            return null
        }
        if (first != second) {
            confirmInput.error = fragment.getString(R.string.backup_passphrase_mismatch)
            return null
        }
        return first.toCharArray()
    }

    private fun showRestoreConsentDialog() {
        MaterialAlertDialogBuilder(fragment.requireContext())
            .setTitle(R.string.backup_restore_dialog_title)
            .setMessage(R.string.backup_restore_consent_message)
            .setNegativeButton(android.R.string.cancel, null)
            .setPositiveButton(R.string.backup_restore_choose_file) { _, _ ->
                openBackupLauncher.launch(OPEN_MIME_TYPES)
            }
            .show()
    }

    private fun performExport(
        uri: Uri,
        passphrase: CharArray?,
    ) {
        val appContext = fragment.requireContext().applicationContext
        val repository = repositoryFactory()
        fragment.viewLifecycleOwner.lifecycleScope.launch {
            val result = try {
                withContext(kotlinx.coroutines.NonCancellable + Dispatchers.IO) {
                    runCatching {
                        val stream = appContext.contentResolver.openOutputStream(uri)
                            ?: error("Could not open backup output stream")
                        repository.exportBackup(stream, passphrase).getOrThrow()
                    }
                }
            } finally {
                passphrase?.fill('\u0000')
            }
            if (!fragment.isAdded) return@launch
            result.fold(
                onSuccess = { summary ->
                    showSummaryDialog(
                        titleRes = R.string.backup_export_success_title,
                        message = fragment.getString(
                            R.string.backup_export_success_summary,
                            summary.bookmarkCount,
                            summary.tagCount,
                            summary.collectionCount,
                            summary.pinnedSiteCount,
                            summary.historyVisitCount,
                            summary.preferenceCount,
                        ),
                    )
                },
                onFailure = {
                    showErrorDialog(R.string.backup_export_dialog_title, R.string.backup_export_failed)
                },
            )
        }
    }

    private fun inspectAndRestore(uri: Uri) {
        val appContext = fragment.requireContext().applicationContext
        val repository = repositoryFactory()
        fragment.viewLifecycleOwner.lifecycleScope.launch {
            val readAndInspect = withContext(Dispatchers.IO) {
                runCatching {
                    val stream = appContext.contentResolver.openInputStream(uri)
                        ?: throw InvalidBackupFileException("Unable to read selected file")
                    val bytes = repository.readEnvelopeBytes(stream).getOrThrow()
                    val metadata = repository.inspectEnvelope(bytes).getOrThrow()
                    bytes to metadata
                }
            }
            if (!fragment.isAdded) return@launch
            readAndInspect.fold(
                onSuccess = { (bytes, metadata) ->
                    if (metadata.encrypted) {
                        showDecryptPassphraseDialog(bytes)
                    } else {
                        performRestore(bytes, null)
                    }
                },
                onFailure = { error -> showRestoreError(error) },
            )
        }
    }

    private fun showDecryptPassphraseDialog(envelopeBytes: ByteArray) {
        val context = fragment.requireContext()
        val pad = (DIALOG_SPACING_DP * context.resources.displayMetrics.density).toInt()
        val passphraseInput = createPassphraseField(context, R.string.backup_passphrase_hint)
        val container = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(pad, pad / 2, pad, 0)
            addView(passphraseInput)
        }

        val dialog: AlertDialog = MaterialAlertDialogBuilder(context)
            .setTitle(R.string.backup_restore_passphrase_title)
            .setMessage(R.string.backup_restore_passphrase_message)
            .setView(container)
            .setNegativeButton(android.R.string.cancel, null)
            .setPositiveButton(R.string.backup_restore_unlock_action, null)
            .create()

        dialog.setOnShowListener {
            dialog.getButton(DialogInterface.BUTTON_POSITIVE).setOnClickListener {
                val entered = passphraseInput.text?.toString().orEmpty()
                if (entered.isEmpty()) {
                    passphraseInput.error = context.getString(R.string.backup_passphrase_required)
                    return@setOnClickListener
                }
                dialog.dismiss()
                performRestore(envelopeBytes, entered.toCharArray())
            }
        }
        dialog.show()
    }

    private fun performRestore(
        envelopeBytes: ByteArray,
        passphrase: CharArray?,
    ) {
        val repository = repositoryFactory()
        fragment.viewLifecycleOwner.lifecycleScope.launch {
            val result = try {
                withContext(kotlinx.coroutines.NonCancellable + Dispatchers.IO) {
                    repository.restoreBackup(envelopeBytes, passphrase)
                }
            } finally {
                passphrase?.fill('\u0000')
            }
            if (!fragment.isAdded) return@launch
            result.fold(
                onSuccess = { summary ->
                    showSummaryDialog(
                        titleRes = R.string.backup_restore_success_title,
                        message = fragment.getString(
                            R.string.backup_restore_success_summary,
                            summary.bookmarkCount,
                            summary.tagCount,
                            summary.collectionCount,
                            summary.pinnedSiteCount,
                            summary.historyVisitCount,
                            summary.preferenceCount,
                        ),
                        onDismiss = onRestoreCompleted,
                    )
                },
                onFailure = { error -> showRestoreError(error) },
            )
        }
    }

    private fun showRestoreError(error: Throwable) {
        val messageRes = when (error) {
            is WrongBackupPassphraseException -> R.string.backup_restore_wrong_passphrase
            is UnsupportedBackupVersionException -> R.string.backup_restore_unsupported_version
            is InvalidBackupFileException -> R.string.backup_restore_invalid_file
            else -> R.string.backup_restore_failed
        }
        showErrorDialog(R.string.backup_restore_dialog_title, messageRes)
    }

    private fun showSummaryDialog(
        titleRes: Int,
        message: String,
        onDismiss: () -> Unit = {},
    ) {
        MaterialAlertDialogBuilder(fragment.requireContext())
            .setTitle(titleRes)
            .setMessage(message)
            .setPositiveButton(android.R.string.ok) { _, _ -> onDismiss() }
            .setOnCancelListener { onDismiss() }
            .show()
    }

    private fun showErrorDialog(
        titleRes: Int,
        messageRes: Int,
    ) {
        MaterialAlertDialogBuilder(fragment.requireContext())
            .setTitle(titleRes)
            .setMessage(messageRes)
            .setPositiveButton(android.R.string.ok, null)
            .show()
    }

    private fun createPassphraseField(
        context: android.content.Context,
        hintRes: Int,
    ): EditText = EditText(context).apply {
        hint = context.getString(hintRes)
        inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD
        setSingleLine(true)
    }

    private fun suggestedBackupFileName(): String {
        val dateStamp = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
        return "canover-backup-$dateStamp.canoverbackup"
    }
}
