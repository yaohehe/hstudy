package com.hstudy.app.platform

import android.Manifest
import android.app.Activity
import android.content.ClipData
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.os.Environment
import android.provider.MediaStore
import androidx.core.content.FileProvider
import java.io.File

/** 透明辅助 Activity：权限、拍照与结果均绑定持久化请求 ID。 */
class CameraCaptureActivity : Activity() {
    private lateinit var store: AndroidFileRequestStore
    private var requestId: String? = null
    private var photoFile: File? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        store = AndroidFileRequestStore.get(this)
        requestId = savedInstanceState?.getString(STATE_REQUEST_ID)
            ?: intent.getStringExtra(EXTRA_REQUEST_ID)
        photoFile = savedInstanceState?.getString(STATE_PHOTO_PATH)?.let(::File)
        if (requestId == null) {
            finish()
            return
        }
        if (checkSelfPermission(Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED) {
            launchCamera()
        } else {
            requestPermissions(arrayOf(Manifest.permission.CAMERA), REQ_PERMISSION)
        }
    }

    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<out String>, grantResults: IntArray) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == REQ_PERMISSION) {
            if (grantResults.firstOrNull() == PackageManager.PERMISSION_GRANTED) {
                launchCamera()
            } else {
                deliver(null)
                finish()
            }
        }
    }

    private fun launchCamera() {
        val id = requestId ?: return
        try {
            val dir = (getExternalFilesDir(Environment.DIRECTORY_PICTURES) ?: filesDir).apply { mkdirs() }
            val file = File(dir, "photo_${System.currentTimeMillis()}.jpg")
            photoFile = file
            val uri = FileProvider.getUriForFile(this, "$packageName.fileprovider", file)
            val intent = Intent(MediaStore.ACTION_IMAGE_CAPTURE).apply {
                putExtra(MediaStore.EXTRA_OUTPUT, uri)
                addFlags(Intent.FLAG_GRANT_WRITE_URI_PERMISSION or Intent.FLAG_GRANT_READ_URI_PERMISSION)
                clipData = ClipData.newRawUri("photo", uri)
            }
            startActivityForResult(intent, REQ_CAMERA)
        } catch (error: Exception) {
            store.fail(id, error.message ?: error.javaClass.simpleName)
            finish()
        }
    }

    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == REQ_CAMERA) {
            val path = if (resultCode == RESULT_OK) {
                photoFile?.takeIf { it.exists() && it.length() > 0 }?.absolutePath
            } else {
                null
            }
            deliver(path)
        }
        finish()
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putString(STATE_REQUEST_ID, requestId)
        outState.putString(STATE_PHOTO_PATH, photoFile?.absolutePath)
    }

    private fun deliver(value: String?) {
        val id = requestId ?: return
        store.complete(id, value)
        requestId = null
    }

    companion object {
        const val EXTRA_REQUEST_ID = "extra_file_request_id"
        private const val REQ_PERMISSION = 4201
        private const val REQ_CAMERA = 4202
        private const val STATE_REQUEST_ID = "request_id"
        private const val STATE_PHOTO_PATH = "photo_path"
    }
}
