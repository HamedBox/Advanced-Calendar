package com.example.data.backup

import android.content.Context
import android.net.Uri
import androidx.room.withTransaction
import com.example.data.local.HamedNoteDatabase
import com.example.data.local.entity.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.*
import java.security.SecureRandom
import java.util.UUID
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

data class BackupPreview(
    val isValid: Boolean,
    val isEncrypted: Boolean,
    val needsPassword: Boolean,
    val appVersion: String = "1.0.0",
    val schemaVersion: Int = 2,
    val createdAt: Long = 0L,
    val notesCount: Int = 0,
    val tasksCount: Int = 0,
    val transactionsCount: Int = 0,
    val accountsCount: Int = 0,
    val attachmentsCount: Int = 0,
    val errorMessageFa: String? = null
)

class BackupRestoreManager(
    private val context: Context,
    private val db: HamedNoteDatabase
) {
    private val financeDao = db.financeDao()
    private val prodDao = db.productivityDao()

    val backupHistory: Flow<List<BackupMetadataEntity>> = prodDao.observeBackupMetadata()

    private val magicEncryptedHeader = "HNENC1".toByteArray(Charsets.UTF_8)

    fun getLocalBackupDir(): File {
        return File(context.filesDir, "backups").apply { if (!exists()) mkdirs() }
    }

    fun getAttachmentsDir(): File {
        return File(context.filesDir, "attachments").apply { if (!exists()) mkdirs() }
    }

    suspend fun createFullBackup(
        password: String? = null,
        targetUri: Uri? = null,
        retentionCount: Int = 5
    ): BackupMetadataEntity = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        val dumpJson = buildDatabaseJson(now)
        val rawZipBytes = ByteArrayOutputStream().use { baos ->
            ZipOutputStream(BufferedOutputStream(baos)).use { zos ->
                zos.putNextEntry(ZipEntry("manifest.json"))
                val manifest = JSONObject().apply {
                    put("app", "Hamed Note")
                    put("appVersion", "1.0.0")
                    put("schemaVersion", 2)
                    put("createdAt", now)
                    put("notesCount", dumpJson.getJSONArray("notes").length())
                    put("tasksCount", dumpJson.getJSONArray("tasks").length())
                    put("transactionsCount", dumpJson.getJSONArray("transactions").length())
                    put("accountsCount", dumpJson.getJSONArray("accounts").length())
                    put("attachmentsCount", dumpJson.getJSONArray("attachments").length())
                }
                zos.write(manifest.toString(2).toByteArray(Charsets.UTF_8))
                zos.closeEntry()

                zos.putNextEntry(ZipEntry("database_dump.json"))
                zos.write(dumpJson.toString().toByteArray(Charsets.UTF_8))
                zos.closeEntry()

                val attachments = prodDao.getAllAttachmentsOnce()
                for (att in attachments) {
                    val file = File(att.localPath)
                    if (file.exists() && file.isFile) {
                        zos.putNextEntry(ZipEntry("attachments/${att.id}_${file.name}"))
                        file.inputStream().use { it.copyTo(zos) }
                        zos.closeEntry()
                    }
                }
            }
            baos.toByteArray()
        }

        val isEncrypted = !password.isNullOrBlank()
        val finalBytes = if (isEncrypted) {
            encryptBytes(rawZipBytes, password!!)
        } else {
            rawZipBytes
        }

        val ext = if (isEncrypted) "hnbak.enc" else "hnbak.zip"
        val fileName = "hamed_note_backup_${now}.$ext"
        val localFile = File(getLocalBackupDir(), fileName)
        localFile.writeBytes(finalBytes)

        if (targetUri != null) {
            context.contentResolver.openOutputStream(targetUri)?.use { out ->
                out.write(finalBytes)
                out.flush()
            } ?: throw IOException("امکان نوشتن فایل در مسیر انتخاب‌شده وجود ندارد")
        }

        val totalRecords = dumpJson.getJSONArray("notes").length() +
            dumpJson.getJSONArray("tasks").length() +
            dumpJson.getJSONArray("transactions").length() +
            dumpJson.getJSONArray("accounts").length() +
            dumpJson.getJSONArray("contacts").length() +
            dumpJson.getJSONArray("debts").length()

        val meta = BackupMetadataEntity(
            id = UUID.randomUUID().toString(),
            fileName = fileName,
            filePath = localFile.absolutePath,
            sizeBytes = finalBytes.size.toLong(),
            isEncrypted = isEncrypted,
            recordCount = totalRecords,
            createdAt = now
        )
        prodDao.insertBackupMetadata(meta)
        enforceRetention(retentionCount)
        meta
    }

    suspend fun inspectBackup(bytes: ByteArray, password: String? = null): BackupPreview =
        withContext(Dispatchers.IO) {
            val isEncrypted = bytes.size > magicEncryptedHeader.size &&
                bytes.copyOfRange(0, magicEncryptedHeader.size).contentEquals(magicEncryptedHeader)

            if (isEncrypted && password.isNullOrBlank()) {
                return@withContext BackupPreview(
                    isValid = false,
                    isEncrypted = true,
                    needsPassword = true
                )
            }

            val zipBytes = try {
                if (isEncrypted) decryptBytes(bytes, password!!) else bytes
            } catch (_: Exception) {
                return@withContext BackupPreview(
                    isValid = false,
                    isEncrypted = true,
                    needsPassword = true,
                    errorMessageFa = "رمز عبور پشتیبان نادرست است یا فایل آسیب دیده است."
                )
            }

            return@withContext try {
                var manifestJson: JSONObject? = null
                ZipInputStream(ByteArrayInputStream(zipBytes)).use { zis ->
                    var entry = zis.nextEntry
                    while (entry != null) {
                        if (entry.name == "manifest.json") {
                            manifestJson = JSONObject(zis.readBytes().toString(Charsets.UTF_8))
                            break
                        }
                        entry = zis.nextEntry
                    }
                }
                val m = manifestJson ?: return@withContext BackupPreview(
                    isValid = false,
                    isEncrypted = isEncrypted,
                    needsPassword = false,
                    errorMessageFa = "فایل پشتیبان معتبر نیست (manifest یافت نشد)."
                )
                BackupPreview(
                    isValid = true,
                    isEncrypted = isEncrypted,
                    needsPassword = false,
                    appVersion = m.optString("appVersion", "1.0.0"),
                    schemaVersion = m.optInt("schemaVersion", 2),
                    createdAt = m.optLong("createdAt", 0L),
                    notesCount = m.optInt("notesCount", 0),
                    tasksCount = m.optInt("tasksCount", 0),
                    transactionsCount = m.optInt("transactionsCount", 0),
                    accountsCount = m.optInt("accountsCount", 0),
                    attachmentsCount = m.optInt("attachmentsCount", 0)
                )
            } catch (_: Exception) {
                BackupPreview(
                    isValid = false,
                    isEncrypted = isEncrypted,
                    needsPassword = false,
                    errorMessageFa = "ساختار فایل پشتیبان نامعتبر یا ناقص است."
                )
            }
        }

    suspend fun restoreFullBackup(
        bytes: ByteArray,
        password: String? = null,
        createSafetyBackupFirst: Boolean = true
    ): BackupPreview = withContext(Dispatchers.IO) {
        val preview = inspectBackup(bytes, password)
        if (!preview.isValid) {
            throw IllegalArgumentException(preview.errorMessageFa ?: "فایل پشتیبان نامعتبر است")
        }

        if (createSafetyBackupFirst) {
            runCatching { createFullBackup(password = null, targetUri = null) }
        }

        val zipBytes = if (preview.isEncrypted) decryptBytes(bytes, password!!) else bytes
        var dumpJson: JSONObject? = null
        val restoredAttachmentFiles = mutableMapOf<String, ByteArray>()

        ZipInputStream(ByteArrayInputStream(zipBytes)).use { zis ->
            var entry = zis.nextEntry
            while (entry != null) {
                when {
                    entry.name == "database_dump.json" -> {
                        dumpJson = JSONObject(zis.readBytes().toString(Charsets.UTF_8))
                    }
                    entry.name.startsWith("attachments/") && !entry.isDirectory -> {
                        restoredAttachmentFiles[entry.name.removePrefix("attachments/")] = zis.readBytes()
                    }
                }
                entry = zis.nextEntry
            }
        }

        val dump = dumpJson ?: throw IllegalStateException("اطلاعات پایگاه‌داده در فایل پشتیبان یافت نشد")
        val attachDir = getAttachmentsDir()

        db.withTransaction {
            // Clear existing tables in FK-safe order
            db.openHelper.writableDatabase.apply {
                execSQL("PRAGMA foreign_keys=OFF;")
                val tables = listOf(
                    "ledger_entries", "debt_repayments", "savings_contributions",
                    "task_completion_history", "transactions", "debts", "budgets",
                    "savings_goals", "recurring_rules", "daily_closings",
                    "inventory_items", "business_assets", "invoices",
                    "attachments", "notes", "note_folders", "tasks",
                    "contacts", "categories", "accounts", "financial_spaces", "audit_logs"
                )
                tables.forEach { execSQL("DELETE FROM $it") }
                execSQL("PRAGMA foreign_keys=ON;")
            }

            restoreDatabaseFromJson(dump, restoredAttachmentFiles, attachDir)
        }

        preview
    }

    private suspend fun enforceRetention(maxKeep: Int) {
        if (maxKeep <= 0) return
        val files = getLocalBackupDir().listFiles()?.sortedByDescending { it.lastModified() } ?: return
        if (files.size > maxKeep) {
            files.drop(maxKeep).forEach { it.delete() }
        }
    }

    private fun encryptBytes(plain: ByteArray, password: String): ByteArray {
        val random = SecureRandom()
        val salt = ByteArray(16).also { random.nextBytes(it) }
        val iv = ByteArray(12).also { random.nextBytes(it) }
        val key = deriveAesKey(password, salt)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, key, GCMParameterSpec(128, iv))
        val cipherBytes = cipher.doFinal(plain)
        return ByteArrayOutputStream().use { out ->
            out.write(magicEncryptedHeader)
            out.write(salt)
            out.write(iv)
            out.write(cipherBytes)
            out.toByteArray()
        }
    }

    private fun decryptBytes(encrypted: ByteArray, password: String): ByteArray {
        val headerLen = magicEncryptedHeader.size
        val salt = encrypted.copyOfRange(headerLen, headerLen + 16)
        val iv = encrypted.copyOfRange(headerLen + 16, headerLen + 28)
        val cipherBytes = encrypted.copyOfRange(headerLen + 28, encrypted.size)
        val key = deriveAesKey(password, salt)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(128, iv))
        return cipher.doFinal(cipherBytes)
    }

    private fun deriveAesKey(password: String, salt: ByteArray): SecretKeySpec {
        val spec = PBEKeySpec(password.toCharArray(), salt, 100_000, 256)
        val factory = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
        val keyBytes = factory.generateSecret(spec).encoded
        spec.clearPassword()
        return SecretKeySpec(keyBytes, "AES")
    }

    private suspend fun buildDatabaseJson(now: Long): JSONObject {
        val root = JSONObject()
        root.put("exportedAt", now)

        root.put("spaces", JSONArray().apply {
            financeDao.getAllSpacesOnce().forEach { s ->
                put(JSONObject().apply {
                    put("id", s.id); put("name", s.name); put("spaceType", s.spaceType)
                    put("businessType", s.businessType); put("isDefault", s.isDefault)
                    put("isArchived", s.isArchived); put("createdAt", s.createdAt)
                })
            }
        })
        root.put("accounts", JSONArray().apply {
            financeDao.getAllAccountsOnce().forEach { a ->
                put(JSONObject().apply {
                    put("id", a.id); put("spaceId", a.spaceId); put("name", a.name)
                    put("type", a.type); put("currency", a.currency)
                    put("openingBalanceMinor", a.openingBalanceMinor)
                    put("currentBalanceMinor", a.currentBalanceMinor)
                    put("iconName", a.iconName); put("colorHex", a.colorHex)
                    put("description", a.description); put("isArchived", a.isArchived)
                    put("createdAt", a.createdAt); put("updatedAt", a.updatedAt)
                })
            }
        })
        root.put("categories", JSONArray().apply {
            financeDao.getAllCategoriesOnce().forEach { c ->
                put(JSONObject().apply {
                    put("id", c.id); put("spaceId", c.spaceId); put("name", c.name)
                    put("kind", c.kind); put("parentId", c.parentId ?: JSONObject.NULL)
                    put("iconName", c.iconName); put("colorHex", c.colorHex)
                    put("isArchived", c.isArchived); put("isDefault", c.isDefault)
                })
            }
        })
        root.put("contacts", JSONArray().apply {
            financeDao.getAllContactsOnce().forEach { c ->
                put(JSONObject().apply {
                    put("id", c.id); put("name", c.name); put("phone", c.phone)
                    put("address", c.address); put("role", c.role); put("notes", c.notes)
                    put("createdAt", c.createdAt); put("updatedAt", c.updatedAt)
                })
            }
        })
        root.put("transactions", JSONArray().apply {
            financeDao.getAllTransactionsOnce().forEach { t ->
                put(JSONObject().apply {
                    put("id", t.id); put("spaceId", t.spaceId); put("accountId", t.accountId)
                    put("relatedAccountId", t.relatedAccountId ?: JSONObject.NULL)
                    put("linkedTransactionId", t.linkedTransactionId ?: JSONObject.NULL)
                    put("categoryId", t.categoryId ?: JSONObject.NULL)
                    put("subcategoryId", t.subcategoryId ?: JSONObject.NULL)
                    put("contactId", t.contactId ?: JSONObject.NULL)
                    put("debtId", t.debtId ?: JSONObject.NULL)
                    put("goalId", t.goalId ?: JSONObject.NULL)
                    put("title", t.title); put("type", t.type); put("amountMinor", t.amountMinor)
                    put("currency", t.currency); put("exchangeRateStr", t.exchangeRateStr)
                    put("paymentMethod", t.paymentMethod); put("referenceNumber", t.referenceNumber)
                    put("description", t.description); put("receiptPath", t.receiptPath)
                    put("tagsCsv", t.tagsCsv); put("occurredAt", t.occurredAt)
                    put("isSummaryEntry", t.isSummaryEntry); put("isReversed", t.isReversed)
                    put("reversedByTxId", t.reversedByTxId ?: JSONObject.NULL)
                    put("isDraft", t.isDraft); put("createdAt", t.createdAt); put("updatedAt", t.updatedAt)
                })
            }
        })
        root.put("ledger_entries", JSONArray().apply {
            financeDao.getAllLedgerEntriesOnce().forEach { l ->
                put(JSONObject().apply {
                    put("id", l.id); put("transactionId", l.transactionId); put("spaceId", l.spaceId)
                    put("accountKey", l.accountKey); put("ledgerNature", l.ledgerNature)
                    put("debitMinor", l.debitMinor); put("creditMinor", l.creditMinor)
                    put("currency", l.currency); put("occurredAt", l.occurredAt)
                })
            }
        })
        root.put("debts", JSONArray().apply {
            financeDao.getAllDebtsOnce().forEach { d ->
                put(JSONObject().apply {
                    put("id", d.id); put("spaceId", d.spaceId)
                    put("contactId", d.contactId ?: JSONObject.NULL)
                    put("personName", d.personName); put("direction", d.direction)
                    put("originalAmountMinor", d.originalAmountMinor)
                    put("paidAmountMinor", d.paidAmountMinor)
                    put("currency", d.currency); put("accountId", d.accountId ?: JSONObject.NULL)
                    put("registeredAt", d.registeredAt); put("dueAt", d.dueAt ?: JSONObject.NULL)
                    put("installmentCount", d.installmentCount); put("description", d.description)
                    put("attachmentPath", d.attachmentPath); put("status", d.status)
                    put("createdAt", d.createdAt); put("updatedAt", d.updatedAt)
                })
            }
        })
        root.put("debt_repayments", JSONArray().apply {
            financeDao.getAllDebtRepaymentsOnce().forEach { r ->
                put(JSONObject().apply {
                    put("id", r.id); put("debtId", r.debtId); put("accountId", r.accountId)
                    put("transactionId", r.transactionId); put("amountMinor", r.amountMinor)
                    put("principalMinor", r.principalMinor); put("interestMinor", r.interestMinor)
                    put("paidAt", r.paidAt); put("note", r.note)
                })
            }
        })
        root.put("budgets", JSONArray().apply {
            financeDao.getAllBudgetsOnce().forEach { b ->
                put(JSONObject().apply {
                    put("id", b.id); put("spaceId", b.spaceId); put("name", b.name)
                    put("categoryId", b.categoryId ?: JSONObject.NULL)
                    put("periodType", b.periodType); put("plannedAmountMinor", b.plannedAmountMinor)
                    put("startAt", b.startAt); put("endAt", b.endAt)
                    put("warningThresholdPercent", b.warningThresholdPercent)
                    put("currency", b.currency); put("isArchived", b.isArchived)
                })
            }
        })
        root.put("savings_goals", JSONArray().apply {
            financeDao.getAllSavingsGoalsOnce().forEach { g ->
                put(JSONObject().apply {
                    put("id", g.id); put("name", g.name); put("targetAmountMinor", g.targetAmountMinor)
                    put("savedAmountMinor", g.savedAmountMinor); put("linkedAccountId", g.linkedAccountId)
                    put("targetDate", g.targetDate ?: JSONObject.NULL)
                    put("iconName", g.iconName); put("imagePath", g.imagePath)
                    put("isArchived", g.isArchived); put("createdAt", g.createdAt)
                })
            }
        })
        root.put("savings_contributions", JSONArray().apply {
            financeDao.getAllSavingsContributionsOnce().forEach { c ->
                put(JSONObject().apply {
                    put("id", c.id); put("goalId", c.goalId); put("fromAccountId", c.fromAccountId)
                    put("toAccountId", c.toAccountId); put("transactionId", c.transactionId ?: JSONObject.NULL)
                    put("amountMinor", c.amountMinor); put("contributedAt", c.contributedAt); put("note", c.note)
                })
            }
        })
        root.put("recurring_rules", JSONArray().apply {
            financeDao.getAllRecurringRulesOnce().forEach { r ->
                put(JSONObject().apply {
                    put("id", r.id); put("kind", r.kind); put("title", r.title)
                    put("spaceId", r.spaceId); put("accountId", r.accountId)
                    put("categoryId", r.categoryId ?: JSONObject.NULL)
                    put("txType", r.txType); put("amountMinor", r.amountMinor)
                    put("frequency", r.frequency); put("intervalValue", r.intervalValue)
                    put("startAt", r.startAt); put("endAt", r.endAt ?: JSONObject.NULL)
                    put("nextDueAt", r.nextDueAt); put("lastExecutedAt", r.lastExecutedAt ?: JSONObject.NULL)
                    put("autoPost", r.autoPost); put("reminderMinutesBefore", r.reminderMinutesBefore)
                    put("isActive", r.isActive)
                })
            }
        })
        root.put("daily_closings", JSONArray().apply {
            financeDao.getAllDailyClosingsOnce().forEach { d ->
                put(JSONObject().apply {
                    put("id", d.id); put("spaceId", d.spaceId); put("closingDateEpochDay", d.closingDateEpochDay)
                    put("openingCashMinor", d.openingCashMinor); put("totalSalesMinor", d.totalSalesMinor)
                    put("cashRevenueMinor", d.cashRevenueMinor); put("nonCashRevenueMinor", d.nonCashRevenueMinor)
                    put("totalExpensesMinor", d.totalExpensesMinor); put("ownerWithdrawalsMinor", d.ownerWithdrawalsMinor)
                    put("capitalContributionsMinor", d.capitalContributionsMinor); put("netTransfersMinor", d.netTransfersMinor)
                    put("expectedCashMinor", d.expectedCashMinor); put("actualCountedCashMinor", d.actualCountedCashMinor)
                    put("discrepancyMinor", d.discrepancyMinor); put("operatingResultMinor", d.operatingResultMinor)
                    put("note", d.note); put("isReopened", d.isReopened)
                    put("createdAt", d.createdAt); put("updatedAt", d.updatedAt)
                })
            }
        })
        root.put("note_folders", JSONArray().apply {
            prodDao.getAllNoteFoldersOnce().forEach { f ->
                put(JSONObject().apply {
                    put("id", f.id); put("name", f.name); put("colorHex", f.colorHex); put("createdAt", f.createdAt)
                })
            }
        })
        root.put("notes", JSONArray().apply {
            prodDao.getAllNotesOnce().forEach { n ->
                put(JSONObject().apply {
                    put("id", n.id); put("folderId", n.folderId ?: JSONObject.NULL)
                    put("title", n.title); put("content", n.content)
                    put("formattingJson", n.formattingJson); put("checklistJson", n.checklistJson)
                    put("tagsCsv", n.tagsCsv); put("colorHex", n.colorHex); put("priority", n.priority)
                    put("isFavorite", n.isFavorite); put("isPinned", n.isPinned)
                    put("isArchived", n.isArchived); put("isTrashed", n.isTrashed)
                    put("trashedAt", n.trashedAt ?: JSONObject.NULL); put("isLocked", n.isLocked)
                    put("reminderAt", n.reminderAt ?: JSONObject.NULL)
                    put("scheduledDate", n.scheduledDate ?: JSONObject.NULL)
                    put("linkedTaskId", n.linkedTaskId ?: JSONObject.NULL)
                    put("linkedTransactionId", n.linkedTransactionId ?: JSONObject.NULL)
                    put("linkedContactId", n.linkedContactId ?: JSONObject.NULL)
                    put("createdAt", n.createdAt); put("updatedAt", n.updatedAt)
                })
            }
        })
        root.put("tasks", JSONArray().apply {
            prodDao.getAllTasksOnce().forEach { t ->
                put(JSONObject().apply {
                    put("id", t.id); put("title", t.title); put("description", t.description)
                    put("category", t.category); put("spaceType", t.spaceType); put("tagsCsv", t.tagsCsv)
                    put("startAt", t.startAt ?: JSONObject.NULL); put("dueAt", t.dueAt ?: JSONObject.NULL)
                    put("dueTimeText", t.dueTimeText); put("priority", t.priority); put("status", t.status)
                    put("completedAt", t.completedAt ?: JSONObject.NULL)
                    put("reminderAt", t.reminderAt ?: JSONObject.NULL)
                    put("recurrenceRule", t.recurrenceRule); put("sortOrder", t.sortOrder)
                    put("subtasksJson", t.subtasksJson); put("linkedNoteId", t.linkedNoteId ?: JSONObject.NULL)
                    put("isTrashed", t.isTrashed); put("trashedAt", t.trashedAt ?: JSONObject.NULL)
                    put("createdAt", t.createdAt); put("updatedAt", t.updatedAt)
                })
            }
        })
        root.put("task_completion_history", JSONArray().apply {
            prodDao.getAllCompletionHistoryOnce().forEach { h ->
                put(JSONObject().apply {
                    put("id", h.id); put("taskId", h.taskId)
                    put("completedAt", h.completedAt); put("occurrenceDate", h.occurrenceDate)
                })
            }
        })
        root.put("attachments", JSONArray().apply {
            prodDao.getAllAttachmentsOnce().forEach { a ->
                put(JSONObject().apply {
                    put("id", a.id); put("ownerType", a.ownerType); put("ownerId", a.ownerId)
                    put("fileName", a.fileName); put("mimeType", a.mimeType)
                    put("localPath", a.localPath); put("sizeBytes", a.sizeBytes); put("createdAt", a.createdAt)
                })
            }
        })
        root.put("inventory_items", JSONArray().apply {
            financeDao.getAllInventoryOnce().forEach { i ->
                put(JSONObject().apply {
                    put("id", i.id); put("spaceId", i.spaceId); put("name", i.name); put("sku", i.sku)
                    put("unitName", i.unitName); put("purchaseCostMinor", i.purchaseCostMinor)
                    put("salePriceMinor", i.salePriceMinor); put("quantity", i.quantity)
                    put("lowStockThreshold", i.lowStockThreshold); put("updatedAt", i.updatedAt)
                })
            }
        })
        root.put("business_assets", JSONArray().apply {
            financeDao.getAllBusinessAssetsOnce().forEach { b ->
                put(JSONObject().apply {
                    put("id", b.id); put("spaceId", b.spaceId); put("name", b.name)
                    put("category", b.category); put("purchasePriceMinor", b.purchasePriceMinor)
                    put("estimatedValueMinor", b.estimatedValueMinor); put("purchaseDate", b.purchaseDate)
                    put("maintenanceCostMinor", b.maintenanceCostMinor); put("notes", b.notes)
                })
            }
        })
        root.put("invoices", JSONArray().apply {
            financeDao.getAllInvoicesOnce().forEach { inv ->
                put(JSONObject().apply {
                    put("id", inv.id); put("spaceId", inv.spaceId); put("invoiceNumber", inv.invoiceNumber)
                    put("contactId", inv.contactId ?: JSONObject.NULL); put("customerName", inv.customerName)
                    put("itemsJson", inv.itemsJson); put("subtotalMinor", inv.subtotalMinor)
                    put("discountMinor", inv.discountMinor); put("totalMinor", inv.totalMinor)
                    put("paidMinor", inv.paidMinor); put("issuedAt", inv.issuedAt)
                    put("dueAt", inv.dueAt ?: JSONObject.NULL); put("status", inv.status)
                })
            }
        })
        return root
    }

    private fun JSONObject.optNullableString(key: String): String? =
        if (isNull(key)) null else optString(key).takeIf { it.isNotBlank() }

    private fun JSONObject.optNullableLong(key: String): Long? =
        if (isNull(key)) null else optLong(key)

    private suspend fun restoreDatabaseFromJson(
        root: JSONObject,
        attachmentFiles: Map<String, ByteArray>,
        attachDir: File
    ) {
        root.optJSONArray("spaces")?.let { arr ->
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                financeDao.insertSpace(
                    FinancialSpaceEntity(
                        id = o.getString("id"),
                        name = o.getString("name"),
                        spaceType = o.getString("spaceType"),
                        businessType = o.optString("businessType"),
                        isDefault = o.optBoolean("isDefault"),
                        isArchived = o.optBoolean("isArchived"),
                        createdAt = o.optLong("createdAt")
                    )
                )
            }
        }
        root.optJSONArray("accounts")?.let { arr ->
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                financeDao.insertAccount(
                    AccountEntity(
                        id = o.getString("id"),
                        spaceId = o.getString("spaceId"),
                        name = o.getString("name"),
                        type = o.getString("type"),
                        currency = o.optString("currency", "AFN"),
                        openingBalanceMinor = o.optLong("openingBalanceMinor"),
                        currentBalanceMinor = o.optLong("currentBalanceMinor"),
                        iconName = o.optString("iconName", "Wallet"),
                        colorHex = o.optLong("colorHex", 0xFF0B4E61),
                        description = o.optString("description"),
                        isArchived = o.optBoolean("isArchived"),
                        createdAt = o.optLong("createdAt"),
                        updatedAt = o.optLong("updatedAt")
                    )
                )
            }
        }
        root.optJSONArray("categories")?.let { arr ->
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                financeDao.insertCategory(
                    CategoryEntity(
                        id = o.getString("id"),
                        spaceId = o.getString("spaceId"),
                        name = o.getString("name"),
                        kind = o.getString("kind"),
                        parentId = o.optNullableString("parentId"),
                        iconName = o.optString("iconName", "Category"),
                        colorHex = o.optLong("colorHex", 0xFF1F7A6B),
                        isArchived = o.optBoolean("isArchived"),
                        isDefault = o.optBoolean("isDefault")
                    )
                )
            }
        }
        root.optJSONArray("contacts")?.let { arr ->
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                financeDao.insertContact(
                    ContactEntity(
                        id = o.getString("id"),
                        name = o.getString("name"),
                        phone = o.optString("phone"),
                        address = o.optString("address"),
                        role = o.optString("role", "CUSTOMER"),
                        notes = o.optString("notes"),
                        createdAt = o.optLong("createdAt"),
                        updatedAt = o.optLong("updatedAt")
                    )
                )
            }
        }
        root.optJSONArray("transactions")?.let { arr ->
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                financeDao.insertTransaction(
                    TransactionEntity(
                        id = o.getString("id"),
                        spaceId = o.getString("spaceId"),
                        accountId = o.getString("accountId"),
                        relatedAccountId = o.optNullableString("relatedAccountId"),
                        linkedTransactionId = o.optNullableString("linkedTransactionId"),
                        categoryId = o.optNullableString("categoryId"),
                        subcategoryId = o.optNullableString("subcategoryId"),
                        contactId = o.optNullableString("contactId"),
                        debtId = o.optNullableString("debtId"),
                        goalId = o.optNullableString("goalId"),
                        title = o.getString("title"),
                        type = o.getString("type"),
                        amountMinor = o.getLong("amountMinor"),
                        currency = o.optString("currency", "AFN"),
                        exchangeRateStr = o.optString("exchangeRateStr", "1"),
                        paymentMethod = o.optString("paymentMethod", "CASH"),
                        referenceNumber = o.optString("referenceNumber"),
                        description = o.optString("description"),
                        receiptPath = o.optString("receiptPath"),
                        tagsCsv = o.optString("tagsCsv"),
                        occurredAt = o.getLong("occurredAt"),
                        isSummaryEntry = o.optBoolean("isSummaryEntry"),
                        isReversed = o.optBoolean("isReversed"),
                        reversedByTxId = o.optNullableString("reversedByTxId"),
                        isDraft = o.optBoolean("isDraft"),
                        createdAt = o.optLong("createdAt"),
                        updatedAt = o.optLong("updatedAt")
                    )
                )
            }
        }
        root.optJSONArray("ledger_entries")?.let { arr ->
            val list = mutableListOf<LedgerEntryEntity>()
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                list.add(
                    LedgerEntryEntity(
                        id = o.getString("id"),
                        transactionId = o.getString("transactionId"),
                        spaceId = o.getString("spaceId"),
                        accountKey = o.getString("accountKey"),
                        ledgerNature = o.getString("ledgerNature"),
                        debitMinor = o.getLong("debitMinor"),
                        creditMinor = o.getLong("creditMinor"),
                        currency = o.optString("currency", "AFN"),
                        occurredAt = o.getLong("occurredAt")
                    )
                )
            }
            if (list.isNotEmpty()) financeDao.insertLedgerEntries(list)
        }
        root.optJSONArray("debts")?.let { arr ->
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                financeDao.insertDebt(
                    DebtEntity(
                        id = o.getString("id"),
                        spaceId = o.getString("spaceId"),
                        contactId = o.optNullableString("contactId"),
                        personName = o.getString("personName"),
                        direction = o.getString("direction"),
                        originalAmountMinor = o.getLong("originalAmountMinor"),
                        paidAmountMinor = o.getLong("paidAmountMinor"),
                        currency = o.optString("currency", "AFN"),
                        accountId = o.optNullableString("accountId"),
                        registeredAt = o.getLong("registeredAt"),
                        dueAt = o.optNullableLong("dueAt"),
                        installmentCount = o.optInt("installmentCount", 1),
                        description = o.optString("description"),
                        attachmentPath = o.optString("attachmentPath"),
                        status = o.getString("status"),
                        createdAt = o.optLong("createdAt"),
                        updatedAt = o.optLong("updatedAt")
                    )
                )
            }
        }
        root.optJSONArray("debt_repayments")?.let { arr ->
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                financeDao.insertDebtRepayment(
                    DebtRepaymentEntity(
                        id = o.getString("id"),
                        debtId = o.getString("debtId"),
                        accountId = o.getString("accountId"),
                        transactionId = o.getString("transactionId"),
                        amountMinor = o.getLong("amountMinor"),
                        principalMinor = o.getLong("principalMinor"),
                        interestMinor = o.optLong("interestMinor"),
                        paidAt = o.getLong("paidAt"),
                        note = o.optString("note")
                    )
                )
            }
        }
        root.optJSONArray("budgets")?.let { arr ->
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                financeDao.insertBudget(
                    BudgetEntity(
                        id = o.getString("id"),
                        spaceId = o.getString("spaceId"),
                        name = o.getString("name"),
                        categoryId = o.optNullableString("categoryId"),
                        periodType = o.getString("periodType"),
                        plannedAmountMinor = o.getLong("plannedAmountMinor"),
                        startAt = o.getLong("startAt"),
                        endAt = o.getLong("endAt"),
                        warningThresholdPercent = o.optInt("warningThresholdPercent", 80),
                        currency = o.optString("currency", "AFN"),
                        isArchived = o.optBoolean("isArchived")
                    )
                )
            }
        }
        root.optJSONArray("savings_goals")?.let { arr ->
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                financeDao.insertSavingsGoal(
                    SavingsGoalEntity(
                        id = o.getString("id"),
                        name = o.getString("name"),
                        targetAmountMinor = o.getLong("targetAmountMinor"),
                        savedAmountMinor = o.getLong("savedAmountMinor"),
                        linkedAccountId = o.getString("linkedAccountId"),
                        targetDate = o.optNullableLong("targetDate"),
                        iconName = o.optString("iconName", "Savings"),
                        imagePath = o.optString("imagePath"),
                        isArchived = o.optBoolean("isArchived"),
                        createdAt = o.optLong("createdAt")
                    )
                )
            }
        }
        root.optJSONArray("savings_contributions")?.let { arr ->
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                financeDao.insertSavingsContribution(
                    SavingsContributionEntity(
                        id = o.getString("id"),
                        goalId = o.getString("goalId"),
                        fromAccountId = o.getString("fromAccountId"),
                        toAccountId = o.getString("toAccountId"),
                        transactionId = o.optNullableString("transactionId"),
                        amountMinor = o.getLong("amountMinor"),
                        contributedAt = o.getLong("contributedAt"),
                        note = o.optString("note")
                    )
                )
            }
        }
        root.optJSONArray("recurring_rules")?.let { arr ->
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                financeDao.insertRecurringRule(
                    RecurringRuleEntity(
                        id = o.getString("id"),
                        kind = o.getString("kind"),
                        title = o.getString("title"),
                        spaceId = o.getString("spaceId"),
                        accountId = o.getString("accountId"),
                        categoryId = o.optNullableString("categoryId"),
                        txType = o.getString("txType"),
                        amountMinor = o.getLong("amountMinor"),
                        frequency = o.getString("frequency"),
                        intervalValue = o.optInt("intervalValue", 1),
                        startAt = o.getLong("startAt"),
                        endAt = o.optNullableLong("endAt"),
                        nextDueAt = o.getLong("nextDueAt"),
                        lastExecutedAt = o.optNullableLong("lastExecutedAt"),
                        autoPost = o.optBoolean("autoPost"),
                        reminderMinutesBefore = o.optInt("reminderMinutesBefore", 60),
                        isActive = o.optBoolean("isActive", true)
                    )
                )
            }
        }
        root.optJSONArray("daily_closings")?.let { arr ->
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                financeDao.insertDailyClosing(
                    DailyClosingEntity(
                        id = o.getString("id"),
                        spaceId = o.getString("spaceId"),
                        closingDateEpochDay = o.getLong("closingDateEpochDay"),
                        openingCashMinor = o.getLong("openingCashMinor"),
                        totalSalesMinor = o.getLong("totalSalesMinor"),
                        cashRevenueMinor = o.getLong("cashRevenueMinor"),
                        nonCashRevenueMinor = o.getLong("nonCashRevenueMinor"),
                        totalExpensesMinor = o.getLong("totalExpensesMinor"),
                        ownerWithdrawalsMinor = o.getLong("ownerWithdrawalsMinor"),
                        capitalContributionsMinor = o.getLong("capitalContributionsMinor"),
                        netTransfersMinor = o.getLong("netTransfersMinor"),
                        expectedCashMinor = o.getLong("expectedCashMinor"),
                        actualCountedCashMinor = o.getLong("actualCountedCashMinor"),
                        discrepancyMinor = o.getLong("discrepancyMinor"),
                        operatingResultMinor = o.getLong("operatingResultMinor"),
                        note = o.optString("note"),
                        isReopened = o.optBoolean("isReopened"),
                        createdAt = o.optLong("createdAt"),
                        updatedAt = o.optLong("updatedAt")
                    )
                )
            }
        }
        root.optJSONArray("note_folders")?.let { arr ->
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                prodDao.insertNoteFolder(
                    NoteFolderEntity(
                        id = o.getString("id"),
                        name = o.getString("name"),
                        colorHex = o.optLong("colorHex", 0xFF0B4E61),
                        createdAt = o.optLong("createdAt")
                    )
                )
            }
        }
        root.optJSONArray("notes")?.let { arr ->
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                prodDao.insertNote(
                    NoteEntity(
                        id = o.getString("id"),
                        folderId = o.optNullableString("folderId"),
                        title = o.getString("title"),
                        content = o.optString("content"),
                        formattingJson = o.optString("formattingJson", "[]"),
                        checklistJson = o.optString("checklistJson", "[]"),
                        tagsCsv = o.optString("tagsCsv"),
                        colorHex = o.optLong("colorHex", 0xFFFFFDF8),
                        priority = o.optString("priority", "MEDIUM"),
                        isFavorite = o.optBoolean("isFavorite"),
                        isPinned = o.optBoolean("isPinned"),
                        isArchived = o.optBoolean("isArchived"),
                        isTrashed = o.optBoolean("isTrashed"),
                        trashedAt = o.optNullableLong("trashedAt"),
                        isLocked = o.optBoolean("isLocked"),
                        reminderAt = o.optNullableLong("reminderAt"),
                        scheduledDate = o.optNullableLong("scheduledDate"),
                        linkedTaskId = o.optNullableString("linkedTaskId"),
                        linkedTransactionId = o.optNullableString("linkedTransactionId"),
                        linkedContactId = o.optNullableString("linkedContactId"),
                        createdAt = o.optLong("createdAt"),
                        updatedAt = o.optLong("updatedAt")
                    )
                )
            }
        }
        root.optJSONArray("tasks")?.let { arr ->
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                prodDao.insertTask(
                    TaskEntity(
                        id = o.getString("id"),
                        title = o.getString("title"),
                        description = o.optString("description"),
                        category = o.optString("category", "عمومی"),
                        spaceType = o.optString("spaceType", "PERSONAL"),
                        tagsCsv = o.optString("tagsCsv"),
                        startAt = o.optNullableLong("startAt"),
                        dueAt = o.optNullableLong("dueAt"),
                        dueTimeText = o.optString("dueTimeText"),
                        priority = o.optString("priority", "MEDIUM"),
                        status = o.optString("status", "NOT_STARTED"),
                        completedAt = o.optNullableLong("completedAt"),
                        reminderAt = o.optNullableLong("reminderAt"),
                        recurrenceRule = o.optString("recurrenceRule", "NONE"),
                        sortOrder = o.optInt("sortOrder", 0),
                        subtasksJson = o.optString("subtasksJson", "[]"),
                        linkedNoteId = o.optNullableString("linkedNoteId"),
                        isTrashed = o.optBoolean("isTrashed"),
                        trashedAt = o.optNullableLong("trashedAt"),
                        createdAt = o.optLong("createdAt"),
                        updatedAt = o.optLong("updatedAt")
                    )
                )
            }
        }
        root.optJSONArray("task_completion_history")?.let { arr ->
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                prodDao.insertCompletionHistory(
                    TaskCompletionHistoryEntity(
                        id = o.getString("id"),
                        taskId = o.getString("taskId"),
                        completedAt = o.getLong("completedAt"),
                        occurrenceDate = o.getLong("occurrenceDate")
                    )
                )
            }
        }
        root.optJSONArray("attachments")?.let { arr ->
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                val id = o.getString("id")
                val fileName = o.getString("fileName")
                val matchedEntry = attachmentFiles.entries.firstOrNull { it.key.startsWith("${id}_") }
                val destFile = File(attachDir, "${id}_$fileName")
                if (matchedEntry != null) {
                    destFile.writeBytes(matchedEntry.value)
                }
                prodDao.insertAttachment(
                    AttachmentEntity(
                        id = id,
                        ownerType = o.getString("ownerType"),
                        ownerId = o.getString("ownerId"),
                        fileName = fileName,
                        mimeType = o.getString("mimeType"),
                        localPath = if (matchedEntry != null) destFile.absolutePath else o.getString("localPath"),
                        sizeBytes = o.getLong("sizeBytes"),
                        createdAt = o.optLong("createdAt")
                    )
                )
            }
        }
        root.optJSONArray("inventory_items")?.let { arr ->
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                financeDao.insertInventoryItem(
                    InventoryItemEntity(
                        id = o.getString("id"),
                        spaceId = o.getString("spaceId"),
                        name = o.getString("name"),
                        sku = o.optString("sku"),
                        unitName = o.optString("unitName", "عدد"),
                        purchaseCostMinor = o.getLong("purchaseCostMinor"),
                        salePriceMinor = o.getLong("salePriceMinor"),
                        quantity = o.getInt("quantity"),
                        lowStockThreshold = o.optInt("lowStockThreshold", 5),
                        updatedAt = o.optLong("updatedAt")
                    )
                )
            }
        }
        root.optJSONArray("business_assets")?.let { arr ->
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                financeDao.insertBusinessAsset(
                    BusinessAssetEntity(
                        id = o.getString("id"),
                        spaceId = o.getString("spaceId"),
                        name = o.getString("name"),
                        category = o.getString("category"),
                        purchasePriceMinor = o.getLong("purchasePriceMinor"),
                        estimatedValueMinor = o.getLong("estimatedValueMinor"),
                        purchaseDate = o.getLong("purchaseDate"),
                        maintenanceCostMinor = o.optLong("maintenanceCostMinor"),
                        notes = o.optString("notes")
                    )
                )
            }
        }
        root.optJSONArray("invoices")?.let { arr ->
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                financeDao.insertInvoice(
                    InvoiceEntity(
                        id = o.getString("id"),
                        spaceId = o.getString("spaceId"),
                        invoiceNumber = o.getString("invoiceNumber"),
                        contactId = o.optNullableString("contactId"),
                        customerName = o.getString("customerName"),
                        itemsJson = o.getString("itemsJson"),
                        subtotalMinor = o.getLong("subtotalMinor"),
                        discountMinor = o.optLong("discountMinor"),
                        totalMinor = o.getLong("totalMinor"),
                        paidMinor = o.optLong("paidMinor"),
                        issuedAt = o.getLong("issuedAt"),
                        dueAt = o.optNullableLong("dueAt"),
                        status = o.getString("status")
                    )
                )
            }
        }
    }
}
