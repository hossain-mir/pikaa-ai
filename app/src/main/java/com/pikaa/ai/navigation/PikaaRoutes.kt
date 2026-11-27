package com.pikaa.ai.navigation

import com.pikaa.ai.domain.model.LegalDocumentType
import com.pikaa.ai.domain.model.ProductivityTab
import com.pikaa.ai.domain.model.StudyHubTab

object PikaaRoute {
    const val SPLASH = "splash"
    const val HOME = "home"
    const val HISTORY = "history"
    const val SETTINGS = "settings"
    const val PROFILE = "profile"
    const val PRIVACY_ABOUT = "privacy_about"
    const val IMAGE_STUDIO = "image_studio"
    const val AUTH = "auth"
    const val PERMISSIONS = "permissions"
    const val FEEDBACK = "feedback"
    const val DIAGNOSTICS = "diagnostics"
    const val WORKSPACE = "workspace"
    const val MEMORY_HUB = "memory_hub"
    const val TOOLS_HUB = "tools_hub"
    const val MULTI_MODEL_COMPARE = "multi_model_compare"
    const val PROMPT_STUDIO = "prompt_studio"

    const val LEGAL_BASE = "legal_hub"
    const val ARG_LEGAL_DOC = "doc"
    const val LEGAL_PATTERN = "$LEGAL_BASE?$ARG_LEGAL_DOC={$ARG_LEGAL_DOC}"

    const val CHAT_BASE = "chat"
    const val ARG_CONVERSATION_ID = "conversationId"
    const val ARG_AUTO_CHECK = "autoCheck"
    const val ARG_OPEN_VOICE = "openVoice"
    const val ARG_DEEP_RESEARCH = "deepResearch"
    const val ARG_INITIAL_DRAFT = "initialDraft"
    const val CHAT_PATTERN = "$CHAT_BASE?$ARG_CONVERSATION_ID={$ARG_CONVERSATION_ID}&$ARG_AUTO_CHECK={$ARG_AUTO_CHECK}&$ARG_OPEN_VOICE={$ARG_OPEN_VOICE}&$ARG_DEEP_RESEARCH={$ARG_DEEP_RESEARCH}&$ARG_INITIAL_DRAFT={$ARG_INITIAL_DRAFT}"

    const val SHORTCUT_NEW_CHAT = "com.pikaa.ai.SHORTCUT_NEW_CHAT"
    const val SHORTCUT_VOICE_ASSISTANT = "com.pikaa.ai.SHORTCUT_VOICE_ASSISTANT"
    const val SHORTCUT_STUDY_HELPER = "com.pikaa.ai.SHORTCUT_STUDY_HELPER"

    const val STUDY_HUB_BASE = "study_hub"
    const val ARG_HUB_TAB = "tab"
    const val STUDY_HUB_PATTERN = "$STUDY_HUB_BASE?$ARG_HUB_TAB={$ARG_HUB_TAB}"

    const val PRODUCTIVITY_BASE = "productivity"
    const val ARG_PROD_TAB = "tab"
    const val PRODUCTIVITY_PATTERN = "$PRODUCTIVITY_BASE?$ARG_PROD_TAB={$ARG_PROD_TAB}"

    fun chatRoute(
        conversationId: String? = null,
        autoCheck: Boolean = false,
        openVoice: Boolean = false,
        deepResearch: Boolean = false,
        initialDraft: String? = null
    ): String {
        val idParam = conversationId.orEmpty()
        val encodedDraft = android.net.Uri.encode(initialDraft.orEmpty())
        return "$CHAT_BASE?$ARG_CONVERSATION_ID=$idParam&$ARG_AUTO_CHECK=$autoCheck&$ARG_OPEN_VOICE=$openVoice&$ARG_DEEP_RESEARCH=$deepResearch&$ARG_INITIAL_DRAFT=$encodedDraft"
    }

    fun studyHubRoute(tab: StudyHubTab = StudyHubTab.STUDY): String {
        return "$STUDY_HUB_BASE?$ARG_HUB_TAB=${tab.name}"
    }

    fun productivityRoute(tab: ProductivityTab = ProductivityTab.NOTES): String {
        return "$PRODUCTIVITY_BASE?$ARG_PROD_TAB=${tab.name}"
    }

    fun legalRoute(doc: LegalDocumentType = LegalDocumentType.PRIVACY_POLICY): String {
        return "$LEGAL_BASE?$ARG_LEGAL_DOC=${doc.name}"
    }
}
