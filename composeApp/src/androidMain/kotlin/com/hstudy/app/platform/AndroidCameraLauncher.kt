package com.hstudy.app.platform

import android.content.Context
import android.content.Intent
import kotlinx.coroutines.flow.Flow

/** Android 拍照入口：请求与结果持久化，进程重建后仍可按请求 ID 恢复。 */
class AndroidCameraLauncher(private val context: Context) : CameraLauncher {
    private val store = AndroidFileRequestStore.get(context)

    override fun takePhoto(): String {
        val request = store.create(FileRequestKind.CAMERA)
        return try {
            context.startActivity(
                Intent(context, CameraCaptureActivity::class.java)
                    .putExtra(CameraCaptureActivity.EXTRA_REQUEST_ID, request.id)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            )
            request.id
        } catch (error: Exception) {
            store.fail(request.id, error.message ?: error.javaClass.simpleName)
            request.id
        }
    }

    override fun observePhotoResult(requestId: String): Flow<String?> = store.observe(requestId)
}
