@file:OptIn(kotlinx.cinterop.ExperimentalForeignApi::class)

package com.hstudy.app.platform

import com.hstudy.app.ui.dt.nowMillis
import kotlinx.coroutines.flow.Flow
import okio.FileSystem
import okio.Path.Companion.toPath
import platform.Foundation.NSFileManager
import platform.Foundation.NSHomeDirectory
import platform.Foundation.writeToFile
import platform.UIKit.UIImage
import platform.UIKit.UIImageJPEGRepresentation
import platform.UIKit.UIImagePickerController
import platform.UIKit.UIImagePickerControllerDelegateProtocol
import platform.UIKit.UIImagePickerControllerOriginalImage
import platform.UIKit.UIImagePickerControllerSourceType
import platform.UIKit.UINavigationControllerDelegateProtocol
import platform.darwin.NSObject

/** iOS 拍照：请求与结果持久化，返回路径可通过请求 ID 恢复。 */
class IosCameraLauncher : CameraLauncher {
    private val store = FileRequestStore(
        fs = FileSystem.SYSTEM,
        baseDir = (NSHomeDirectory() + "/Documents/file_requests").toPath(),
    )

    private var cameraDelegate: CameraDelegate? = null

    override fun takePhoto(): String {
        val request = store.create(FileRequestKind.CAMERA)
        val root = topViewController()
        if (root == null ||
            !UIImagePickerController.isSourceTypeAvailable(
                UIImagePickerControllerSourceType.UIImagePickerControllerSourceTypeCamera
            )
        ) {
            store.complete(request.id, null)
            return request.id
        }
        val picker = UIImagePickerController()
        picker.sourceType = UIImagePickerControllerSourceType.UIImagePickerControllerSourceTypeCamera
        val delegate = CameraDelegate { path -> store.complete(request.id, path) }
        cameraDelegate = delegate
        picker.delegate = delegate
        root.presentViewController(picker, animated = true, completion = null)
        return request.id
    }

    override fun observePhotoResult(requestId: String): Flow<String?> = store.observe(requestId)

    private class CameraDelegate(
        private val onResult: (String?) -> Unit,
    ) : NSObject(), UIImagePickerControllerDelegateProtocol, UINavigationControllerDelegateProtocol {
        override fun imagePickerController(picker: UIImagePickerController, didFinishPickingMediaWithInfo: Map<Any?, *>) {
            val image = didFinishPickingMediaWithInfo[UIImagePickerControllerOriginalImage] as? UIImage
            var path: String? = null
            if (image != null) {
                val dir = NSHomeDirectory() + "/Documents/photos"
                NSFileManager.defaultManager.createDirectoryAtPath(dir, true, null, null)
                val file = "$dir/photo_${nowMillis()}.jpg"
                val data = UIImageJPEGRepresentation(image, 0.9)
                if (data != null && data.writeToFile(file, atomically = true)) path = file
            }
            picker.dismissViewControllerAnimated(true, completion = null)
            onResult(path)
        }

        override fun imagePickerControllerDidCancel(picker: UIImagePickerController) {
            picker.dismissViewControllerAnimated(true, completion = null)
            onResult(null)
        }
    }
}
