package net.thunderbird.feature.mcp.mail

import app.k9mail.legacy.mailstore.MessageStoreManager
import app.k9mail.legacy.message.controller.MessageReference
import app.k9mail.legacy.message.controller.SimpleMessagingListener
import com.fsck.k9.controller.MessagingController
import com.fsck.k9.mail.Address
import com.fsck.k9.mail.Message
import com.fsck.k9.mail.internet.MimeMessage
import com.fsck.k9.mail.internet.MimeMessageHelper
import com.fsck.k9.mail.internet.TextBody
import com.fsck.k9.mailstore.LocalMessage
import com.fsck.k9.mailstore.LocalStoreProvider
import com.fsck.k9.mailstore.MessageViewInfoExtractorFactory
import java.util.Date
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import net.thunderbird.core.android.account.LegacyAccount
import net.thunderbird.core.android.account.LegacyAccountManager
import net.thunderbird.core.common.mail.Flag
import net.thunderbird.core.common.mail.html.HtmlSettings
import net.thunderbird.feature.account.AccountId
import net.thunderbird.feature.account.AccountIdFactory
import net.thunderbird.feature.mail.folder.FolderId
import net.thunderbird.feature.mail.folder.FolderIdFactory
import net.thunderbird.feature.search.legacy.LocalMessageSearch
import net.thunderbird.feature.search.legacy.api.MessageSearchField
import net.thunderbird.feature.search.legacy.api.SearchAttribute
import net.thunderbird.feature.search.legacy.api.SearchCondition

