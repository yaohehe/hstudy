package com.hstudy.app.platform

import android.app.Activity
import android.content.Intent
import android.os.Bundle

/** 透明辅助 Activity：文件内容写入持久化请求，进程重建后仍可恢复。 */
class FilePickerActivity : Activity() {
    private lateinit var store: AndroidFileRequestStore
    private var requestId: String? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        store = AndroidFileRequestStore.get(this)
        requestId = savedInstanceState?.getString(STATE_REQUEST_ID)
            ?: intent.getStringExtra(EXTRA_REQUEST_ID)
        if (requestId == null) {
            finish()
            return
        }
        val intent = Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
            addCategory(Intent.CATEGORY_OPENABLE)
            type = "*/*"
            putExtra(Intent.EXTRA_MIME_TYPES, arrayOf("application/json", "text/plain", "text/*"))
        }
        try {
            startActivityForResult(intent, REQ_PICK)
        } catch (error: Exception) {
            store.fail(requireNotNull(requestId), error.message ?: error.javaClass.simpleName)
            finish()
        }
    }

    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == REQ_PICK) {
            val id = requestId
            val text = if (resultCode == RESULT_OK && data?.data != null) {
                runCatching {
                    contentResolver.openInputStream(requireNotNull(data.data))?.use { stream ->
                        stream.readBytes().toString(Charsets.UTF_8)
                    }
                }.getOrNull()
            } else {
                null
            }
            if (id != null) store.complete(id, text)
        }
        finish()
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putString(STATE_REQUEST_ID, requestId)
    }

    companion object {
        const val EXTRA_REQUEST_ID = "extra_file_request_id"
        private const val REQ_PICK = 4101
        private const val STATE_REQUEST_ID = "request_id"
    }
}
