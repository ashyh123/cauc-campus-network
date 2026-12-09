package cn.edu.cauc.campusnetwork.automation

import android.app.assist.AssistStructure
import android.os.CancellationSignal
import android.service.autofill.AutofillService
import android.service.autofill.Dataset
import android.service.autofill.FillCallback
import android.service.autofill.FillRequest
import android.service.autofill.FillResponse
import android.service.autofill.SaveCallback
import android.service.autofill.SaveRequest
import android.text.InputType
import android.view.View
import android.view.autofill.AutofillId
import android.view.autofill.AutofillValue
import android.widget.RemoteViews
import cn.edu.cauc.campusnetwork.storage.CredentialVault
import kotlinx.coroutines.runBlocking

class CampusAutofillService : AutofillService() {
    override fun onFillRequest(
        request: FillRequest,
        cancellationSignal: CancellationSignal,
        callback: FillCallback,
    ) {
        val latestContext = request.fillContexts.lastOrNull()
        val structure = latestContext?.structure
        if (structure == null) {
            callback.onSuccess(null)
            return
        }

        val parsed = inspectStructure(structure)
        val passwordId = parsed.passwordId
        if (passwordId == null) {
            callback.onSuccess(null)
            return
        }

        val profiles = runBlocking { CredentialVault(applicationContext).getProfilesSnapshot() }
        if (profiles.isEmpty()) {
            callback.onSuccess(null)
            return
        }

        val domain = parsed.webDomain.orEmpty()
        val domainLooksRelevant = domain.isEmpty() ||
            domain.startsWith("192.168.") ||
            domain.startsWith("10.") ||
            domain.contains("cauc.edu.cn", ignoreCase = true) ||
            profiles.any { it.portalHost().equals(domain, ignoreCase = true) }

        if (!domainLooksRelevant) {
            callback.onSuccess(null)
            return
        }

        val usernameId = parsed.usernameId
        val responseBuilder = FillResponse.Builder()
        var datasetAdded = false
        for (profile in profiles) {
            if (profile.username.isBlank() || profile.password.isBlank()) continue
            val presentation = RemoteViews(packageName, android.R.layout.simple_list_item_1).apply {
                setTextViewText(android.R.id.text1, "${profile.label} (${profile.maskedUsername()})")
            }

            val datasetBuilder = Dataset.Builder()
            if (usernameId != null) {
                datasetBuilder.setValue(
                    usernameId,
                    AutofillValue.forText(profile.username),
                    presentation,
                )
            }
            datasetBuilder.setValue(
                passwordId,
                AutofillValue.forText(profile.password),
                presentation,
            )
            responseBuilder.addDataset(datasetBuilder.build())
            datasetAdded = true
        }

        callback.onSuccess(if (datasetAdded) responseBuilder.build() else null)
    }

    override fun onSaveRequest(request: SaveRequest, callback: SaveCallback) {
        callback.onSuccess()
    }

    private data class ParsedFields(
        var usernameId: AutofillId? = null,
        var passwordId: AutofillId? = null,
        var webDomain: String? = null,
    )

    private fun inspectStructure(structure: AssistStructure): ParsedFields {
        val result = ParsedFields()
        for (i in 0 until structure.windowNodeCount) {
            val rootNode = structure.getWindowNodeAt(i).rootViewNode ?: continue
            traverseNode(rootNode, result)
        }
        return result
    }

    private fun traverseNode(node: AssistStructure.ViewNode, result: ParsedFields) {
        if (result.webDomain == null && !node.webDomain.isNullOrBlank()) {
            result.webDomain = node.webDomain
        }

        val autofillId = node.autofillId
        if (autofillId != null) {
            val hints = node.autofillHints?.map { it.lowercase() }.orEmpty()
            val htmlAttrs = node.htmlInfo?.attributes?.associate { it.first.lowercase() to it.second.lowercase() }.orEmpty()
            val htmlType = htmlAttrs["type"].orEmpty()
            val htmlName = htmlAttrs["name"].orEmpty()
            val idEntry = node.idEntry?.lowercase().orEmpty()
            val inputVariation = node.inputType and InputType.TYPE_MASK_VARIATION
            val isPasswordType = inputVariation == InputType.TYPE_TEXT_VARIATION_PASSWORD ||
                inputVariation == InputType.TYPE_TEXT_VARIATION_WEB_PASSWORD ||
                inputVariation == InputType.TYPE_NUMBER_VARIATION_PASSWORD

            val isPasswordField = hints.any { it.contains("password") } ||
                htmlType == "password" ||
                htmlName == "upass" ||
                htmlName.contains("pass") ||
                idEntry.contains("pass") ||
                isPasswordType

            val isUsernameField = !isPasswordField && (
                hints.any { it.contains("username") || it.contains("email") } ||
                    htmlName == "ddddd" ||
                    htmlName.contains("user") ||
                    htmlName.contains("account") ||
                    idEntry.contains("user") ||
                    idEntry.contains("account") ||
                    (node.className?.contains("EditText") == true && node.autofillType == View.AUTOFILL_TYPE_TEXT) ||
                    htmlType == "text"
                )

            if (isPasswordField && result.passwordId == null) {
                result.passwordId = autofillId
            } else if (isUsernameField && result.usernameId == null) {
                result.usernameId = autofillId
            }
        }

        for (i in 0 until node.childCount) {
            node.getChildAt(i)?.let { traverseNode(it, result) }
        }
    }
}