@Suppress("TooManyFunctions")
internal class LegacyMcpMailGateway(
    private val accountManager: LegacyAccountManager,
    private val messageStoreManager: MessageStoreManager,
    private val localStoreProvider: LocalStoreProvider,
    private val messagingController: MessagingController,
    private val messageViewInfoExtractorFactory: MessageViewInfoExtractorFactory,
) : McpMailGateway {

    override fun listAccounts(): List<McpAccount> {
        return accountManager.findAll().map { account ->
            McpAccount(
                id = account.id.toString(),
                name = account.name,
                email = account.email,
            )
        }
    }

    override fun listFolders(accountId: String): List<McpFolder> {
        val account = requireAccount(accountId)
        val store = messageStoreManager.getMessageStore(account.id)
        return store.getFolders(excludeLocalOnly = false) { folder ->
            McpFolder(
                id = folder.id.toString(),
                accountId = account.id.toString(),
                name = folder.name,
                type = folder.type.name,
                unreadCount = folder.unreadMessageCount,
                messageCount = store.getMessageCount(folder.id),
            )
        }
    }

    override fun listMessages(
        folderId: String,
        accountId: String?,
        limit: Int,
        unreadOnly: Boolean,
    ): List<McpMessageSummary> {
        val resolved = resolveFolder(folderId, accountId)
        val search = LocalMessageSearch().apply {
            addAccountId(resolved.account.id)
            and(MessageSearchField.FOLDER, resolved.folderId.toString(), SearchAttribute.EQUALS)
            if (unreadOnly) {
                and(MessageSearchField.READ, "0", SearchAttribute.EQUALS)
            }
        }
        return searchMessages(resolved.account, search, limit)
    }

    override fun searchMessages(
        query: String,
        accountId: String?,
        folderId: String?,
        limit: Int,
    ): List<McpMessageSummary> {
        val accounts = if (accountId.isNullOrBlank()) {
            accountManager.findAll()
        } else {
            listOf(requireAccount(accountId))
        }
        val results = mutableListOf<McpMessageSummary>()
        for (account in accounts) {
            val search = LocalMessageSearch().apply {
                addAccountId(account.id)
                or(SearchCondition(MessageSearchField.SUBJECT, SearchAttribute.CONTAINS, query))
                or(SearchCondition(MessageSearchField.SENDER, SearchAttribute.CONTAINS, query))
                or(SearchCondition(MessageSearchField.TO, SearchAttribute.CONTAINS, query))
                or(SearchCondition(MessageSearchField.CC, SearchAttribute.CONTAINS, query))
                or(SearchCondition(MessageSearchField.MESSAGE_CONTENTS, SearchAttribute.CONTAINS, query))
                if (!folderId.isNullOrBlank()) {
                    val resolved = resolveFolder(folderId, account.id.toString())
                    and(MessageSearchField.FOLDER, resolved.folderId.toString(), SearchAttribute.EQUALS)
                }
            }
            results += searchMessages(account, search, limit)
            if (results.size >= limit) break
        }
        return results.take(limit)
    }

    override fun getMessage(messageId: String): McpMessageDetail {
        val reference = parseMessageId(messageId)
        ensureBodyDownloaded(reference)
        val localMessage = messagingController.loadMessage(reference.accountId, reference.folderId, reference.uid)
        val extractor = messageViewInfoExtractorFactory.create(
            HtmlSettings(useDarkMode = false, useFixedWidthFont = false),
        )
        val account = requireAccount(reference.accountId.toString())
        val viewInfo = extractor.extractMessageForView(
            localMessage,
            null,
            account.isOpenPgpProviderConfigured(),
        )
        val body = viewInfo.textPlainFormatted ?: viewInfo.text ?: ""
        val attachments = viewInfo.attachments.orEmpty().map { attachment ->
            McpAttachment(
                name = attachment.displayName,
                mimeType = attachment.mimeType,
                size = attachment.size,
            )
        }
        return McpMessageDetail(
            id = localMessage.makeMessageReference().toIdentityString(),
            accountId = reference.accountId.toString(),
            folderId = reference.folderId.toString(),
            uid = reference.uid,
            subject = localMessage.subject.orEmpty(),
            from = Address.toString(localMessage.from ?: emptyArray()),
            to = Address.toString(localMessage.getRecipients(Message.RecipientType.TO) ?: emptyArray()),
            cc = Address.toString(localMessage.getRecipients(Message.RecipientType.CC) ?: emptyArray()),
            date = localMessage.sentDate?.time ?: localMessage.internalDate?.time,
            unread = !localMessage.isSet(Flag.SEEN),
            bodyText = body,
            attachments = attachments,
        )
    }

    override fun setRead(messageId: String, read: Boolean) {
        val reference = parseMessageId(messageId)
        messagingController.setFlag(reference.accountId, reference.folderId, reference.uid, Flag.SEEN, read)
    }

    override fun moveMessage(messageId: String, destinationFolderId: String) {
        val reference = parseMessageId(messageId)
        val destination = resolveFolder(destinationFolderId, reference.accountId.toString())
        if (destination.account.id != reference.accountId) {
            throw McpMailException("Messages can only be moved within the same account")
        }
        messagingController.moveMessages(
            reference.accountId,
            reference.folderId,
            listOf(reference),
            destination.folderId,
        )
    }

    override fun createDraft(message: McpOutgoingMessage): String {
        val account = requireAccount(message.accountId)
        val mimeMessage = buildMimeMessage(account, message)
        val draftId = messagingController.saveDraft(account.id, mimeMessage, null, message.subject)
            ?: throw McpMailException("Unable to save draft")
        return draftId.toString()
    }

    override fun sendMessage(message: McpOutgoingMessage): String {
        val account = requireAccount(message.accountId)
        val mimeMessage = buildMimeMessage(account, message)
        messagingController.sendMessage(account.id, mimeMessage, message.subject, null)
        return mimeMessage.messageId ?: "queued"
    }

    override fun replyToMessage(messageId: String, body: String, replyAll: Boolean): String {
        val original = getMessage(messageId)
        val reference = parseMessageId(messageId)
        val account = requireAccount(reference.accountId.toString())
        val localMessage = messagingController.loadMessage(reference.accountId, reference.folderId, reference.uid)
        val replyTo = localMessage.replyTo?.takeIf { it.isNotEmpty() } ?: localMessage.from
        val to = Address.toString(replyTo ?: emptyArray())
        val cc = if (replyAll) {
            val recipients = mutableListOf<Address>()
            localMessage.getRecipients(Message.RecipientType.TO)?.let { recipients += it }
            localMessage.getRecipients(Message.RecipientType.CC)?.let { recipients += it }
            Address.toString(
                recipients.filterNot { address ->
                    address.address.equals(account.email, ignoreCase = true)
                }.toTypedArray(),
            )
        } else {
            null
        }
        val subject = original.subject.let { current ->
            if (current.startsWith("Re:", ignoreCase = true)) current else "Re: $current"
        }
        val mimeMessage = buildMimeMessage(
            account,
            McpOutgoingMessage(
                accountId = account.id.toString(),
                to = to,
                cc = cc,
                subject = subject,
                body = body,
            ),
        )
        localMessage.messageId?.let { originalMessageId ->
            mimeMessage.setInReplyTo(originalMessageId)
            mimeMessage.setReferences(originalMessageId)
        }
        messagingController.sendMessage(account.id, mimeMessage, subject, null)
        return mimeMessage.messageId ?: "queued"
    }

    private fun searchMessages(
        account: LegacyAccount,
        search: LocalMessageSearch,
        limit: Int,
    ): List<McpMessageSummary> {
        val localStore = localStoreProvider.getInstance(account.id)
        return localStore.searchForMessages(search).take(limit).map { it.toSummary() }
    }

    private fun LocalMessage.toSummary(): McpMessageSummary {
        val reference = makeMessageReference()
        return McpMessageSummary(
            id = reference.toIdentityString(),
            accountId = reference.accountId.toString(),
            folderId = reference.folderId.toString(),
            uid = uid,
            subject = subject.orEmpty(),
            from = Address.toString(from ?: emptyArray()),
            date = sentDate?.time ?: internalDate?.time,
            unread = !isSet(Flag.SEEN),
            preview = preview.orEmpty(),
        )
    }

    private fun ensureBodyDownloaded(reference: MessageReference) {
        val localMessage = try {
            messagingController.loadMessage(reference.accountId, reference.folderId, reference.uid)
        } catch (_: Exception) {
            null
        }
        if (localMessage != null && localMessage.isSet(Flag.X_DOWNLOADED_FULL)) {
            return
        }
        val latch = CountDownLatch(1)
        messagingController.loadMessageRemote(
            reference.accountId,
            reference.folderId,
            reference.uid,
            object : SimpleMessagingListener() {
                override fun loadMessageRemoteFinished(accountId: AccountId, folderId: FolderId, uid: String) {
                    latch.countDown()
                }

                override fun loadMessageRemoteFailed(
                    accountId: AccountId,
                    folderId: FolderId,
                    uid: String,
                    t: Throwable,
                ) {
                    latch.countDown()
                }
            },
        )
        latch.await(DOWNLOAD_TIMEOUT_SECONDS, TimeUnit.SECONDS)
    }

    private fun buildMimeMessage(account: LegacyAccount, outgoing: McpOutgoingMessage): MimeMessage {
        val identity = account.identities.firstOrNull()
        val fromAddress = identity?.email?.takeIf { it.isNotBlank() } ?: account.email
        val fromName = identity?.name ?: account.senderName
        val message = MimeMessage.create()
        message.setFrom(Address(fromAddress, fromName))
        message.setHeader("To", Address.toString(Address.parse(outgoing.to)))
        if (!outgoing.cc.isNullOrBlank()) {
            message.setHeader("Cc", Address.toString(Address.parse(outgoing.cc)))
        }
        message.subject = outgoing.subject
        message.setSentDate(Date(), false)
        MimeMessageHelper.setBody(message, TextBody(outgoing.body))
        return message
    }

    private fun parseMessageId(messageId: String): MessageReference {
        return MessageReference.parse(messageId)
            ?: throw McpMailException("Unknown message_id")
    }

    private fun requireAccount(accountId: String): LegacyAccount {
        val id = runCatching { AccountIdFactory.of(accountId) }.getOrNull()
            ?: throw McpMailException("Unknown account_id")
        return accountManager.findById(id) ?: throw McpMailException("Unknown account_id")
    }

    private fun resolveFolder(folderId: String, accountId: String?): ResolvedFolder {
        val parsedFolderId = runCatching { FolderIdFactory.of(folderId) }.getOrNull()
            ?: throw McpMailException("Unknown folder_id")
        val accounts = if (accountId.isNullOrBlank()) {
            accountManager.findAll()
        } else {
            listOf(requireAccount(accountId))
        }
        for (account in accounts) {
            val store = messageStoreManager.getMessageStore(account.id)
            val found = store.getFolder(parsedFolderId) { folder -> folder.id }
            if (found != null) {
                return ResolvedFolder(account, parsedFolderId)
            }
        }
        throw McpMailException("Unknown folder_id")
    }

    private data class ResolvedFolder(
        val account: LegacyAccount,
        val folderId: FolderId,
    )

    private companion object {
        const val DOWNLOAD_TIMEOUT_SECONDS = 60L
    }
}
