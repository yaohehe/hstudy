@file:OptIn(kotlinx.cinterop.ExperimentalForeignApi::class)

package com.hstudy.app.platform

import com.hstudy.app.iosbridge.HStudyUsePageSheetPresentation
import kotlinx.coroutines.flow.Flow
import okio.FileSystem
import okio.Path.Companion.toPath
import platform.Foundation.NSHomeDirectory
import platform.Foundation.NSString
import platform.Foundation.NSTemporaryDirectory
import platform.Foundation.NSURL
import platform.Foundation.NSUTF8StringEncoding
import platform.Foundation.stringWithContentsOfURL
import platform.Foundation.writeToFile
import platform.UIKit.UIActivityViewController
import platform.UIKit.UIDocumentPickerDelegateProtocol
import platform.UIKit.UIDocumentPickerMode
import platform.UIKit.UIDocumentPickerViewController
import platform.darwin.NSObject

/**
 * iOS 文件分享：写临时文件后弹 UIActivityViewController；
 * 导入用 UIDocumentPickerViewController（public.json/public.text），delegate 回调内容。
 */
class IosFileSharer : FileSharer {
    private val requestStore = FileRequestStore(
        fs = FileSystem.SYSTEM,
        baseDir = (NSHomeDirectory() + "/Documents/file_requests").toPath(),
    )

    // delegate 是 weak 引用，必须强持有直到回调完成
    private var pickerDelegate: PickerDelegate? = null

    override fun shareTextFile(
        fileName: String,
        content: String,
        mimeType: String,
        onResult: (ShareResult) -> Unit,
    ): ShareResult {
        return try {
            val path = NSTemporaryDirectory() + fileName
            @Suppress("DEPRECATION")
            val ok = (content as NSString).writeToFile(path, atomically = true, encoding = NSUTF8StringEncoding, error = null)
            if (!ok) return ShareResult.Failed("Could not write the shared file")
            val root = topViewController() ?: return ShareResult.Failed("No view controller is available to present sharing")
            val url = NSURL.fileURLWithPath(path)
            val vc = UIActivityViewController(activityItems = listOf(url), applicationActivities = null)
            // iPad 上分享面板没有 popover 锚点会直接抛异常，这里改用 pageSheet 形式呈现。
            // 新 SDK 没把 popoverPresentationController 暴露给 cinterop，呈现样式改由 ObjC 桥接设置。
            HStudyUsePageSheetPresentation(vc)
            vc.completionWithItemsHandler = { _, completed, _, activityError ->
                val result = when {
                    activityError != null -> ShareResult.Failed(
                        activityError.localizedDescription ?: "Share failed"
                    )
                    completed -> ShareResult.Completed
                    else -> ShareResult.Cancelled
                }
                onResult(result)
            }
            root.presentViewController(vc, animated = true, completion = null)
            // The synchronous API can truthfully report presentation immediately; the completion
            // handler above publishes the eventual Completed/Cancelled/Failed outcome.
            ShareResult.Presented
        } catch (e: Exception) {
            ShareResult.Failed(e.message ?: "Share failed")
        }
    }

    override fun pickTextFile(): String {
        val request = requestStore.create(FileRequestKind.FILE_PICK)
        val root = topViewController()
        if (root == null) {
            requestStore.complete(request.id, null)
            return request.id
        }
        @Suppress("DEPRECATION")
        val picker = UIDocumentPickerViewController(
            documentTypes = listOf("public.json", "public.text", "public.data"),
            inMode = UIDocumentPickerMode.UIDocumentPickerModeImport
        )
        val delegate = PickerDelegate { result -> requestStore.complete(request.id, result) }
        pickerDelegate = delegate
        picker.delegate = delegate
        picker.allowsMultipleSelection = false
        root.presentViewController(picker, animated = true, completion = null)
        return request.id
    }

    override fun observePickedText(requestId: String): Flow<String?> = requestStore.observe(requestId)

    private class PickerDelegate(
        private val onResult: (String?) -> Unit
    ) : NSObject(), UIDocumentPickerDelegateProtocol {

        override fun documentPicker(controller: UIDocumentPickerViewController, didPickDocumentsAtURLs: List<*>) {
            val url = didPickDocumentsAtURLs.firstOrNull() as? NSURL
            var content: String? = null
            if (url != null) {
                val scoped = url.startAccessingSecurityScopedResource()
                try {
                    content = NSString.stringWithContentsOfURL(url, NSUTF8StringEncoding, null) as? String
                } finally {
                    if (scoped) url.stopAccessingSecurityScopedResource()
                }
            }
            onResult(content)
        }

        override fun documentPickerWasCancelled(controller: UIDocumentPickerViewController) {
            onResult(null)
        }
    }
}