package com.xiaojiwei.memao.model

import java.io.File

/** All calls run off the UI thread; implementations must not log credentials. */
interface MemosGateway {
    suspend fun inspect(serverUrl: String, token: String): ConnectionInfo
    suspend fun inspect(account: Account, credential: String): ConnectionInfo = inspect(account.serverUrl, credential)
    suspend fun signIn(serverUrl: String, username: String, password: String): PasswordConnection =
        throw UnsupportedOperationException("当前连接不支持密码登录")
    suspend fun list(account: Account, query: MemoQuery, pageToken: String = ""): MemoPage
    suspend fun get(account: Account, name: String): Memo
    suspend fun tags(account: Account): List<TagCount>
    suspend fun create(account: Account, request: CreateMemo): Memo
    suspend fun update(account: Account, request: UpdateMemo): Memo
    suspend fun delete(account: Account, name: String)
    suspend fun upload(account: Account, request: UploadFile): Attachment
    /** Atomically persist complete bytes at destination; no Token on external origins. */
    suspend fun download(account: Account, attachment: Attachment, destination: File)

    suspend fun refreshAttachment(
        account: Account,
        attachment: Attachment,
        destination: File,
        validator: AttachmentValidator?,
    ): AttachmentValidator? {
        download(account, attachment, destination)
        return AttachmentValidator()
    }
}

data class AttachmentValidator(val etag: String = "", val lastModified: String = "")
