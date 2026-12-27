package com.jonyprog.slock.integration

import android.accessibilityservice.AccessibilityService
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import com.jonyprog.slock.domain.integration.YouTubeAdStatus
import com.jonyprog.slock.domain.integration.YouTubeSkipNodeMatcher

/**
 * Strictly scoped AccessibilityService limited to "com.google.android.youtube".
 * Detects skippable ad controls / countdowns and performs ACTION_CLICK strictly
 * when the user taps the sLock "Werbung überspringen" pill.
 */
class YouTubeAdSkipService : AccessibilityService() {

    override fun onServiceConnected() {
        super.onServiceConnected()
        LiveModulesBridge.onSkipYouTubeAdRequest = { performSkipAdClick() }
        scanCurrentWindow()
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event?.packageName?.toString() != YouTubeSkipNodeMatcher.YOUTUBE_PACKAGE) {
            LiveModulesBridge.updateYouTubeAdState(YouTubeAdStatus.NONE)
            return
        }
        scanCurrentWindow()
    }

    override fun onInterrupt() {
        LiveModulesBridge.updateYouTubeAdState(YouTubeAdStatus.NONE)
    }

    override fun onUnbind(intent: android.content.Intent?): Boolean {
        LiveModulesBridge.onSkipYouTubeAdRequest = null
        LiveModulesBridge.updateYouTubeAdState(YouTubeAdStatus.NONE)
        return super.onUnbind(intent)
    }

    override fun onDestroy() {
        LiveModulesBridge.onSkipYouTubeAdRequest = null
        LiveModulesBridge.updateYouTubeAdState(YouTubeAdStatus.NONE)
        super.onDestroy()
    }

    private fun scanCurrentWindow() {
        val root = rootInActiveWindow ?: run {
            LiveModulesBridge.updateYouTubeAdState(YouTubeAdStatus.NONE)
            return
        }
        if (root.packageName?.toString() != YouTubeSkipNodeMatcher.YOUTUBE_PACKAGE) {
            LiveModulesBridge.updateYouTubeAdState(YouTubeAdStatus.NONE)
            return
        }

        var bestStatus: YouTubeAdStatus = YouTubeAdStatus.NONE
        val queue = ArrayDeque<Pair<AccessibilityNodeInfo, Int>>()
        queue.addLast(root to 0)
        var visited = 0

        while (queue.isNotEmpty() && visited < MAX_NODES) {
            val (node, depth) = queue.removeFirst()
            visited++
            val status = YouTubeSkipNodeMatcher.classifyNode(
                resourceId = node.viewIdResourceName,
                text = node.text?.toString(),
                contentDescription = node.contentDescription?.toString(),
                isClickable = node.isClickable
            )
            when (status) {
                YouTubeAdStatus.SKIPPABLE -> {
                    bestStatus = YouTubeAdStatus.SKIPPABLE
                    break
                }
                is YouTubeAdStatus.COUNTDOWN -> {
                    if (bestStatus !is YouTubeAdStatus.SKIPPABLE) {
                        bestStatus = status
                    }
                }
                YouTubeAdStatus.NONE -> Unit
            }

            if (depth < MAX_DEPTH) {
                for (i in 0 until node.childCount) {
                    node.getChild(i)?.let { queue.addLast(it to depth + 1) }
                }
            }
        }

        LiveModulesBridge.updateYouTubeAdState(bestStatus)
    }

    private fun performSkipAdClick(): Boolean {
        val root = rootInActiveWindow ?: return false
        if (root.packageName?.toString() != YouTubeSkipNodeMatcher.YOUTUBE_PACKAGE) return false

        val queue = ArrayDeque<Pair<AccessibilityNodeInfo, Int>>()
        queue.addLast(root to 0)
        var visited = 0

        while (queue.isNotEmpty() && visited < MAX_NODES) {
            val (node, depth) = queue.removeFirst()
            visited++
            val status = YouTubeSkipNodeMatcher.classifyNode(
                resourceId = node.viewIdResourceName,
                text = node.text?.toString(),
                contentDescription = node.contentDescription?.toString(),
                isClickable = node.isClickable
            )
            if (status == YouTubeAdStatus.SKIPPABLE) {
                var target: AccessibilityNodeInfo? = node
                var hops = 0
                while (target != null && hops < 4) {
                    if (target.isClickable && target.performAction(AccessibilityNodeInfo.ACTION_CLICK)) {
                        LiveModulesBridge.updateYouTubeAdState(YouTubeAdStatus.NONE)
                        return true
                    }
                    target = target.parent
                    hops++
                }
            }
            if (depth < MAX_DEPTH) {
                for (i in 0 until node.childCount) {
                    node.getChild(i)?.let { queue.addLast(it to depth + 1) }
                }
            }
        }
        return false
    }

    companion object {
        private const val MAX_DEPTH = 20
        private const val MAX_NODES = 120
    }
}
